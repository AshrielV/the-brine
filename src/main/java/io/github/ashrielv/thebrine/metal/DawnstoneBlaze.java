package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Embers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Every one of its rods is a Blazing Ray with a single charge: it raises one next to its head, fires it, and waits until it glows again.
 * Once in a while it leans back and calls up something much bigger.
 */
public class DawnstoneBlaze extends MetalBlaze {
    /** Ticks until the rod is at its eyes, until it fires, and until it has gone back. */
    public static final int RAISED = 10, FIRE = 22, RAY_END = 34;
    /** How long a rod takes to charge again. */
    public static final int RECHARGE = 400;
    /** Ticks for which it backs off, for which the ball grows, and until the rods stand up again. */
    public static final int BACK_OFF = 22, GATHER = 56, RECOVER = 18;
    private static final int RAY_REST = 14, COMET_REST = 60, BETWEEN_COMETS = 500;
    private static final double RANGE = 28;

    private int cometRest = 160;

    public DawnstoneBlaze(EntityType<? extends DawnstoneBlaze> type, Level level) {
        super(type, level, Metal.DAWNSTONE);
    }

    /** Where the ball grows, above its feet. */
    public static final double BALL = 3.4;

    /** Next to its eyes: the front end of the rod that it aims with. */
    private Vec3 muzzle(Vec3 direction) {
        Vec3 side = new Vec3(-direction.z, 0, direction.x).normalize().scale(this.activeSide() * 0.56);
        return this.getEyePosition().add(side).add(direction.scale(0.6));
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.hover().setAltitude(target.getY() + 0.9);
        if (this.moves.is(Move.COMET)) {
            Vec3 away = this.position().subtract(target.position()).multiply(1, 0, 1).normalize();
            if (this.moves.phase() == 0) this.glide(away, 1.3);
            else this.getNavigation().stop();
            if (this.moves.phase() != 1) this.watch(target);
            return;
        }
        this.watch(target);
        if (sees && this.isReady() && distance < RANGE) {
            if (this.cometRest <= 0 && distance > 5 && distance < 20 && this.hasRoomAbove()) {
                this.moves.start(Move.COMET);
                return;
            }
            int rod = this.chargedRod();
            if (rod >= 0 && !this.isFriendInTheWay(target)) {
                this.setActiveRod(rod, -this.activeSide());
                this.moves.start(Move.RAY);
                return;
            }
        }
        if (this.moves.is(Move.RAY)) this.getNavigation().stop();
        else Footwork.hold(this, target, distance, sees, 8, 18, 0.9, 0.4 * ((this.tickCount / 70 & 1) * 2 - 1));
    }

    private int chargedRod() {
        int start = this.random.nextInt(RODS);
        for (int i = 0; i < RODS; i++) if (!this.isSpecial((start + i) % RODS)) return (start + i) % RODS;
        return -1;
    }

    private boolean hasRoomAbove() {
        return this.level().noCollision(this, new AABB(this.position().add(-0.8, 2, -0.8), this.position().add(0.8, BALL + 0.8, 0.8)));
    }

    private boolean isFriendInTheWay(LivingEntity target) {
        Vec3 from = this.getEyePosition(), to = Combat.center(target);
        return !this.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.5), other -> other != this && other != target
                && Combat.spares(this, other) && other.getBoundingBox().inflate(0.4).clip(from, to).isPresent()).isEmpty();
    }

    @Override
    public void standDown() {
        // The ball is on its way already, somebody has to let go of it.
        if (this.moves.is(Move.COMET) && this.moves.phase() == 1) return;
        super.standDown();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        this.cometRest--;
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        if (move == Move.RAY) {
            if (ticks == 1) this.playSound(Content.DAWNSTONE_CHARGE.get(), 1, 1);
            if (ticks == FIRE) {
                Vec3 direction = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
                Vec3 from = this.muzzle(direction);
                if (target != null) direction = Combat.center(target).subtract(from).normalize();
                if (Embers.LOADED) Embers.blazingRay(this, from, direction, this.isShielded(from, direction));
                else this.plainRay(level, from, direction);
                this.mark(this.activeRod(), RECHARGE);
                this.jolt();
            }
            if (ticks >= RAY_END) this.rest(RAY_REST);
            return;
        }
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks >= BACK_OFF) {
                    if (Embers.LOADED) Embers.chargeSound(this);
                    else this.playSound(Content.DAWNSTONE_CHARGE.get(), 2, 0.6F);
                    this.moves.nextPhase();
                }
            }
            case 1 -> {
                this.getLookControl().setLookAt(this.getX(), this.getEyeY() + 10, this.getZ());
                this.setXRot(-90);
                if (ticks < GATHER) return;
                Vec3 from = this.position().add(0, BALL, 0);
                Vec3 direction = target != null ? Combat.center(target).subtract(from).normalize() : Vec3.directionFromRotation(0, this.getYRot());
                if (Embers.LOADED) Embers.cinderBall(this, from, direction);
                else {
                    level.addFreshEntity(new MoltenGlob(this, from, direction.scale(0.8), 2.4F, 12));
                    this.playSound(Content.LEAD_SPIT.get(), 2, 0.6F);
                }
                this.jolt();
                this.moves.nextPhase();
            }
            default -> {
                if (ticks < RECOVER) return;
                this.cometRest = BETWEEN_COMETS + this.random.nextInt(BETWEEN_COMETS);
                this.rest(COMET_REST);
            }
        }
    }

    /** Whether the first one in the way has a shield up. In Embers, ember goes through those like through armor. */
    private boolean isShielded(Vec3 from, Vec3 direction) {
        return Combat.ray(this, from, direction, Embers.rayLength()) instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living
                && living.isDamageSourceBlocked(this.damageSources().source(Content.SCORCH, this));
    }

    /** For games without Embers. */
    private void plainRay(ServerLevel level, Vec3 from, Vec3 direction) {
        HitResult hit = Combat.ray(this, from, direction, RANGE + 4);
        if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity living) Combat.scorch(living, this, this, 7, 1);
        double length = hit.getLocation().distanceTo(from);
        for (double d = 0; d < length; d += 0.25) {
            Vec3 at = from.add(direction.scale(d));
            level.sendParticles(Glint.glow(Metal.DAWNSTONE, 0.9F), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.01);
        }
        this.playSound(Content.PLATINUM_FLASH.get(), 1, 1.3F);
    }

    @Override
    protected void show() {
        if (!this.moves.is(Move.COMET) || this.moves.phase() != 1 || !Embers.LOADED) return;
        Embers.gather(this.level(), this.position().add(0, BALL, 0), Math.min(this.moves.ticks() / (GATHER - 6F), 1));
    }

    @Override
    public int getMaxHeadXRot() {
        return 90;
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** Lives in a cube of force and pushes others around with that: into walls, or off cliffs. It only ever moves in straight lines. */
public class ConstantanFlicker extends MetalFlicker {
    /** What its shield can take, and how large it is. */
    public static final float SHIELD = 20;
    public static final double SIZE = 1.9;
    /** The push: ticks until it rushes off, and from when on nothing changes its direction any more. */
    public static final int WINDUP = 16, SET = 10, BRAKE = 10;
    /** Without its shield: how long it lies there, how long it takes to get up, to shake its head, and to squeeze itself until there is a new one. */
    public static final int LIES = 40, RISES = 28, SHAKES = 28, SQUEEZES = 18;
    /** Blocks per tick while it rushes. */
    private static final double RUSH = 0.42;
    /** How far it pushes somebody, and from how far away it begins. */
    private static final double PUSH = 9, RANGE = 9, START = 3.6;
    /** Blocks per tick on its way back from a wall, and those of whom it has let go of. */
    private static final double RETREAT = 0.2, ESCAPE = 0.14;
    /** For how long it presses somebody into a wall at most. */
    private static final int PRESS = 60, REST = 45;
    private static final int DIRECTIONS = 16;
    /** As deep as this counts as a cliff. */
    private static final int CLIFF = 4;
    /** How many ticks it takes at most to get to the right side of somebody. */
    private static final int PATIENCE = 90;
    @Nullable
    private ForceField shield;
    /** The way it pushes. */
    private Vec3 heading = Vec3.ZERO;
    private double left;
    /** The way that it would like to push, and from where. */
    @Nullable
    private Vec3 plan, start;
    private int planned, waited, free;
    private boolean retreats;
    /** Those that it has pushed into a wall. */
    private List<LivingEntity> stuck = List.of();

    public ConstantanFlicker(EntityType<? extends ConstantanFlicker> type, Level level) {
        super(type, level, Metal.CONSTANTAN);
        this.moveControl = new LineControl(this);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LineNavigation(this, level);
    }

    private LineControl line() {
        return (LineControl) this.moveControl;
    }

    // Its shield

    @Nullable
    public ForceField shield() {
        return this.shield != null && this.shield.stands() ? this.shield : null;
    }

    /** Its shield is gone, and with it all of its strength. */
    void onShattered() {
        this.shield = null;
        if (!this.isAlive() || this.isDoused()) return;
        this.getNavigation().stop();
        this.setDeltaMovement(0, Math.min(this.getDeltaMovement().y, 0), 0);
        this.moves.start(Move.DAZE);
        this.playSound(Content.CONSTANTAN_FAINT.get(), 1, 1);
    }

    /** Whether it has no fire at the moment. */
    public boolean isOut() {
        return this.moves.is(Move.DAZE) && this.moves.phase() < 3;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Whatever comes from somewhere has to get through that first, and so does lightning.
        ForceField shield = this.level().isClientSide ? null : this.shield();
        if (shield != null && (source.getSourcePosition() != null || source.is(Content.CANNOT_HURT_FORCE_FIELDS)) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return shield.hurt(source, amount);
        return super.hurt(source, amount);
    }

    @Override
    public void setDoused(boolean doused) {
        super.setDoused(doused);
        if (doused && this.shield != null) this.shield.fade();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        // One that is new here, or has just been lit again, only has to squeeze.
        if (this.shield() == null && this.moves.idle() && !this.isDoused()) this.moves.start(Move.DAZE, 3);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.moves.is(Move.DAZE);
    }

    @Override
    protected boolean floatsDown() {
        return !this.isOut();
    }

    // Where to push somebody

    /** How badly it ends for somebody who is pushed this way, from 0 to about 1. */
    private double peril(LivingEntity target, Vec3 way) {
        Level level = this.level();
        double y = target.getY();
        for (double far = 0.5; far <= PUSH - 2; far += 0.5) {
            Vec3 at = target.position().add(way.scale(far));
            BlockPos feet = BlockPos.containing(at.x, y + 0.1, at.z), eyes = BlockPos.containing(at.x, y + target.getEyeHeight(), at.z);
            BlockState wall = level.getBlockState(eyes);
            if (wall.isSuffocating(level, eyes)) return 1 - far * 0.07;
            if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
                if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return 0;
                y = feet.getY() + 1;
                continue;
            }
            int drop = 0;
            BlockPos below = feet;
            while (drop < CLIFF && level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getBlockState(below.below()).getCollisionShape(level, below.below()).isEmpty() && level.getFluidState(below).isEmpty()) {
                below = below.below();
                drop++;
            }
            if (level.getFluidState(below).is(FluidTags.LAVA) && !target.fireImmune()) return 1.05 - far * 0.07;
            if (drop >= CLIFF) return 1.1 - far * 0.07;
            y -= drop;
        }
        return 0;
    }

    private void plan(LivingEntity target) {
        Vec3 direct = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        this.plan = direct;
        this.start = null;
        this.planned = this.tickCount;
        // It would rather not go all the way around somebody.
        double best = 0.05;
        for (int i = 0; i < DIRECTIONS; i++) {
            Vec3 way = i == 0 ? direct : new Vec3(1, 0, 0).yRot(i * Mth.TWO_PI / DIRECTIONS);
            double turn = 1 - way.dot(direct), worth = this.peril(target, way) - turn * 0.25;
            if (worth <= best) continue;
            Vec3 start = target.position().subtract(way.scale(START));
            if (turn > 0.05 && !LineNavigation.isStraight(this, start.with(Direction.Axis.Y, target.getY()), target.position())) continue;
            best = worth;
            this.plan = way;
            this.start = turn > 0.05 ? start : null;
        }
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (!this.moves.idle()) return;
        if (!this.isReady() || this.shield() == null || !sees || distance > RANGE) {
            this.plan = null;
            this.waited = 0;
            if (!sees || distance > RANGE - 3) this.approach(target, 1.1);
            else {
                this.getNavigation().stop();
                this.watch(target);
            }
            return;
        }
        this.watch(target);
        if (this.plan == null || this.tickCount - this.planned > 25) this.plan(target);
        Vec3 way = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        boolean there = this.start == null || way.dot(this.plan) > 0.94;
        if (there || ++this.waited > PATIENCE) {
            this.plan = null;
            this.waited = 0;
            this.getNavigation().stop();
            this.heading = way;
            this.moves.start(Move.RAM);
            this.playSound(Content.CONSTANTAN_SQUEEZE.get(), 0.9F, 1.05F);
        } else if (this.getNavigation().isDone() || this.tickCount % 10 == 0) {
            if (!this.getNavigation().moveTo(this.start.x, target.getY(), this.start.z, 1.35) && this.getNavigation().isDone()) this.waited += 20;
        }
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.RAM)) this.rest(REST);
        this.plan = null;
    }

    // How far its shield reaches in the direction it goes to
    private double reach() {
        return SIZE / 2 / Math.max(Math.abs(this.heading.x), Math.abs(this.heading.z));
    }

    private boolean isWallAhead() {
        return Cage.clip(this, this.position().add(0, 1.3, 0), this.heading, this.reach() + RUSH * 0.6).getType() != HitResult.Type.MISS;
    }

    private boolean isEdgeAhead() {
        return this.onGround() && GlideControl.step(this, BlockPos.containing(this.position().add(this.heading.scale(0.7)).add(0, 0.1, 0))) == null;
    }

    private void face() {
        float yaw = (float) (Mth.atan2(this.heading.z, this.heading.x) * Mth.RAD_TO_DEG) - 90;
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 24));
        this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.DAZE) this.recover(level, ticks);
        else if (move == Move.RAM) this.ram(level, ticks);
    }

    private void ram(ServerLevel level, int ticks) {
        LivingEntity target = this.getTarget();
        if (this.shield() == null) {
            this.rest(REST);
            return;
        }
        if (this.moves.phase() == 0 && ticks < SET && target != null) this.heading = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        this.face();
        this.line().dash(this.moves.phase() == 1 ? this.heading.scale(RUSH) : Vec3.ZERO);
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks < WINDUP) return;
                this.left = PUSH + (target == null ? 0 : Math.min(this.distanceTo(target), RANGE));
                this.playSound(Content.CONSTANTAN_RUSH.get(), 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
                this.moves.nextPhase();
            }
            case 1 -> {
                this.left -= RUSH;
                boolean wall = this.isWallAhead();
                // Nobody left in front of it.
                boolean past = target == null || target.position().subtract(this.position()).dot(this.heading) < -1;
                if (!wall && !past && this.left > 0 && !this.isEdgeAhead()) return;
                this.line().dash(Vec3.ZERO);
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                this.free = 0;
                this.stuck = List.of();
                this.retreats = wall;
                this.moves.nextPhase();
                if (!wall) this.moves.nextPhase();
                else this.playSound(Content.CONSTANTAN_HIT.get(), 1, 0.85F);
            }
            case 2 -> {
                // As long as somebody is in between.
                List<LivingEntity> held = level.getEntitiesOfClass(LivingEntity.class, this.shield.getBoundingBox().inflate(0.4), other -> other.isInWall() && this.shield.touches(other));
                if (!held.isEmpty()) this.stuck = held;
                this.free = held.isEmpty() ? this.free + 1 : 0;
                if (this.free > 8 || ticks >= PRESS) this.moves.nextPhase();
            }
            default -> {
                // Straight back, and whoever is in the wall gets out of there. Players do that by themselves.
                if (this.retreats) {
                    this.line().dash(this.heading.scale(-RETREAT));
                    for (LivingEntity other : this.stuck) {
                        Vec3 movement = other.getDeltaMovement();
                        if (!(other instanceof Player) && other.isInWall()) other.setDeltaMovement(-this.heading.x * ESCAPE, movement.y, -this.heading.z * ESCAPE);
                    }
                }
                if (ticks >= BRAKE) this.rest(REST);
            }
        }
    }

    private void recover(ServerLevel level, int ticks) {
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks == 8) level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 6, 0.2, 0.1, 0.2, 0.01);
                if (ticks >= LIES) this.moves.nextPhase();
            }
            case 1 -> {
                if (ticks >= RISES) this.moves.nextPhase();
            }
            case 2 -> {
                if (ticks == 4 || ticks == 12 || ticks == 20) this.playSound(Content.CONSTANTAN_RATTLE.get(), 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
                if (ticks >= SHAKES) this.moves.nextPhase();
            }
            default -> {
                if (ticks == 1) this.playSound(Content.CONSTANTAN_SQUEEZE.get(), 1, 1);
                if (ticks < SQUEEZES) return;
                this.shield = ForceField.bubble(level, this, SIZE, SHIELD);
                this.jolt();
                level.sendParticles(this.flame(), this.getX(), this.getY(0.5), this.getZ(), 12, 0.2, 0.3, 0.2, 0.03);
                this.rest(12);
            }
        }
    }

    // Looks

    @Override
    protected void smoke() {
        if (!this.isOut()) {
            super.smoke();
            return;
        }
        if (this.random.nextInt(4) == 0) this.addParticle(ParticleTypes.SMOKE, 0.02);
    }

    @Override
    protected float spinSpeed() {
        return this.isOut() ? 0 : this.moves.is(Move.DAZE) ? 2 : this.moves.is(Move.RAM) ? this.moves.phase() == 1 ? 0.2F : 0.6F : super.spinSpeed();
    }
}

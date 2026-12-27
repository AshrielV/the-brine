package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * A fencer. Nothing that somebody strikes or shoots at it with gets through its {@link MithrilGuard guard}, and whoever strikes it has its rod
 * between their ribs right away. Of its own accord it only strikes at those who do not look its way: it stays close, dashes around its target, and
 * stabs as soon as it is beside or behind them.
 */
public class MithrilFlicker extends MetalFlicker implements MithrilMob {
    private static final EntityDataAccessor<Integer> GUARD = SynchedEntityData.defineId(MithrilFlicker.class, EntityDataSerializers.INT);
    /** How far the rod goes. */
    private static final EntityDataAccessor<Float> FAR = SynchedEntityData.defineId(MithrilFlicker.class, EntityDataSerializers.FLOAT);
    /** Ticks until the rod is there and until it is back, on its own account and in answer to a blow. */
    public static final int JAB = 6, JAB_END = 15, RIPOSTE = 4, RIPOSTE_END = 12;
    /** Ticks for which it dashes, and until it stands. */
    public static final int DASH = 5, DASH_END = 8;
    /** How far the rod goes, from its middle, and from how far away it lunges at whoever has struck it. */
    private static final double REACH = 2.9, LUNGE = 4.2;
    /** Blocks per tick, and how far it goes around somebody in one dash at most. */
    private static final double DASH_PACE = 0.66;
    /** How far it has to be from where its target looks to strike of its own accord, in radians. */
    private static final double FLANK = Math.PI / 2;
    /** Monsters and the like never take their eyes off it. But they cannot follow a dash that fast, so for this many ticks after one it strikes them anyway. */
    private static final int OPENING = 12;
    private static final int REST = 22;

    private final MithrilGuard guard = new MithrilGuard(this, GUARD);
    /** Whom it stabs. */
    @Nullable
    private LivingEntity foe;
    private int dashRest, opening, side = 1, sideTicks;
    /** How far around its target it gets in each tick of the dash, in radians, and how far from them that ends. */
    private double turn, close;

    public MithrilFlicker(EntityType<? extends MithrilFlicker> type, Level level) {
        super(type, level, Metal.MITHRIL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARD, 0);
        builder.define(FAR, 2F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (GUARD.equals(data) && this.guard != null) this.guard.check();
    }

    @Override
    public MithrilGuard guard() {
        return this.guard;
    }

    @Override
    public boolean isGuarding() {
        return !this.guard.isBroken() && !this.isDoused() && this.isAlive();
    }

    /** How far the rod goes, in blocks from its middle. */
    public float far() {
        return this.entityData.get(FAR);
    }

    // Footwork

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (!this.moves.idle()) {
            this.getNavigation().stop();
            return;
        }
        this.watch(target);
        double gap = Kick.gap(this, target), around = around(target, this.position()), off = wrap(behind(target) - around);
        boolean back = Math.abs(off) < 0.9;
        if (sees && !this.isDoused() && gap < REACH + 0.6) {
            if (this.isReady() && gap < REACH - 0.3 && (Math.PI - Math.abs(off) >= FLANK || this.opening > 0)) {
                this.stab(target, Move.JAB);
                return;
            }
            if (!back && this.dashRest <= 0 && (this.onGround() || this.isBathing()) && this.plan(target, around, off)) {
                this.getNavigation().stop();
                this.moves.start(Move.SIDESTEP);
                this.playSound(Content.MITHRIL_DASH.get(), 0.9F, 0.95F + this.random.nextFloat() * 0.1F);
                return;
            }
        }
        // It keeps moving, always towards their back.
        if (--this.sideTicks <= 0) {
            this.side = off > 0 ? 1 : -1;
            this.sideTicks = 12 + this.random.nextInt(14);
        }
        Footwork.hold(this, target, distance, sees, 1.2 + target.getBbWidth() / 2, 1.9 + target.getBbWidth() / 2, 1.15, back ? 0 : this.side * 0.75);
    }

    /** Where somebody has their back, counted like atan2(z, x). */
    private static double behind(LivingEntity target) {
        Vec3 look = Vec3.directionFromRotation(0, target.getYHeadRot());
        return Mth.atan2(-look.z, -look.x);
    }

    private static double around(LivingEntity target, Vec3 at) {
        return Mth.atan2(at.z - target.getZ(), at.x - target.getX());
    }

    private static double wrap(double angle) {
        return angle - Math.PI * 2 * Math.round(angle / (Math.PI * 2));
    }

    /** Works out a dash. If there is something in the way it tries the other side. */
    private boolean plan(LivingEntity target, double around, double off) {
        this.close = 1.5 + target.getBbWidth() / 2;
        double step = DASH_PACE / this.close, needed = Math.min(Math.abs(off) / DASH, step);
        for (double turn : new double[]{Math.signum(off) * needed, -Math.signum(off) * step}) {
            if (!this.isFree(target, around, turn)) continue;
            this.turn = turn;
            return true;
        }
        return false;
    }

    private boolean isFree(LivingEntity target, double around, double turn) {
        BlockPos at = BlockPos.containing(this.position().add(0, 0.1, 0));
        for (int tick = 1; tick <= DASH + 1; tick++) {
            double angle = around + turn * tick;
            at = GlideControl.step(this, BlockPos.containing(target.getX() + Math.cos(angle) * this.close, at.getY(), target.getZ() + Math.sin(angle) * this.close));
            if (at == null) return false;
        }
        return true;
    }

    private boolean isDashing() {
        return this.moves.is(Move.SIDESTEP) && this.moves.ticks() < DASH;
    }

    private void dash(int ticks) {
        LivingEntity target = this.getTarget();
        this.getNavigation().stop();
        if (target == null || ticks >= DASH) {
            if (ticks <= DASH) this.setDeltaMovement(this.getDeltaMovement().multiply(0.25, 1, 0.25));
            if (target != null) this.face(target);
            if (target != null && ticks < DASH_END) return;
            this.moves.end();
            this.dashRest = 14 + this.random.nextInt(16);
            if (!(target instanceof Player)) this.opening = OPENING;
            // Out of the dash right into the stab.
            this.rest = Math.min(this.rest, 1);
            return;
        }
        double angle = around(target, this.position()) + this.turn, distance = target.position().subtract(this.position()).horizontalDistance();
        double radius = Mth.lerp(0.45, distance, this.close);
        Vec3 way = new Vec3(target.getX() + Math.cos(angle) * radius - this.getX(), 0, target.getZ() + Math.sin(angle) * radius - this.getZ());
        double length = way.length();
        if (length > DASH_PACE * 1.3) way = way.scale(DASH_PACE * 1.3 / length);
        // Pressed to the ground, so that it goes down steps with it.
        this.setDeltaMovement(way.x, this.onGround() ? -0.1 : this.getDeltaMovement().y - 0.08, way.z);
        this.hasImpulse = true;
        this.face(target);
    }

    private void face(LivingEntity other) {
        Vec3 way = other.position().subtract(this.position());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
        this.watch(other);
    }

    // The rod

    private void stab(LivingEntity foe, Move how) {
        this.foe = foe;
        this.opening = 0;
        this.entityData.set(FAR, Kick.guess(this, foe, REACH));
        this.getNavigation().stop();
        this.face(foe);
        this.moves.start(how);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case SIDESTEP -> this.dash(ticks);
            case JAB -> this.stab(level, ticks, JAB, JAB_END);
            case RIPOSTE -> this.stab(level, ticks, RIPOSTE, RIPOSTE_END);
            default -> {
            }
        }
    }

    private void stab(ServerLevel level, int ticks, int hit, int end) {
        LivingEntity foe = this.foe;
        this.getNavigation().stop();
        if (foe != null && foe.isAlive() && ticks <= hit) {
            this.face(foe);
            double gap = Kick.gap(this, foe);
            if (ticks == hit - 3 && gap > 1.4) {
                Vec3 way = foe.position().subtract(this.position()).multiply(1, 0, 1).normalize().scale(Math.min((gap - 1.2) * 0.32, 0.85));
                this.push(way.x, this.onGround() ? 0.05 : 0, way.z);
                this.hasImpulse = true;
            }
            if (ticks == hit) {
                this.playSound(Content.MITHRIL_STAB.get(), 0.9F, 0.95F + this.random.nextFloat() * 0.1F);
                this.entityData.set(FAR, Kick.guess(this, foe, REACH));
                if (gap < REACH && this.hasLineOfSight(foe) && this.doHurtTarget(foe)) {
                    Vec3 at = Combat.center(this).lerp(Combat.center(foe), Mth.clamp(gap / Math.max(gap + foe.getBbWidth() / 2, 0.1), 0, 1));
                    level.sendParticles(Glint.glow(Metal.MITHRIL, 0.7F), at.x, at.y, at.z, 5, 0.05, 0.05, 0.05, 0.1);
                }
            }
        }
        if (ticks < end) return;
        this.foe = null;
        this.rest(this.guard.isBroken() ? REST * 2 : REST + this.random.nextInt(10));
    }

    // What others do to it

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || amount <= 0 || !this.isGuarding() || this.isInvulnerableTo(source) || !MithrilGuard.covers(source)) return super.hurt(source, amount);
        if (!MithrilGuard.isBrokenBy(source)) {
            this.parry(level, source);
            return false;
        }
        if (!super.hurt(source, amount)) return false;
        if (this.isAlive()) {
            this.guard.shatter(level);
            this.foe = null;
            this.rest(REST);
        }
        return true;
    }

    private void parry(ServerLevel level, DamageSource source) {
        Entity direct = source.getDirectEntity();
        this.guard.beat(level, direct.getEyePosition());
        if (!(source.getEntity() instanceof LivingEntity attacker) || Combat.spares(this, attacker) || !this.canAttack(attacker)) return;
        if (this.getTarget() == null) this.setTarget(attacker);
        // Nobody gets to strike it without having to pay for it, but a stab that is under way does not begin anew.
        boolean stabs = this.moves.is(Move.RIPOSTE) && this.moves.ticks() <= RIPOSTE;
        if (!stabs && Kick.gap(this, attacker) < LUNGE) this.stab(attacker, Move.RIPOSTE);
    }

    @Override
    public ProjectileDeflection deflection(Projectile shot) {
        ProjectileDeflection parried = this.guard.deflect(shot);
        return parried == null ? super.deflection(shot) : parried;
    }

    // Moving

    @Override
    protected boolean floatsDown() {
        return !this.isDashing();
    }

    @Override
    protected void customServerAiStep() {
        Vec3 movement = this.getDeltaMovement();
        super.customServerAiStep();
        if (this.isDashing()) this.setDeltaMovement(movement);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isDashing() && this.isControlledByLocalInstance()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.calculateEntityAnimation(true);
        } else super.travel(input);
    }

    /** Clients would see it a few blocks behind where it is. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, this.moves.is(Move.SIDESTEP) || this.moves.is(Move.RIPOSTE) ? 1 : steps);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        this.dashRest--;
        this.opening--;
        // Clients have to know when to raise the rods.
        this.setAggressive(this.getTarget() != null);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isAlive()) this.guard.tick();
    }

    @Override
    protected void show() {
        if (this.isDashing()) {
            Vec3 back = this.position().subtract(this.xo, this.yo, this.zo);
            for (int i = 0; i < 3; i++) {
                double share = this.random.nextDouble();
                this.level().addParticle(Glint.glow(Metal.MITHRIL, 0.5F), this.getRandomX(0.4) - back.x * share, this.getRandomY(), this.getRandomZ(0.4) - back.z * share, back.x * 0.05, 0, back.z * 0.05);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.guard.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.guard.load(tag);
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * An acrobat. It takes off like a helicopter, does a pirouette at the top, and comes down on its target like a dart. After that it needs a
 * second to get its breath back, and whoever does not use that gets stabbed before it dances away. It does cartwheels out of the way of shots.
 */
public class AluminumFlicker extends MetalFlicker {
    /** Ticks its fan takes to get going, of the way up, and of the pirouette. */
    public static final int WIND = 11, RISE = 16, PIROUETTE = 12;
    /** Ticks it stands still where it came down, until the stab lands, and until that is over. */
    public static final int POISE = 20, JAB = 5, JAB_END = 11;
    /** Ticks of each of the two hops it leaves with, and of a cartwheel. */
    public static final int HOP = 12, DANCE = 2 * HOP, WHEEL = 11;
    /** Where it is on its way: the whole of the rise, or the direction of the dive, the hops or the cartwheel. */
    private static final EntityDataAccessor<Vector3f> HEADING = SynchedEntityData.defineId(AluminumFlicker.class, EntityDataSerializers.VECTOR3);

    private static final double RANGE = 12, HIGHEST = 6.5, LOWEST = 2.4;
    /** Blocks per tick, at first and at most, and how much faster it gets with every tick. */
    private static final double DIVE = 0.45, DIVE_MOST = 2, DIVE_MORE = 0.3;
    /** How far it can turn towards its target in each tick of the dive, in radians. Whoever keeps running gets away. */
    private static final double TURN = 0.015;
    /** Ticks before the dive at which it picks the spot. Whoever steps aside then is not there any more. */
    private static final int AIM = 3;
    private static final int LONGEST_DIVE = 30, REST = 24;
    private static final float JAB_DAMAGE = 2;
    private static final double JAB_REACH = 2.7;
    /** Blocks per tick at which it dances, and about how far each hop goes. */
    private static final double DANCE_PACE = 0.3, HOP_LENGTH = 3.3;
    /** Ticks before something hits it at which it notices. */
    private static final int NOTICE = 6;

    private Vec3 from = Vec3.ZERO, spot = Vec3.ZERO;
    private boolean struck, startled;
    /** Ticks until it can do another cartwheel. */
    private int dizzy;
    private int side = 1, sideTicks;

    public AluminumFlicker(EntityType<? extends AluminumFlicker> type, Level level) {
        super(type, level, Metal.ALUMINUM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEADING, new Vector3f(0, 1, 0));
    }

    public Vec3 heading() {
        return new Vec3(this.entityData.get(HEADING));
    }

    private void headFor(Vec3 way) {
        this.entityData.set(HEADING, way.toVector3f());
    }

    /** Which way it is going after this share of the rise: it slows down, first upwards and then ahead. */
    public static Vec3 slope(Vec3 rise, float share) {
        double left = Math.max(1 - share, 0.02);
        return new Vec3(rise.x * 1.5 * Math.sqrt(left), rise.y * 2 * left, rise.z * 1.5 * Math.sqrt(left)).normalize();
    }

    private static Vec3 climb(Vec3 rise, double share) {
        double left = Math.max(1 - share, 0), ahead = 1 - left * Math.sqrt(left);
        return new Vec3(rise.x * ahead, rise.y * (1 - left * left), rise.z * ahead);
    }

    // Choosing what to do

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (!this.moves.idle()) {
            this.getNavigation().stop();
            return;
        }
        this.watch(target);
        if (this.isReady() && sees && distance < RANGE && (this.onGround() || this.isBathing())) {
            if (this.summit(target) != null) {
                this.moves.start(Move.LEAP);
                this.getNavigation().stop();
                return;
            }
            // Under a low ceiling this is all it can do.
            if (Kick.gap(this, target) < JAB_REACH - 0.6) {
                this.moves.start(Move.JAB);
                return;
            }
        }
        if (--this.sideTicks <= 0) {
            this.side = -this.side;
            this.sideTicks = 30 + this.random.nextInt(50);
        }
        boolean cramped = this.rest <= 0 && this.summit(target) == null;
        Footwork.hold(this, target, distance, sees, cramped ? 0 : 4.5, cramped ? JAB_REACH - 0.8 : 9, 1, this.side);
    }

    /** How to get to the point above its target from which it can dive, or null if there is no room for that. */
    @Nullable
    private Vec3 summit(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position()), flat = way.multiply(1, 0, 1);
        double far = flat.length(), ahead = far < 0.1 ? 0 : Math.max(0, far - 2.8) / far;
        for (double height : new double[]{HIGHEST, HIGHEST * 0.6, LOWEST}) {
            Vec3 rise = flat.scale(ahead).add(0, Math.max(way.y, 0) + height, 0);
            if (this.isClear(rise, target)) return rise;
        }
        return null;
    }

    private boolean isClear(Vec3 rise, LivingEntity target) {
        Vec3 last = this.position();
        // Its rods need some room above it as well.
        AABB box = this.getBoundingBox().deflate(0.05).expandTowards(0, 0.7, 0);
        for (int step = 1; step <= 5; step++) {
            Vec3 next = this.position().add(climb(rise, step / 5.0));
            if (!this.level().noCollision(this, box.move(next.subtract(this.position())))) return false;
            if (this.level().clip(new ClipContext(last.add(0, 0.6, 0), next.add(0, 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) return false;
            last = next;
        }
        return Combat.isClear(this, last.add(0, 0.6, 0), Combat.center(target));
    }

    // Doing it

    private boolean flies() {
        return switch (this.moves.current()) {
            case LEAP -> this.moves.phase() > 0 && this.moves.phase() < 4;
            case DANCE, WHEEL -> true;
            default -> false;
        };
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case LEAP -> this.leap(level, ticks);
            case JAB -> this.jab(ticks);
            case DANCE -> this.dance(ticks);
            case WHEEL -> this.roll(ticks);
            default -> {
            }
        }
    }

    private void leap(ServerLevel level, int ticks) {
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive()) target = null;
        this.getNavigation().stop();
        if (target != null && this.moves.phase() != 3) this.watch(target);
        switch (this.moves.phase()) {
            case 0 -> {
                // It is loudest on the way up, and goes along with it.
                if (ticks == 1) level.playSound(null, this, Content.ALUMINUM_WIND.get(), this.getSoundSource(), 1.1F, 1);
                if (ticks < WIND) return;
                Vec3 rise = target == null ? null : this.summit(target);
                if (rise == null) {
                    this.rest(REST / 2);
                    return;
                }
                this.from = this.position();
                this.headFor(rise);
                this.moves.nextPhase();
                this.fly(climb(rise, 1.0 / RISE));
            }
            case 1 -> {
                if (ticks >= RISE || ticks > 1 && (this.horizontalCollision || this.verticalCollision && !this.onGround())) {
                    this.moves.nextPhase();
                    this.fly(this.getDeltaMovement().scale(0.3));
                } else this.fly(this.from.add(climb(this.heading(), (ticks + 1.0) / RISE)).subtract(this.position()));
            }
            case 2 -> {
                this.fly(this.getDeltaMovement().scale(0.6).add(0, Math.sin(ticks * Math.PI / PIROUETTE * 2) * 0.02, 0));
                if (ticks <= PIROUETTE - AIM) this.spot = target == null ? this.position().subtract(0, 5, 0) : target.position().add(0, target.getBbHeight() * 0.4, 0);
                if (ticks < PIROUETTE) return;
                Vec3 aim = this.spot.subtract(this.position().add(0, 0.6, 0)).normalize();
                // It comes from above, whatever happens.
                if (aim.y > -0.3) aim = new Vec3(aim.x, -0.3, aim.z).normalize();
                this.headFor(aim);
                this.struck = false;
                this.moves.nextPhase();
                this.playSound(Content.ALUMINUM_DART.get(), 1.2F, 1);
                this.fly(aim.scale(DIVE));
            }
            case 3 -> this.dive(level, target, ticks);
            default -> {
                if (!this.startled && ticks < POISE) return;
                boolean stabs = !this.startled && target != null && this.hasLineOfSight(target) && Kick.gap(this, target) < JAB_REACH + 0.8;
                if (stabs) this.moves.start(Move.JAB);
                else this.leave(target);
            }
        }
    }

    private void fly(Vec3 movement) {
        this.setDeltaMovement(movement);
        this.hasImpulse = true;
    }

    private void dive(ServerLevel level, @Nullable LivingEntity target, int ticks) {
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        boolean landed = this.onGround() || ticks > 1 && (this.horizontalCollision || this.verticalCollision) || this.isInWater() || this.isBathing() || ticks > LONGEST_DIVE;
        if (!this.struck) {
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(moved.scale(-1)).inflate(0.5))) {
                if (Combat.spares(this, entity) || !Combat.brushes(this, moved, entity, landed ? 0.4 : 0.15)) continue;
                this.struck = true;
                if (!this.doHurtTarget(entity)) continue;
                Vec3 way = this.heading().multiply(1, 0, 1);
                entity.push(way.x * 0.35, 0.1, way.z * 0.35);
                this.jolt();
            }
        }
        if (landed) {
            this.fly(new Vec3(0, 0, 0));
            this.startled = false;
            this.moves.nextPhase();
            this.playSound(Content.ALUMINUM_LAND.get(), 1, 1);
            return;
        }
        Vec3 heading = this.heading();
        if (target != null && !this.struck) {
            heading = Combat.turn(heading, Combat.center(target).subtract(Combat.center(this)).normalize(), TURN);
            if (heading.y > -0.25) heading = new Vec3(heading.x, -0.25, heading.z).normalize();
            this.headFor(heading);
        }
        this.fly(heading.scale(Math.min(DIVE + ticks * DIVE_MORE, DIVE_MOST)));
    }

    private void jab(int ticks) {
        LivingEntity target = this.getTarget();
        this.getNavigation().stop();
        if (target != null) {
            this.watch(target);
            this.setYRot(this.getYHeadRot());
            if (ticks == JAB - 2 && Kick.gap(this, target) > 1) {
                Vec3 way = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
                this.push(way.x * 0.3, 0.06, way.z * 0.3);
            }
            if (ticks == JAB) {
                this.playSound(Content.ALUMINUM_JAB.get(), 0.9F, 1);
                if (Kick.gap(this, target) < JAB_REACH && this.hasLineOfSight(target) && target.hurt(this.damageSources().mobAttack(this), JAB_DAMAGE)) this.jolt();
            }
        }
        if (ticks >= JAB_END) this.leave(target);
    }

    /** Off it goes. */
    private void leave(@Nullable LivingEntity target) {
        Vec3 away = target == null ? this.getLookAngle().scale(-1) : this.position().subtract(target.position());
        away = away.multiply(1, 0, 1).lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.multiply(1, 0, 1).normalize();
        Vec3 way = this.freeWay(away.yRot((this.random.nextFloat() - 0.5F) * 1.4F), HOP_LENGTH);
        this.headFor(way == null ? Vec3.ZERO : way);
        this.moves.start(Move.DANCE);
    }

    private void dance(int ticks) {
        LivingEntity target = this.getTarget();
        if (target != null) this.watch(target);
        this.getNavigation().stop();
        if (ticks >= DANCE) {
            this.rest(REST + this.random.nextInt(16));
            return;
        }
        int hop = ticks % HOP;
        if (hop == 0) {
            this.playSound(Content.ALUMINUM_DANCE.get(), 0.8F, 1 + ticks * 0.015F);
            // Every hop goes a little to the other side.
            if (ticks > 0) {
                Vec3 way = this.freeWay(this.heading().yRot(this.random.nextBoolean() ? 0.8F : -0.8F), HOP_LENGTH);
                this.headFor(way == null ? Vec3.ZERO : way);
            }
        }
        this.fly(this.hop(this.heading(), DANCE_PACE, 0.27, hop, HOP));
    }

    private Vec3 hop(Vec3 way, double pace, double height, int ticks, int length) {
        double share = (ticks + 0.5) / length;
        return way.scale(pace * (1.15 - 0.5 * share)).add(0, height * Math.cos(share * Math.PI), 0);
    }

    /** The direction closest to this one in which it can go so far without falling off or into something, or null. */
    @Nullable
    private Vec3 freeWay(Vec3 wanted, double length) {
        for (int turn : new int[]{0, 40, -40, 80, -80, 125, -125}) {
            Vec3 way = wanted.yRot(turn * Mth.DEG_TO_RAD);
            if (way.lengthSqr() > 0.5 && this.isFree(way, length)) return way;
        }
        return null;
    }

    private boolean isFree(Vec3 way, double length) {
        BlockPos at = BlockPos.containing(this.position().add(0, 0.1, 0));
        for (double d = 0.8; d <= length + 0.4; d += 0.8) {
            Vec3 next = this.position().add(way.scale(d));
            at = GlideControl.step(this, BlockPos.containing(next.x, at.getY(), next.z));
            if (at == null) return false;
        }
        return true;
    }

    // Out of the way

    private void watchSky(ServerLevel level) {
        if (--this.dizzy > 0 || this.isDoused() || !this.onGround() && !this.isBathing()) return;
        if (!this.moves.idle() && !(this.moves.is(Move.LEAP) && this.moves.phase() == 0)) return;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(16), shot -> Combat.isThreat(this, shot) && Combat.flies(shot))) {
            Vec3 movement = shot.getDeltaMovement();
            if (Combat.arrival(shot, movement, this) > NOTICE) continue;
            Vec3 across = new Vec3(-movement.z, 0, movement.x);
            if (across.lengthSqr() < 1.0E-4) across = Vec3.directionFromRotation(0, this.random.nextFloat() * 360);
            across = across.normalize();
            // Rather to the side on which it is already.
            if (across.dot(Combat.center(this).subtract(shot.position())) < 0) across = across.scale(-1);
            if (!this.isFree(across, 2.4)) across = across.scale(-1);
            if (!this.isFree(across, 2.4)) continue;
            this.headFor(across);
            this.getNavigation().stop();
            this.moves.start(Move.WHEEL);
            this.playSound(Content.ALUMINUM_WHEEL.get(), 0.9F, 0.95F + this.random.nextFloat() * 0.1F);
            return;
        }
    }

    private void roll(int ticks) {
        double share = ticks / (double) WHEEL;
        if (ticks >= WHEEL) {
            this.moves.end();
            this.dizzy = 14 + this.random.nextInt(14);
            this.fly(this.getDeltaMovement().scale(0.4));
            return;
        }
        this.fly(this.heading().scale(0.44 * (1 - share * share * 0.8)).add(0, 0.17 * Math.cos((ticks + 0.5) / WHEEL * Math.PI), 0));
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        this.watchSky(level);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        // Caught, it leaves without the stab.
        if (source.getEntity() != null && this.moves.is(Move.LEAP) && this.moves.phase() == 4) this.startled = true;
        return true;
    }

    // Flying

    @Override
    protected boolean floatsDown() {
        return !this.flies();
    }

    @Override
    protected void customServerAiStep() {
        Vec3 movement = this.getDeltaMovement();
        super.customServerAiStep();
        if (this.flies()) this.setDeltaMovement(movement);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.flies() && this.isControlledByLocalInstance()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.calculateEntityAnimation(true);
        } else super.travel(input);
    }

    /** Clients would see it a few blocks behind where it is, and whoever it hits would get hurt before it is there. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, this.moves.is(Move.LEAP) ? 1 : steps);
    }

    // Looks

    @Override
    protected void show() {
        if (!this.moves.is(Move.LEAP)) return;
        if (this.moves.phase() == 3) {
            Vec3 back = this.heading().scale(-0.12);
            for (int i = 0; i < 3; i++) this.level().addParticle(this.flame(), this.getRandomX(0.4), this.getRandomY(), this.getRandomZ(0.4), back.x, back.y, back.z);
        } else if (this.moves.phase() == 4 && this.moves.ticks() == 1) {
            for (int i = 0; i < 12; i++) {
                double around = i * Math.PI / 6;
                this.level().addParticle(i % 3 == 0 ? ParticleTypes.CLOUD : this.flame(), this.getX() + Math.cos(around) * 0.3, this.getY() + 0.1, this.getZ() + Math.sin(around) * 0.3, Math.cos(around) * 0.14, 0.02, Math.sin(around) * 0.14);
            }
        }
    }

    @Override
    protected void smoke() {
        // Nothing to hide its tricks.
        if (this.moves.idle() || this.random.nextInt(3) == 0) super.smoke();
    }
}

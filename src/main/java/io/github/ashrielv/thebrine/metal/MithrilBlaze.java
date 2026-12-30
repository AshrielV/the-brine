package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Sweeps around its target in wide curves, so fast that it leaves images of itself behind, which turn into sparks. Then it comes close and waits.
 * Whoever strikes it finds out that its {@link MithrilGuard guard} is up, and that they are on its lance: it lifts them up and lets its power loose
 * on them, until they have hurt it enough.
 */
public class MithrilBlaze extends MetalBlaze implements MithrilMob {
    private static final EntityDataAccessor<Integer> GUARD = SynchedEntityData.defineId(MithrilBlaze.class, EntityDataSerializers.INT);
    /** Where the one on its lance was when it got them, seen from where it holds that. */
    private static final EntityDataAccessor<Vector3f> PIERCED = SynchedEntityData.defineId(MithrilBlaze.class, EntityDataSerializers.VECTOR3);
    /** How steeply it lifts them, in radians. */
    private static final EntityDataAccessor<Float> STEEPNESS = SynchedEntityData.defineId(MithrilBlaze.class, EntityDataSerializers.FLOAT);
    /** Ticks it gathers itself before a sweep, and until it has caught itself after that. */
    public static final int GATHER = 9, SETTLE = 8;
    /** Ticks until its lance is there, until somebody is up, and from one pulse to the next. */
    public static final int THRUST = 6, LIFT = 14, PULSE = 14;
    /** Ticks it needs to get away from somebody it has let go, and until a spark leaves the tip of its rod, and until that is back. */
    public static final int SPRING = 12, FLICK = 10, FLICK_END = 20;
    /** How high above its feet it holds the lance, and how far from there somebody is on it. */
    public static final double GRIP = 1, LANCE = 2.4;
    /** Blocks per tick. */
    private static final double SWEEP = 1.15;
    /** Blocks from one image to the next. */
    private static final double SPACING = 3.7;
    private static final double RANGE = 15, NEAR = 3.4, LUNGE = 6;
    /** How much it takes until it lets go of somebody. */
    private static final float ENOUGH = 10;
    private static final int REST = 40, PATIENCE = 90;

    private final MithrilGuard guard = new MithrilGuard(this, GUARD);
    private int side = 1, sideTicks, sweeps = 2, patience, lost;
    // The curve around somebody.
    private Vec3 middle = Vec3.ZERO;
    private double from, arc, out, wide, low, high, along, sinceImage;
    // Whoever is on its lance.
    @Nullable
    private LivingEntity victim;
    private Vec3 spot = Vec3.ZERO, away = Vec3.ZERO;
    private double floor, rise;
    private float taken;
    private int pulses, unmoved;
    /** Ticks until its owner gets the next spark. */
    private int gift = 200;

    public MithrilBlaze(EntityType<? extends MithrilBlaze> type, Level level) {
        super(type, level, Metal.MITHRIL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARD, 0);
        builder.define(PIERCED, new Vector3f(0, 0, 2));
        builder.define(STEEPNESS, 0F);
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
        return !this.guard.isBroken() && !this.isImpaling() && this.isAlive();
    }

    // Choosing what to do

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.IMPALE) || this.moves.is(Move.SWEEP) && this.moves.phase() == 1) return;
        this.watch(target);
        if (this.moves.is(Move.EN_GARDE)) {
            this.wait(target, distance, sees);
            return;
        }
        if (!this.moves.idle()) return;
        if (!sees) {
            Footwork.approach(this, target, 1.2);
            return;
        }
        this.hover().setAltitude(target.getY() + 0.5);
        // It has to have a guard to wait behind it.
        boolean waits = this.sweeps <= 0 && !this.guard.isBroken();
        if (this.isReady()) {
            if (!waits && distance < RANGE && this.tickCount % 3 == 0 && this.plan(target)) {
                this.sweeps--;
                this.moves.start(Move.SWEEP);
                return;
            }
            if (waits && distance < NEAR + 0.8) {
                this.patience = PATIENCE + this.random.nextInt(50);
                this.lost = 0;
                this.moves.start(Move.EN_GARDE);
                return;
            }
        }
        this.circle(target, distance, waits ? NEAR - 1 : 4.5, waits ? NEAR : 8, waits ? 1.3 : 1);
    }

    private void circle(LivingEntity target, double distance, double near, double far, double speed) {
        if (--this.sideTicks <= 0) {
            this.side = -this.side;
            this.sideTicks = 40 + this.random.nextInt(50);
        }
        Footwork.hold(this, target, distance, true, near, far, speed, this.side * 0.7);
    }

    /** Close to somebody, and does nothing else. */
    private void wait(LivingEntity target, double distance, boolean sees) {
        this.lost = sees && distance < NEAR * 2.4 ? 0 : this.lost + 1;
        if (this.moves.ticks() > this.patience || this.lost > 15 || this.guard.isBroken()) {
            this.sweeps = 1 + this.random.nextInt(2);
            this.rest(6);
            return;
        }
        this.hover().setAltitude(target.getY() + 0.35);
        Footwork.hold(this, target, distance, sees, NEAR - 1.2, NEAR, 0.7, this.side * 0.25);
    }

    @Override
    public void standDown() {
        // Whoever is on its lance does not get off only because it looks somewhere else.
        if (!this.isImpaling()) super.standDown();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        switch (move) {
            case SWEEP -> this.sweep(level, ticks);
            case IMPALE -> this.impale(level, ticks);
            case BESTOW -> this.bestow(level, ticks);
            // There is nobody left to wait for.
            case EN_GARDE -> {
                if (this.getTarget() == null) this.rest(10);
            }
            default -> {
            }
        }
    }

    // The sweep

    /** Which way around somebody it goes: 1 if that is to its left. */
    public int sweepSide() {
        return this.activeSide();
    }

    /** Looks for a way around somebody, as wide and as far as there is room for. */
    private boolean plan(LivingEntity target) {
        this.middle = target.position();
        Vec3 way = this.position().subtract(this.middle);
        this.from = Mth.atan2(way.z, way.x);
        this.out = Math.max(way.horizontalDistance(), 1.5);
        this.low = this.getY();
        this.high = target.getY() + 0.5;
        int first = this.random.nextBoolean() ? 1 : -1;
        AABB box = this.getBoundingBox().deflate(0.05);
        for (double wide : new double[]{7.5, 5.5, 4, 3}) {
            for (double arc : new double[]{3.6, 2.5, 1.5}) {
                for (int turn = 1; turn >= -1; turn -= 2) {
                    this.wide = wide;
                    this.arc = arc * first * turn * (0.9 + this.random.nextDouble() * 0.2);
                    boolean free = true;
                    for (double at = 0.06; at <= 1 && free; at += 0.06) free = this.level().noCollision(this, box.move(this.curve(at).subtract(this.position())));
                    if (!free) continue;
                    this.setActiveRod(0, this.arc > 0 ? 1 : -1);
                    return true;
                }
            }
        }
        return false;
    }

    /** Where it is on its way, from 0 to 1: away from somebody, around them and a little closer again, with a swing upwards. */
    private Vec3 curve(double at) {
        double around = this.from + this.arc * at, radius = Mth.lerp(ease(at * 2.5), this.out, this.wide);
        radius = Mth.lerp(ease((at - 0.65) / 0.35), radius, Math.min(this.wide, 4.4));
        return new Vec3(this.middle.x + Math.cos(around) * radius, Mth.lerp(ease(at * 2), this.low, this.high) + Math.sin(at * Math.PI) * Math.min(this.wide * 0.2, 1.3), this.middle.z + Math.sin(around) * radius);
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void sweep(ServerLevel level, int ticks) {
        LivingEntity target = this.getTarget();
        switch (this.moves.phase()) {
            case 0 -> {
                if (target == null) {
                    this.rest(10);
                    return;
                }
                // The other way first, like somebody who takes a run-up.
                Vec3 away = this.position().subtract(target.position()).multiply(1, 0, 1).normalize(), back = new Vec3(away.z, 0, -away.x).scale(this.activeSide());
                this.hover().drive(back.scale(0.09 * Math.max(0, 1 - ticks / (double) GATHER)), 0.35);
                if (ticks < GATHER) return;
                int side = this.activeSide();
                Vec3 way = this.position().subtract(target.position());
                this.middle = target.position();
                this.from = Mth.atan2(way.z, way.x);
                this.out = Math.max(way.horizontalDistance(), 1.5);
                this.low = this.getY();
                this.high = target.getY() + 0.5;
                this.arc = Math.abs(this.arc) * side;
                this.along = 0;
                this.sinceImage = SPACING * 0.6;
                this.moves.nextPhase();
                level.playSound(null, this, Content.MITHRIL_SWEEP.get(), this.getSoundSource(), 1.3F, 0.96F + this.random.nextFloat() * 0.08F);
                this.rush();
            }
            case 1 -> {
                this.sinceImage += this.position().subtract(this.xo, this.yo, this.zo).length();
                if (this.sinceImage >= SPACING) {
                    this.sinceImage = 0;
                    this.leaveImage(level, target);
                }
                if (target != null) {
                    this.watch(target);
                    Vec3 off = target.position().subtract(this.middle);
                    double length = off.length();
                    // It follows somebody who runs, but not somebody who is gone in no time.
                    this.middle = this.middle.add(length < 0.2 ? off : off.scale(0.2 / length));
                }
                if (this.along >= 1 || ticks > 2 && this.horizontalCollision) this.moves.nextPhase();
                else this.rush();
            }
            default -> {
                double left = 1 - ticks / (double) SETTLE;
                this.hover().drive(this.getDeltaMovement().scale(0.75 * left), 1);
                if (target != null) this.watch(target);
                if (ticks >= SETTLE) this.rest(this.sweeps > 0 ? 8 + this.random.nextInt(14) : 4);
            }
        }
    }

    private void rush() {
        double step = 0.02, pace = this.curve(this.along + step).distanceTo(this.curve(this.along)) / step;
        this.along += SWEEP * (0.62 + 0.38 * Math.sin(Math.min(this.along * 1.15 + 0.1, 1) * Math.PI)) / Math.max(pace, 0.5);
        this.hover().drive(this.curve(Math.min(this.along, 1)).subtract(this.position()), 1);
        this.hasImpulse = true;
    }

    private void leaveImage(ServerLevel level, @Nullable LivingEntity target) {
        // The first ones are not the first to come: nobody knows from where the next one flies at them.
        level.addFreshEntity(new Afterimage(this, target, 16 + this.random.nextInt(16)));
    }

    // The lance

    /** Whether somebody is on its lance. */
    public boolean isImpaling() {
        return this.moves.is(Move.IMPALE) && (this.moves.phase() == 1 || this.moves.phase() == 2);
    }

    /** Where the middle of the one on its lance is, seen from its feet. */
    public Vec3 hold(float partialTick) {
        float up = this.moves.phase() > 1 ? 1 : this.moves.phase() < 1 ? 0 : (float) ease(this.moves.ticks(partialTick) / LIFT);
        return this.hold(up, this.entityData.get(STEEPNESS));
    }

    private Vec3 hold(double up, double steepness) {
        Vec3 start = new Vec3(this.entityData.get(PIERCED));
        double flat = Math.max(start.horizontalDistance(), 0.01), length = Mth.lerp(up, start.length(), LANCE), pitch = Mth.lerp(up, Mth.atan2(start.y, flat), steepness);
        return new Vec3(start.x / flat * Math.cos(pitch) * length, GRIP + Math.sin(pitch) * length, start.z / flat * Math.cos(pitch) * length);
    }

    private static boolean canLift(LivingEntity target) {
        return !target.getType().is(Content.CANNOT_BE_CAGED) && target.getBbWidth() <= 1.7F && target.getBbHeight() <= 3.2F && !(target.getVehicle() instanceof MithrilBlaze) && !target.isVehicle();
    }

    private void impale(ServerLevel level, int ticks) {
        LivingEntity victim = this.victim;
        this.hasImpulse = true;
        switch (this.moves.phase()) {
            case 0 -> this.thrust(level, ticks);
            case 1 -> {
                if (this.isHeld(victim)) {
                    this.carry(ticks / (double) LIFT);
                    if (ticks == 5 && victim instanceof Player player) player.displayClientMessage(Component.translatable("the_brine.impaled", this.getDisplayName()), true);
                    if (ticks >= LIFT) this.moves.nextPhase();
                } else this.spring(false);
            }
            case 2 -> {
                if (this.isHeld(victim)) {
                    this.carry(1);
                    if (ticks % PULSE == PULSE - 1) this.pulse(level, victim);
                } else this.spring(false);
            }
            default -> {
                double left = 1 - ticks / (double) SPRING;
                this.hover().drive(this.away.scale(0.72 * left).add(0, 0.34 * left * left, 0), 1);
                if (ticks < SPRING) return;
                this.victim = null;
                this.sweeps = 2;
                this.rest(REST);
            }
        }
    }

    private boolean isHeld(@Nullable LivingEntity victim) {
        return victim != null && victim.isAlive() && victim.getVehicle() == this;
    }

    private void thrust(ServerLevel level, int ticks) {
        LivingEntity victim = this.victim;
        if (victim == null || !victim.isAlive() || this.distanceTo(victim) > LUNGE + 3) {
            this.rest(10);
            return;
        }
        this.watch(victim);
        this.face(victim.position().subtract(this.position()));
        Vec3 grip = this.position().add(0, GRIP, 0), way = Combat.center(victim).subtract(grip);
        double gap = way.length();
        if (ticks < THRUST / 2) {
            this.hover().drive(way.scale(-0.14 / gap), 0.6);
            return;
        }
        double ahead = Mth.clamp(gap - LANCE * 0.85, -0.2, 1.4);
        this.hover().drive(way.scale(ahead / gap), 0.9);
        if (ticks < THRUST) return;
        this.playSound(Content.MITHRIL_IMPALE.get(), 1.4F, 1);
        if (gap > LANCE + 1.3 || !this.hasLineOfSight(victim) || !this.doHurtTarget(victim)) {
            // Into the air, or into a shield.
            this.sweeps = 1 + this.random.nextInt(2);
            this.rest(REST / 2);
            return;
        }
        this.jolt();
        Vec3 at = Combat.center(victim);
        level.sendParticles(Glint.spark(Metal.MITHRIL, 1.2F), at.x, at.y, at.z, 16, 0.1, 0.1, 0.1, 0.3);
        level.sendParticles(Glint.glow(Metal.MITHRIL, 1.4F), at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.12);
        if (!victim.isAlive() || !canLift(victim)) {
            this.spring(false);
            return;
        }
        this.lift(victim);
    }

    /** Takes somebody off the ground, as far as there is room for that. */
    private void lift(LivingEntity victim) {
        this.spot = Combat.center(victim);
        this.floor = this.getY();
        this.entityData.set(PIERCED, this.spot.subtract(this.position().add(0, GRIP, 0)).toVector3f());
        this.rise = 0;
        float steepness = 0;
        search:
        for (float steep : new float[]{0.62F, 0.35F, 0.1F}) {
            for (double rise : new double[]{1.4, 0.7, 0}) {
                Vec3 up = this.hold(1, steep).add(0, this.floor + rise, 0);
                if (!this.level().noCollision(victim, victim.getBoundingBox().move(0, up.y - this.spot.y, 0)) || !this.level().noCollision(this, this.getBoundingBox().move(0, rise, 0))) continue;
                steepness = steep;
                this.rise = rise;
                break search;
            }
        }
        this.entityData.set(STEEPNESS, steepness);
        victim.stopRiding();
        if (!victim.startRiding(this, true)) {
            this.spring(false);
            return;
        }
        this.taken = 0;
        this.pulses = this.unmoved = 0;
        this.moves.nextPhase();
    }

    /** They stay where they were struck, only higher. It goes back as far as its lance is long. */
    private void carry(double share) {
        double up = ease(share);
        Vec3 hold = this.hold(up, this.entityData.get(STEEPNESS)), to = new Vec3(this.spot.x - hold.x, this.floor + this.rise * up, this.spot.z - hold.z);
        Vec3 way = to.subtract(this.position());
        this.hover().drive(way.length() > 0.8 ? way.normalize().scale(0.8) : way, 1);
        this.face(hold);
    }

    private void face(Vec3 way) {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
    }

    /** Every one of them does more than the one before. */
    private void pulse(ServerLevel level, LivingEntity victim) {
        this.playSound(Content.MITHRIL_PULSE.get(), 1 + this.pulses * 0.06F, Math.min(0.9F + this.pulses * 0.08F, 1.8F));
        this.jolt();
        victim.invulnerableTime = 0;
        boolean hurt = victim.hurt(this.damageSources().indirectMagic(this, this), ++this.pulses);
        Vec3 at = Combat.center(victim);
        level.sendParticles(Glint.glow(Metal.MITHRIL, 1.2F), at.x, at.y, at.z, 6 + this.pulses * 2, 0.2, 0.35, 0.2, 0.06 + this.pulses * 0.01);
        level.sendParticles(Glint.spark(Metal.MITHRIL, 1), at.x, at.y, at.z, 4 + this.pulses, 0.2, 0.3, 0.2, 0.2);
        // Those who do not mind at all are not worth the trouble.
        this.unmoved = hurt ? 0 : this.unmoved + 1;
        if (this.unmoved >= 3) this.spring(true);
    }

    /** Lets go of whoever is on the lance and jumps back. */
    private void spring(boolean flash) {
        LivingEntity victim = this.victim;
        Vec3 back = victim == null ? this.getLookAngle() : victim.position().subtract(this.position());
        this.away = back.multiply(-1, 0, -1).lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : back.multiply(-1, 0, -1).normalize();
        this.moves.start(Move.IMPALE, flash ? 4 : 3);
        this.ejectPassengers();
        if (victim != null) victim.resetFallDistance();
        this.hover().drive(this.away.scale(0.72).add(0, 0.34, 0), 1);
        this.hasImpulse = true;
        if (!flash || !(this.level() instanceof ServerLevel level)) return;
        this.playSound(Content.MITHRIL_FLASH.get(), 1.5F, 1);
        Vec3 at = Combat.center(this);
        level.sendParticles(Glint.glow(0xFFFFFF, 0xFFFFFF, 1.6F), at.x, at.y, at.z, 20, 0.2, 0.4, 0.2, 0.16);
    }

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        Vec3 at = this.position().add(this.hold(1));
        move.accept(rider, at.x, at.y - rider.getBbHeight() / 2, at.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        return rider.position();
    }

    /** Whoever is on there does not steer it. */
    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** But they can hit it. */
    @Override
    public boolean canRiderInteract() {
        return true;
    }

    // What others do to it

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || amount <= 0 || this.isInvulnerableTo(source)) return super.hurt(source, amount);
        if (this.isImpaling()) {
            if (!super.hurt(source, amount)) return false;
            if (this.isAlive() && this.isImpaling() && this.taken >= ENOUGH) this.spring(true);
            return true;
        }
        if (!this.isGuarding() || !MithrilGuard.covers(source)) return super.hurt(source, amount);
        if (!MithrilGuard.isBrokenBy(source)) {
            this.parry(level, source);
            return false;
        }
        if (!super.hurt(source, amount)) return false;
        if (this.isAlive()) {
            this.guard.shatter(level);
            this.sweeps = 2;
            this.rest(20);
        }
        return true;
    }

    /** With somebody on its lance, a blow only loosens its grip. It counts in full, but its health stays as it is. */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        if (!this.isImpaling() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.actuallyHurt(source, amount);
            return;
        }
        float health = this.getHealth(), absorption = this.getAbsorptionAmount();
        super.actuallyHurt(source, amount);
        DamageContainer blow = this.damageContainers.peek();
        this.taken += blow.getNewDamage() + blow.getReduction(DamageContainer.Reduction.ABSORPTION);
        this.setHealth(health);
        this.setAbsorptionAmount(absorption);
    }

    private void parry(ServerLevel level, DamageSource source) {
        Entity direct = source.getDirectEntity();
        this.guard.beat(level, direct.getEyePosition());
        if (!(source.getEntity() instanceof LivingEntity attacker) || Combat.spares(this, attacker) || !this.canAttack(attacker)) return;
        if (this.getTarget() == null) this.setTarget(attacker);
        // This is what it has been waiting for.
        if (direct != attacker || !this.isReady() && !this.moves.is(Move.EN_GARDE) || this.distanceTo(attacker) > LUNGE) return;
        this.victim = attacker;
        this.moves.start(Move.IMPALE);
    }

    @Override
    public ProjectileDeflection deflection(Projectile shot) {
        ProjectileDeflection parried = this.guard.deflect(shot);
        return parried == null ? super.deflection(shot) : parried;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.dead) this.ejectPassengers();
    }

    // Its owner

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.isVehicle() && !this.isImpaling()) this.ejectPassengers();
        Player owner = Bond.owner(this);
        if (owner == null) return;
        boolean ails = owner.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL);
        // Nobody knows when the next one comes, but it does not take that long if they need it.
        if (ails && this.gift > 80) this.gift = 20 + this.random.nextInt(60);
        if (--this.gift > 0 || !this.moves.idle() || !owner.isAlive() || owner.isSpectator() || this.distanceToSqr(owner) > 16 * 16 || !this.hasLineOfSight(owner)) return;
        this.gift = 160 + this.random.nextInt(440);
        this.setActiveRod(this.random.nextInt(4), this.random.nextBoolean() ? 1 : -1);
        this.moves.start(Move.BESTOW);
    }

    private void bestow(ServerLevel level, int ticks) {
        Player owner = Bond.owner(this);
        if (owner == null || ticks >= FLICK_END) {
            this.moves.end();
            return;
        }
        if (this.getTarget() == null) this.watch(owner);
        if (ticks != FLICK) return;
        this.playSound(Content.MITHRIL_FLICK.get(), 1, 0.95F + this.random.nextFloat() * 0.1F);
        level.addFreshEntity(new Afterimage(this, owner, this.tip()));
    }

    /** The tip of the rod from which it flicks a spark. */
    public Vec3 tip() {
        Vec3 ahead = Vec3.directionFromRotation(0, this.getYHeadRot()), right = new Vec3(-ahead.z, 0, ahead.x);
        return this.position().add(right.scale(this.activeSide() * 0.6)).add(ahead.scale(0.35)).add(0, 2, 0);
    }

    // How it looks from outside

    /** Clients would see it a few blocks behind where it is, and the one on its lance next to that. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, this.moves.is(Move.SWEEP) || this.moves.is(Move.IMPALE) ? 1 : steps);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isAlive()) this.guard.tick();
    }

    @Override
    protected void show() {
        if (!this.moves.is(Move.SWEEP) || this.moves.phase() != 1) return;
        Vec3 back = new Vec3(this.xo, this.yo, this.zo).subtract(this.position());
        for (int i = 0; i < 4; i++) {
            Vec3 at = back.scale(this.random.nextDouble());
            this.level().addParticle(i == 0 ? Glint.flame(Metal.MITHRIL, 0.8F) : Glint.glow(Metal.MITHRIL, 0.6F), this.getRandomX(0.6) + at.x, this.getRandomY() + at.y, this.getRandomZ(0.6) + at.z, 0, 0.01, 0);
        }
    }

    @Override
    protected float spinSpeed() {
        return this.moves.is(Move.EN_GARDE) ? 0.35F : 1;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.moves.is(Move.IMPALE) ? super.getBoundingBoxForCulling().inflate(3) : super.getBoundingBoxForCulling().inflate(0.6);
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

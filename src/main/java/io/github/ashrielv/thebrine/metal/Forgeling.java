package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * A cube with an eye that an invar blaze has made in its own fire. It rolls after its maker, floats on whatever is molten, and shoots thin jets of
 * fire that send it flying backwards. Without its maker there is no fire in it, only a grudge.
 */
public class Forgeling extends PathfinderMob implements Enemy {
    public enum State {
        /** In the cage of rods it was made in. */
        NEWBORN,
        /** On its own. */
        ROLLING,
        /** In a circle around its maker. */
        ORBIT,
        /** On its way into something molten. */
        SUMMONED,
        /** There, while it gets its bars. */
        FLOATING,
        SINKING,
        /** Its maker is gone. */
        BEREFT;

        /** Whether it is held by something else than the ground. */
        boolean isHeld() {
            return this == NEWBORN || this == ORBIT;
        }
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MAKER = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEAT = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.INT);
    /** Which way its eye looks, or nothing if it does not look at anybody. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.VECTOR3);
    /** How far its last shot got, and how many there have been. Clients get to know them in this order. */
    private static final EntityDataAccessor<Float> FAR = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SHOTS = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.INT);
    /** Whom it circles, which does not have to be its maker. */
    private static final EntityDataAccessor<Integer> LIFTER = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.INT);
    /** How many bars hang around it, or minus that if they are falling. */
    private static final EntityDataAccessor<Integer> BARS = SynchedEntityData.defineId(Forgeling.class, EntityDataSerializers.INT);

    /** Ticks until it has cooled, and its health before and after that. */
    public static final int COOLING = 60 * 20;
    static final int SOFT = 6, HARD = 12;
    /** How large it is, and how far it gets with a quarter turn. */
    public static final float SIZE = 0.5F;
    /** Ticks it needs to take aim, and for how long its fire can be seen. */
    public static final int AIMED = 16, BLAST = 7;
    static final double RANGE = 9;
    private static final float DAMAGE = 2, RAM = 3;
    private static final int RELOAD = 46;
    private static final double GRAVITY = 0.06, PACE = 0.26;
    private static final double NEAR = 3.5, FAR_OFF = 7, STRAY = 3.2, LOST = 22;
    /** Ticks until one that has nobody left falls apart. */
    private static final int GRIEF = 30 * 20;

    @Nullable
    private UUID maker;
    @Nullable
    private LivingEntity murderer;
    private int slot, stage, aimTicks, reload = 30, missing, grief, wander;
    @Nullable
    private BlockPos spot;
    /** Where it rolls if there is no path. */
    @Nullable
    private Vec3 straight;
    private double pace = 1;
    private boolean charging;
    // Clients: how it is turned, how fast it tumbles, and when things happened.
    private final Quaternionf turn = new Quaternionf(), turnO = new Quaternionf();
    private final Vector3f tumble = new Vector3f();
    /** How far it has rolled since the last clink, and when that was. */
    private float rolled;
    private int clinked;
    private float air = 1, airO = 1;
    private int seenShots = -1, blast = 100, bars, barsSince;

    public Forgeling(EntityType<? extends Forgeling> type, Level level) {
        super(type, level);
        this.moveControl = new RollControl(this);
        this.setPathfindingMalus(BlockPathTypes.LAVA, 0);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0);
        this.xpReward = 0;
    }

    Forgeling(InvarBlaze maker, Vec3 at) {
        this(Content.FORGELING.get(), maker.level());
        this.maker = maker.getUUID();
        this.entityData.set(MAKER, maker.getId());
        this.entityData.set(HEAT, COOLING);
        this.moveTo(at.x, at.y, at.z, maker.getYRot(), 0);
        this.share(maker);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, SOFT).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 24).add(ForgeMod.STEP_HEIGHT_ADDITION.get(), 0.4);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return SIZE / 2;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(STATE, (byte) 0);
        this.entityData.define(MAKER, -1);
        this.entityData.define(HEAT, 0);
        this.entityData.define(AIM, new Vector3f());
        this.entityData.define(FAR, 0F);
        this.entityData.define(SHOTS, 0);
        this.entityData.define(LIFTER, -1);
        this.entityData.define(BARS, 0);
    }

    // What it is

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.entityData.set(LIFTER, -1);
        this.stage = 0;
        this.straight = null;
        this.getNavigation().stop();
        this.lookAway();
    }

    /** The one that made it. */
    @Nullable
    public InvarBlaze maker() {
        Entity entity = this.level() instanceof ServerLevel level ? this.maker == null ? null : level.getEntity(this.maker) : this.level().getEntity(this.entityData.get(MAKER));
        return entity instanceof InvarBlaze blaze ? blaze : null;
    }

    /** From 1 when it is new to 0 when it has cooled. */
    public float heat() {
        return this.entityData.get(HEAT) / (float) COOLING;
    }

    /** It belongs to whomever its maker belongs to. */
    private void share(InvarBlaze maker) {
        Bond bond = Bond.of(maker);
        if (bond == null) Content.BOND.remove(this);
        else if (!bond.equals(Bond.of(this))) Content.BOND.set(this, bond);
        if (this.entityData.get(MAKER) != maker.getId()) this.entityData.set(MAKER, maker.getId());
    }

    // What its maker tells it

    /** Lets it out of the cage. */
    void release() {
        if (this.state() != State.NEWBORN) return;
        this.setState(State.ROLLING);
        double around = this.random.nextDouble() * Mth.TWO_PI;
        this.setDeltaMovement(Math.cos(around) * 0.16, 0.2, Math.sin(around) * 0.16);
    }

    /** Lifts it up. */
    <T extends Mob & Lifter> void orbit(T lifter, int slot) {
        this.slot = slot;
        this.setState(State.ORBIT);
        this.entityData.set(LIFTER, lifter.getId());
        this.reload = 16 + slot * 20;
    }

    /** Which of them it is, for the one that it circles. Clients only need it to be different for each of them. */
    int slot() {
        return this.level().isClientSide ? Math.floorMod(this.getId(), InvarBlaze.CIRCLE) : this.slot;
    }

    /** The one that it circles, or null if it is on its own. */
    @Nullable
    public Mob lifter() {
        return this.state() == State.ORBIT && this.level().getEntity(this.entityData.get(LIFTER)) instanceof Mob mob && mob instanceof Lifter && mob.isAlive() ? mob : null;
    }

    void letGo() {
        if (this.state() == State.ORBIT) this.setState(State.ROLLING);
    }

    /** Sends it into the pool there. */
    void summon(BlockPos spot) {
        this.spot = spot;
        this.setState(State.SUMMONED);
    }

    void sink() {
        this.setState(State.SINKING);
    }

    /** One bar more hangs around it. */
    void addBar() {
        this.entityData.set(BARS, Math.max(0, this.entityData.get(BARS)) + 1);
    }

    /** What it was meant to become it will never be. */
    void dropBars(@Nullable LivingEntity culprit) {
        int bars = this.entityData.get(BARS);
        if (bars > 0) {
            this.entityData.set(BARS, -bars);
            this.playSound(Content.INVAR_DROP.get(), 1, 1);
        }
        this.spot = null;
        this.reload = 10;
        if (this.state() == State.BEREFT) return;
        this.setState(State.ROLLING);
        if (culprit != null && !this.isFriend(culprit)) this.setTarget(culprit);
    }

    /** Its maker is dead, and this one did it if anybody did. */
    void bereave(@Nullable LivingEntity murderer) {
        if (this.state() == State.BEREFT) return;
        this.dropBars(null);
        this.murderer = murderer == null || this.isFriend(murderer) ? null : murderer;
        this.setState(State.BEREFT);
        this.setTarget(this.murderer);
        this.playSound(Content.INVAR_BEREFT.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
    }

    // What it does

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) this.level();
        this.stage++;
        this.cool();
        State state = this.state();
        if (state == State.BEREFT) {
            this.avenge(level);
            return;
        }
        InvarBlaze maker = this.maker();
        if (maker == null || !maker.isAlive()) {
            // It may only not have been loaded yet.
            if (++this.missing > 100 || maker != null) this.bereave(maker == null ? null : maker.getLastHurtByMob());
            return;
        }
        this.missing = 0;
        if (this.tickCount % 20 == 1) {
            this.share(maker);
            maker.adopt(this);
        }
        switch (state) {
            case NEWBORN -> {
                this.drift(maker.cage(), 0.6);
                if (this.stage > InvarBlaze.OPEN) this.release();
            }
            case ORBIT -> {
                Mob lifter = this.lifter();
                if (lifter == null) this.letGo();
                else {
                    this.drift(((Lifter) lifter).orbit(this.slot), 0.32);
                    this.shoot(level, lifter, lifter.getTarget());
                }
            }
            case SUMMONED -> this.goSwimming();
            case ROLLING -> this.roll(level, maker);
            default -> {
            }
        }
    }

    private void cool() {
        int heat = this.entityData.get(HEAT);
        if (heat <= 0) return;
        this.entityData.set(HEAT, heat - 1);
        if (heat > 1) return;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HARD);
        this.heal(HARD - SOFT);
        this.playSound(Content.INVAR_COOLED.get(), 0.6F, 1.2F);
    }

    /** Is carried there. */
    private void drift(Vec3 to, double pull) {
        Vec3 way = to.subtract(this.position());
        double distance = way.length();
        // It is stuck somewhere.
        if (distance > 18 || distance > 5 && this.stage > 60) {
            this.moveTo(to);
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(Math.min(pull, 0.65 / Math.max(distance, 0.01))), 0.45));
    }

    /** With nobody of its own to fight it goes for whoever its maker fights, or the one that has lifted it. */
    @Nullable
    @Override
    public LivingEntity getTarget() {
        LivingEntity own = super.getTarget();
        if (own != null || this.level().isClientSide || this.state() == State.BEREFT) return own;
        if ((Object) this.lifter() instanceof Mob lifter) return lifter.getTarget();
        InvarBlaze maker = this.maker();
        return maker == null ? null : maker.getTarget();
    }

    /** Whether this is on its side, whatever that one does. */
    private boolean isFriend(LivingEntity other) {
        return other == this || other instanceof Forgeling one && one.maker != null && one.maker.equals(this.maker) || other.getUUID().equals(this.maker) || Bond.of(this) != null && Bond.protects(this, other);
    }

    @Nullable
    private LivingEntity enemy(InvarBlaze maker) {
        LivingEntity own = super.getTarget();
        if (own != null && (!own.isAlive() || this.distanceTo(own) > 20 || !maker.canAttack(own))) this.setTarget(own = null);
        LivingEntity theirs = own != null ? own : maker.getTarget();
        return theirs != null && theirs.isAlive() && this.distanceTo(theirs) < 20 ? theirs : null;
    }

    private void roll(ServerLevel level, InvarBlaze maker) {
        LivingEntity enemy = this.enemy(maker);
        double away = this.distanceTo(maker);
        if (away > LOST) {
            // There is no way for it to get there.
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            this.moveTo(maker.position().add(0, 0.2, 0));
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        this.pace = enemy != null || away > 8 ? 1.15 : 0.75;
        if (enemy == null) {
            this.lookAway();
            if (away > STRAY + 1) {
                if (this.getNavigation().isDone() || this.tickCount % 10 == 0) this.go(level, maker.position());
            } else if (--this.wander <= 0) {
                this.wander = 50 + this.random.nextInt(120);
                double around = this.random.nextDouble() * Mth.TWO_PI, far = 1 + this.random.nextDouble() * (STRAY - 1);
                this.go(level, maker.position().add(Math.cos(around) * far, 0, Math.sin(around) * far));
            }
            return;
        }
        double distance = this.distanceTo(enemy);
        boolean sees = this.getSensing().hasLineOfSight(enemy);
        if (this.shoot(level, maker, enemy)) {
            this.getNavigation().stop();
            this.straight = null;
        } else if (!sees || distance > FAR_OFF) {
            if (this.getNavigation().isDone() || this.tickCount % 10 == 0) this.go(level, enemy.position());
        } else {
            this.getNavigation().stop();
            Vec3 back = this.position().subtract(enemy.position()).multiply(1, 0, 1).normalize();
            if (distance < NEAR) this.straight = this.position().add(back.scale(2));
            // Never where the others are.
            else if (this.straight == null && this.random.nextInt(20) == 0) this.straight = this.position().add(back.yRot((this.random.nextBoolean() ? 1 : -1) * 1.4F).scale(1.6));
            else if (this.straight != null && this.straight.subtract(this.position()).horizontalDistance() < 0.3) this.straight = null;
        }
    }

    /** Along a path if there is one, and otherwise straight on. */
    private void go(ServerLevel level, Vec3 to) {
        BlockPos ground = BlockPos.containing(to);
        for (int i = 0; i < 5 && level.getBlockState(ground.below()).getCollisionShape(level, ground.below()).isEmpty() && level.getFluidState(ground).isEmpty(); i++) ground = ground.below();
        this.straight = null;
        if (!this.getNavigation().moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 1)) this.straight = to;
    }

    private void goSwimming() {
        if (this.spot == null) {
            this.setState(State.ROLLING);
            return;
        }
        this.pace = 1;
        Vec3 way = this.spot.getCenter().subtract(this.position());
        if (way.horizontalDistance() < 0.5 && this.surface() != null) {
            this.setState(State.FLOATING);
            this.setYRot(facing(this.spot));
            return;
        }
        if (way.horizontalDistance() < 2.2) {
            this.getNavigation().stop();
            this.straight = this.spot.getCenter();
        } else if (this.getNavigation().isDone() || this.stage % 10 == 0) this.go((ServerLevel) this.level(), Vec3.atBottomCenterOf(this.spot));
    }

    /** Whether it is where it was sent. */
    boolean isThere() {
        return this.state() == State.FLOATING && this.stage > 12;
    }

    // Its fire

    private void lookAway() {
        this.aimTicks = 0;
        if (this.isAiming()) this.entityData.set(AIM, new Vector3f());
    }

    public boolean isAiming() {
        return this.entityData.get(AIM).lengthSquared() > 0.01F;
    }

    /** Takes aim and shoots, as soon as it can. Returns whether it is busy with that. */
    private boolean shoot(ServerLevel level, Mob leader, @Nullable LivingEntity enemy) {
        this.reload--;
        if (enemy == null || !enemy.isAlive() || this.distanceTo(enemy) > RANGE - 0.5 || !this.getSensing().hasLineOfSight(enemy)) {
            this.lookAway();
            return false;
        }
        Vec3 from = Combat.center(this), way = Combat.center(enemy).subtract(from).normalize();
        // It cannot take its eye off them, but it has to come to rest first.
        if (this.reload > 0) {
            if (this.reload < 24) this.entityData.set(AIM, way.toVector3f());
            return this.reload < 12;
        }
        this.aimTicks++;
        if (this.aimTicks == 2) this.playSound(Content.INVAR_AIM.get(), 0.5F, 1.4F + this.random.nextFloat() * 0.2F);
        // Whoever keeps moving gets out of its way.
        if (this.aimTicks <= AIMED - 4) this.entityData.set(AIM, way.toVector3f());
        if (this.aimTicks < AIMED) return true;
        Vec3 aim = new Vec3(this.entityData.get(AIM));
        HitResult hit = Combat.ray(this, from, aim, RANGE);
        this.entityData.set(FAR, (float) hit.getLocation().distanceTo(from));
        this.entityData.set(SHOTS, this.entityData.get(SHOTS) + 1);
        if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity victim) Combat.scorch(victim, this, leader.getTarget() == victim ? leader : this, DAMAGE, 3);
        this.playSound(Content.INVAR_BLAST.get(), 0.9F, 1 + this.random.nextFloat() * 0.1F);
        this.setDeltaMovement(this.getDeltaMovement().add(aim.x * -0.55, Math.max(-aim.y * 0.4, 0) + 0.2, aim.z * -0.55));
        this.aimTicks = 0;
        this.reload = RELOAD + this.random.nextInt(24);
        return true;
    }

    // Without its maker

    private void avenge(ServerLevel level) {
        LivingEntity murderer = this.murderer;
        if (murderer == null || !murderer.isAlive() || murderer.level() != level || murderer.isSpectator() || murderer.isInvulnerable() || !murderer.canBeSeenAsEnemy()) {
            this.charging = false;
            if (this.straight == null && this.random.nextInt(60) == 0) this.straight = this.position().add(this.random.nextGaussian() * 2, 0, this.random.nextGaussian() * 2);
            else if (this.stage % 50 == 0) this.straight = null;
            this.pace = 0.6;
            if (++this.grief > GRIEF) this.crumble(level);
            return;
        }
        this.grief = 0;
        this.reload--;
        Vec3 way = murderer.position().subtract(this.position());
        if (this.charging) {
            this.aimTicks++;
            if (this.getBoundingBox().inflate(0.18).intersects(murderer.getBoundingBox())) {
                boolean hurt = murderer.hurt(this.damageSources().mobAttack(this), RAM);
                if (hurt) murderer.knockback(0.45, -way.x, -way.z);
                this.playSound(Content.INVAR_RAM.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
                Vec3 back = way.multiply(1, 0, 1).normalize().scale(-0.4);
                this.setDeltaMovement(back.x, 0.26, back.z);
                this.charging = false;
                this.reload = 24;
            } else if (this.aimTicks > 16) {
                this.charging = false;
                this.reload = 10;
            }
            return;
        }
        this.pace = 1.35;
        double distance = way.horizontalDistance();
        if (distance < 3.6 && Math.abs(way.y) < 2 && this.reload <= 0 && this.onGround() && this.getSensing().hasLineOfSight(murderer)) {
            this.charging = true;
            this.aimTicks = 0;
            this.getNavigation().stop();
            this.straight = null;
            Vec3 leap = way.multiply(1, 0, 1).normalize().scale(0.62);
            this.setDeltaMovement(leap.x, 0.2 + Mth.clamp(way.y * 0.12, 0, 0.25), leap.z);
        } else if (this.reload <= 0 && (this.getNavigation().isDone() && this.straight == null || this.tickCount % 8 == 0)) this.go(level, murderer.position());
        else if (this.straight != null) this.straight = murderer.position();
    }

    private void crumble(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 7, 0.12, 0.12, 0.12, 0.02);
        this.playSound(Content.INVAR_BREAK.get(), 0.7F, 1.1F);
        this.discard();
    }

    // Getting struck

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Those who belong together do not hit it by accident.
        if (source.getEntity() != null && (Bond.befriends(this, source.getEntity()) || source.getEntity() instanceof Forgeling other && other.maker != null && other.maker.equals(this.maker) || source.getEntity().getUUID().equals(this.maker))) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.level() instanceof ServerLevel && source.getEntity() instanceof LivingEntity attacker && (Object) this.maker() instanceof InvarBlaze maker && maker.isAlive()) {
            if (this.state() == State.SUMMONED || this.state() == State.FLOATING || this.state() == State.SINKING) maker.interrupt(attacker);
            if (maker.getTarget() == null && maker.canAttack(attacker) && !this.isFriend(attacker)) maker.setTarget(attacker);
        }
        return hurt;
    }

    @Override
    protected void tickDeath() {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        BlockState shards = net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState();
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, shards), this.getX(), this.getY(0.5), this.getZ(), 12, 0.14, 0.14, 0.14, 0.08);
        level.sendParticles(Glint.spark(Metal.INVAR, 1), this.getX(), this.getY(0.5), this.getZ(), 16, 0.12, 0.12, 0.12, 0.2);
        level.sendParticles(Glint.flame(Metal.INVAR, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 6, 0.12, 0.12, 0.12, 0.05);
        this.remove(RemovalReason.KILLED);
    }

    // Moving

    /** The height of the molten stuff it is in, or null if there is none. */
    @Nullable
    private Double surface() {
        BlockPos pos = BlockPos.containing(this.getX(), this.getY() + 0.1, this.getZ());
        FluidState here = this.level().getFluidState(pos);
        if (!here.is(Metal.MOLTEN)) return null;
        while (this.level().getFluidState(pos.above()).is(Metal.MOLTEN)) pos = pos.above();
        return pos.getY() + (double) this.level().getFluidState(pos).getHeight(this.level(), pos);
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isControlledByLocalInstance()) return;
        Vec3 movement = this.getDeltaMovement();
        this.move(MoverType.SELF, movement);
        State state = this.state();
        if (state.isHeld()) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.92));
            return;
        }
        Vec3 now = this.getDeltaMovement();
        if ((Object) this.surface() instanceof Double surface) {
            // Half of it looks out, until it has to go down.
            double depth = state == State.SINKING ? Math.min(this.stage * 0.045, 1.3) : 0;
            double lift = Mth.clamp((surface - SIZE * 0.55 - depth - this.getY()) * 0.14, -0.07, 0.07);
            now = new Vec3(now.x * 0.8, now.y * 0.72 + lift, now.z * 0.8);
            if (this.spot != null && (state == State.FLOATING || state == State.SINKING)) now = new Vec3((this.spot.getX() + 0.5 - this.getX()) * 0.15, now.y, (this.spot.getZ() + 0.5 - this.getZ()) * 0.15);
            // Over the edge of the pool.
            if (this.horizontalCollision && (this.straight != null || !this.getNavigation().isDone())) now = new Vec3(now.x, 0.3, now.z);
            this.setDeltaMovement(now);
            return;
        }
        boolean wet = this.isInWater();
        if (this.verticalCollisionBelow && movement.y < -0.24) {
            // It is heavy, and does not bounce more than once.
            this.playSound(Content.INVAR_LAND.get(), 0.5F, 1 + this.random.nextFloat() * 0.3F);
            now = new Vec3(now.x * 0.8, movement.y * -0.32, now.z * 0.8);
        } else if (this.horizontalCollision && !this.onGround()) now = new Vec3(now.x == 0 ? movement.x * -0.35 : now.x, now.y, now.z == 0 ? movement.z * -0.35 : now.z);
        double grip = this.onGround() ? 0.86 : 0.98;
        this.setDeltaMovement(now.x * grip, (now.y - (wet ? 0.02 : GRAVITY)) * (wet ? 0.8 : 1), now.z * grip);
    }

    /** Along the path or straight on, but only while it touches something. The turns are only for show. */
    private static final class RollControl extends MoveControl {
        private final Forgeling forgeling;

        RollControl(Forgeling forgeling) {
            super(forgeling);
            this.forgeling = forgeling;
        }

        @Override
        public void tick() {
            boolean led = this.operation == Operation.MOVE_TO;
            this.operation = Operation.WAIT;
            Forgeling me = this.forgeling;
            State state = me.state();
            if (state != State.ROLLING && state != State.SUMMONED && state != State.BEREFT || me.charging) return;
            Vec3 to = led ? new Vec3(this.wantedX, this.wantedY, this.wantedZ) : me.straight;
            boolean swims = me.surface() != null;
            if (to == null || !me.onGround() && !swims && !me.horizontalCollision) return;
            Vec3 way = to.subtract(me.position()).multiply(1, 0, 1), movement = me.getDeltaMovement();
            double distance = way.length(), pace = PACE * me.pace * (swims ? 0.6 : 1);
            // The game looks at this to see whether it is stuck.
            me.setSpeed((float) pace);
            Vec3 wish = distance < 0.02 ? Vec3.ZERO : way.scale(Math.min(pace, distance) / distance);
            boolean climbs = !swims && me.horizontalCollision && distance > 0.1;
            me.setDeltaMovement(Mth.lerp(0.28, movement.x, wish.x), climbs ? Math.max(movement.y, 0.2) : movement.y, Mth.lerp(0.28, movement.z, wish.z));
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LavaNavigation(this, level);
    }

    @Override
    public int getMaxFallDistance() {
        return 12;
    }

    @Override
    public boolean isPushable() {
        return !this.state().isHeld() && this.state() != State.FLOATING && this.state() != State.SINKING && super.isPushable();
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    // Tumbling, on clients

    private static Quaternionf looking(Vec3 way) {
        return new Quaternionf().rotationYXZ((float) Mth.atan2(way.x, way.z), (float) -Math.asin(Mth.clamp(way.y, -1, 1)), 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide || !this.isAlive()) return;
        this.turnO.set(this.turn);
        this.airO = this.air;
        State state = this.state();
        Vec3 step = this.position().subtract(this.xo, this.yo, this.zo);
        double flat = step.horizontalDistance();
        if (this.seenShots < 0) {
            this.seenShots = this.entityData.get(SHOTS);
            this.turn.set(looking(Vec3.directionFromRotation(0, this.getYRot())));
            this.turnO.set(this.turn);
        }
        this.blast++;
        if (this.entityData.get(SHOTS) != this.seenShots) {
            this.seenShots = this.entityData.get(SHOTS);
            this.blast = 0;
            this.shine();
        }
        if (this.entityData.get(BARS) != this.bars) {
            this.bars = this.entityData.get(BARS);
            this.barsSince = this.tickCount;
        }
        boolean floats = state == State.FLOATING || state == State.SINKING, held = state.isHeld() || floats;
        this.air = Mth.clamp(this.air + (held || !this.onGround() ? 0.25F : -0.25F), 0, 1);
        float fast = this.tumble.length();
        if (fast > 0.03F) {
            this.turn.premul(new Quaternionf().rotationAxis(fast, new Vector3f(this.tumble).normalize()));
            this.tumble.mul(this.onGround() && this.blast > 5 ? 0.72F : 0.93F);
        }
        Vector3f aim = this.entityData.get(AIM);
        if (aim.lengthSquared() > 0.01F && fast < 0.35F) {
            this.tumble.mul(0.6F);
            this.turn.slerp(looking(new Vec3(aim)), 0.34F);
        } else if (floats) this.turn.slerp(looking(Vec3.directionFromRotation(0, facing(this.blockPosition()))), 0.12F);
        else if (state == State.NEWBORN) this.turn.slerp(looking(Vec3.directionFromRotation(0, (Object) this.maker() instanceof InvarBlaze maker ? maker.yBodyRot : 0)), 0.2F);
        else if (state == State.ORBIT) {
            Mob lifter = this.lifter();
            if (fast < 0.35F && lifter != null) this.turn.slerp(looking(lifter.getViewVector(1)), 0.16F);
            if (lifter instanceof NickelBlaze nickel && nickel.distanceToSqr(this) > 3.6 * 3.6) {
                nickel.reachFor(this);
                this.level().addParticle(Glint.glow(Arms.PULL, 0xFFD0C0, 0.7F), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0, 0);
            }
        } else if (flat > 0.03) {
            float share = (float) (flat / SIZE) * Mth.HALF_PI;
            this.turn.premul(new Quaternionf().rotationAxis(share, (float) (step.z / flat), 0, (float) (-step.x / flat)));
            this.rolled += share;
            // Not with every side that comes down, or it rattles.
            if (this.onGround() && this.rolled > Mth.HALF_PI && this.tickCount - this.clinked > 3 && !this.isSilent()) {
                this.rolled = 0;
                this.clinked = this.tickCount;
                this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), Content.INVAR_ROLL.get(), this.getSoundSource(), 0.35F, 0.96F + this.random.nextFloat() * 0.08F, false);
            }
        } else if (this.onGround() && fast < 0.1F) this.settle();
        this.turn.normalize();
        float heat = this.heat();
        if (this.random.nextFloat() < 0.1F + heat * 0.35F) this.level().addParticle(Glint.flame(Metal.INVAR, 0.4F + heat * 0.3F), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0.02, 0);
        if (heat > 0.1F && this.random.nextInt(8) == 0) this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + SIZE, this.getZ(), 0, 0.02, 0);
    }

    /** Comes to rest on one of its sides, whichever is closest, but in the end its eye should not look at the ground. */
    private void settle() {
        Vector3f eye = this.turn.transform(new Vector3f(0, 0, 1));
        if (Math.abs(eye.y) > 0.8F) {
            // It rocks itself over the edge.
            Vector3f over = this.turn.transform(new Vector3f(1, 0, 0));
            this.turn.premul(new Quaternionf().rotationAxis(0.13F, over.x, over.y, over.z));
            return;
        }
        this.turn.slerp(looking(new Vec3(eye.x, 0, eye.z).normalize()), 0.25F);
    }

    /** It has just shot. */
    private void shine() {
        Vec3 aim = new Vec3(this.entityData.get(AIM));
        if (aim.lengthSqr() < 0.01) aim = this.eye(1);
        Vec3 from = this.position().add(0, SIZE / 2, 0).add(aim.scale(0.3));
        float far = this.entityData.get(FAR);
        for (int i = 0; i < 22; i++) {
            double along = this.random.nextDouble(), speed = far / 9 * (0.55 + this.random.nextDouble() * 0.5);
            Vec3 at = from.add(aim.scale(along * far * 0.3));
            this.level().addParticle(new Glint(Content.FIRE_BREATH.get(), Metal.INVAR.flame, Metal.INVAR.core, 0.34F), at.x, at.y, at.z,
                    aim.x * speed + this.random.nextGaussian() * 0.012, aim.y * speed + this.random.nextGaussian() * 0.012, aim.z * speed + this.random.nextGaussian() * 0.012);
        }
        // Head over heels, away from where it shot.
        Vector3f over = new Vector3f((float) -aim.z, 0, (float) aim.x);
        if (over.lengthSquared() > 0.01F) this.tumble.set(over.normalize().mul(1.15F)).add((float) this.random.nextGaussian() * 0.25F, (float) this.random.nextGaussian() * 0.35F, (float) this.random.nextGaussian() * 0.25F);
    }

    /** How it is turned: its eye looks along the z axis of this. */
    public Quaternionf turn(float partialTick) {
        return new Quaternionf(this.turnO).slerp(this.turn, partialTick);
    }

    private Vec3 eye(float partialTick) {
        return new Vec3(this.turn(partialTick).transform(new Vector3f(0, 0, 1)));
    }

    /** How much it is in the air instead of on the ground. */
    public float air(float partialTick) {
        return Mth.lerp(partialTick, this.airO, this.air);
    }

    /** Which way its last shot went, and how far. */
    public Vec3 shot() {
        return new Vec3(this.entityData.get(AIM)).scale(this.entityData.get(FAR));
    }

    /** Which way the Flicker looks that is made at this place, in degrees. Everybody has to agree about that. */
    public static float facing(BlockPos spot) {
        return (spot.getX() * 31 + spot.getZ() & 3) * 90;
    }

    /** Ticks since its last shot. */
    public float blast(float partialTick) {
        return this.blast + partialTick;
    }

    /** The bars around it, or minus that if they are falling. */
    public int bars() {
        return this.entityData.get(BARS);
    }

    /** Ticks since there was one more or less. */
    public float barsSince(float partialTick) {
        return this.tickCount - this.barsSince + partialTick;
    }

    /** Where the feet of the Flicker are going to be that it becomes. */
    public double base() {
        return (Object) this.surface() instanceof Double surface ? surface + InvarBlaze.ABOVE : this.getY() + SIZE * 0.55 + InvarBlaze.ABOVE;
    }

    // What it is not

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    @Nullable
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.INVAR_LAND.get();
    }

    @Override
    @Nullable
    protected SoundEvent getDeathSound() {
        return Content.INVAR_BREAK.get();
    }

    // Saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.maker != null) tag.putUUID("Maker", this.maker);
        if (this.murderer != null) tag.putUUID("Murderer", this.murderer.getUUID());
        tag.putInt("Heat", this.entityData.get(HEAT));
        tag.putBoolean("Bereft", this.state() == State.BEREFT);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Maker")) this.maker = tag.getUUID("Maker");
        this.entityData.set(HEAT, tag.getInt("Heat"));
        this.entityData.set(STATE, (byte) (tag.getBoolean("Bereft") ? State.BEREFT : State.ROLLING).ordinal());
        if (this.level() instanceof ServerLevel level && tag.hasUUID("Murderer") && level.getEntity(tag.getUUID("Murderer")) instanceof LivingEntity living) this.murderer = living;
    }
}

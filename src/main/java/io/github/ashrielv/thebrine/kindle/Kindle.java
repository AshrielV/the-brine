package io.github.ashrielv.thebrine.kindle;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fluids.FluidType;
import org.joml.Quaternionf;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.DefendOwnerGoal;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.StayGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * The head of a Flicker that has no rods yet. It butts whoever it does not like and sets them alight, but a wild one runs from the first blow it gets,
 * and any blow sends it flying. As soon as it sees lava or molten metal it dives in, and comes out as a Flicker.
 */
public class Kindle extends Monster {
    private static final byte BUTT_EVENT = 4, POP_EVENT = 70, LEAP_EVENT = 71;
    private static final EntityDataAccessor<Boolean> TUMBLING = SynchedEntityData.defineId(Kindle.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AFRAID = SynchedEntityData.defineId(Kindle.class, EntityDataSerializers.BOOLEAN);
    /** How far it has got on its way to a Flicker, in ticks, and what it will be: the number of a metal, or -1. */
    private static final EntityDataAccessor<Integer> SOAKED = SynchedEntityData.defineId(Kindle.class, EntityDataSerializers.INT), INTO = SynchedEntityData.defineId(Kindle.class, EntityDataSerializers.INT);
    /** Ticks in there until it is a Flicker. */
    public static final int RIPE = 1200;
    /** Ticks until it darts forward, and until it has caught itself again. */
    public static final int BUTT = 7, BUTT_END = 18;
    /** How long it takes to come into being. */
    public static final int POP = 22;
    private static final int REST = 16, FRIGHT = 120;
    private static final double REACH = 0.4;
    /** How fast a blow sends it off, which is how fast the head of a tin Flicker goes. */
    private static final double FLING = 0.85, LIFT = 0.42;
    /** How high it is in the lava. */
    private static final double DEEP = 0.38;
    /** The size of its head, in blocks from the middle. */
    public static final float RADIUS = 0.22F;

    private int butt, leap, rest, tumble, afraid, popped = -1;
    /** Where the last blow came from. */
    @Nullable
    private Vec3 danger;
    /** How fast it was before it hit the ground. */
    private double fall;
    /** Clients: how it has turned while it was rolling about, and how much that still counts. */
    private final Quaternionf rolled = new Quaternionf(), rolledO = new Quaternionf();
    private float loose, looseO;

    public Kindle(EntityType<? extends Kindle> type, Level level) {
        super(type, level);
        this.xpReward = 2;
        this.setPathfindingMalus(BlockPathTypes.WATER, -1);
        this.setPathfindingMalus(BlockPathTypes.LAVA, 0);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ATTACK_DAMAGE, 1.5).add(Attributes.FOLLOW_RANGE, 16).add(ForgeMod.STEP_HEIGHT_ADDITION.get(), 0.4);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return 0.42F;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TUMBLING, false);
        this.entityData.define(AFRAID, false);
        this.entityData.define(SOAKED, 0);
        this.entityData.define(INTO, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new StayGoal(this));
        this.goalSelector.addGoal(2, new Dive());
        this.goalSelector.addGoal(3, new Flee());
        this.goalSelector.addGoal(4, new Butt());
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this));
        this.goalSelector.addGoal(6, new MoveTowardsRestrictionGoal(this, 1));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1, 0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new DefendOwnerGoal(this));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Kindle.this.isWild() && super.canUse();
            }
        });
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, player -> this.isWild()));
    }

    public boolean isWild() {
        return Bond.of(this) == null;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isAfraid() && !this.isBathing() && super.canAttack(target);
    }

    // Coming into being

    void pop() {
        this.level().broadcastEntityEvent(this, POP_EVENT);
        this.popped = 0;
        this.setDeltaMovement(0, 0.3, 0);
        this.hasImpulse = true;
    }

    /** Ticks since it was lit, or -1 if that was long ago. */
    public float popping(float partialTick) {
        return this.popped < 0 ? -1 : this.popped + partialTick;
    }

    // Lava and molten metal

    public boolean isBathing() {
        return Kindling.depth(this) > 0;
    }

    /** What it wants to be in: whatever makes a Flicker of it, but nothing that only flows by. */
    private static boolean isInviting(FluidState state) {
        return state.isSource() && (state.is(FluidTags.LAVA) || Metal.of(state) != null);
    }

    /** Ticks since it leapt at its bath, or -1. */
    public float leaping(float partialTick) {
        return this.leap <= 0 ? -1 : this.leap - 1 + partialTick;
    }

    /** From 0 to 1, how close it is to being a Flicker. */
    public float ripeness(float partialTick) {
        int soaked = this.entityData.get(SOAKED);
        return Mth.clamp((soaked + (soaked > 0 && this.isBathing() ? partialTick : 0)) / RIPE, 0, 1);
    }

    /** What it is going to be, or null for an ordinary one. */
    @Nullable
    public Metal into() {
        int metal = this.entityData.get(INTO);
        return metal < 0 ? null : Metal.values()[metal];
    }

    private void soak(ServerLevel level) {
        if (!this.isBathing()) return;
        FluidState state = level.getFluidState(this.blockPosition());
        Metal metal = Metal.of(state);
        if (metal == null && !this.isInLava()) return;
        int soaked = this.entityData.get(SOAKED), into = metal == null ? -1 : metal.ordinal();
        // Another one means to begin anew.
        if (into != this.entityData.get(INTO)) {
            this.entityData.set(INTO, into);
            soaked = 0;
        }
        this.entityData.set(SOAKED, ++soaked);
        if (soaked % 6 == 0) Kindling.burst(level, this, Kindling.fire(metal), 1);
        if (soaked % 40 == 0) this.playSound(SoundEvents.LAVA_POP, 0.6F, 0.8F + this.random.nextFloat() * 0.5F + 0.6F * soaked / RIPE);
        if (soaked >= RIPE) Kindling.grow(level, this, metal);
    }

    /** Straight in, whatever else there was to do. It stays there until it is done. */
    private final class Dive extends Goal {
        private static final double LEAP = 2.6;
        @Nullable
        private BlockPos pool;
        private int nextLook, stuck, nextPath;

        private Dive() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (Kindle.this.isTumbling()) return false;
            if (Kindle.this.isBathing()) return true;
            if (--this.nextLook > 0) return false;
            this.nextLook = reducedTickDelay(10);
            this.pool = this.look();
            return this.pool != null;
        }

        /** The closest one that it can see. In a big lake it does not look at every single block. */
        @Nullable
        private BlockPos look() {
            List<BlockPos> pools = LavaPools.around((ServerLevel) Kindle.this.level(), Kindle.this.blockPosition(), Kindle::isInviting);
            for (int i = 0, step = Math.max(1, pools.size() / 16); i < pools.size(); i += i < 8 ? 1 : step) if (this.sees(pools.get(i))) return pools.get(i);
            return null;
        }

        private boolean sees(BlockPos pool) {
            Vec3 top = Vec3.atCenterOf(pool).add(0, 0.45, 0);
            BlockHitResult hit = Kindle.this.level().clip(new ClipContext(Kindle.this.getEyePosition(), top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Kindle.this));
            return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(top) < 1.7;
        }

        @Override
        public boolean canContinueToUse() {
            return !Kindle.this.isTumbling() && (Kindle.this.isBathing() || this.pool != null && this.stuck < 8 && isInviting(Kindle.this.level().getFluidState(this.pool)));
        }

        @Override
        public void start() {
            this.stuck = this.nextPath = 0;
            Kindle.this.setTarget(null);
            Kindle.this.getNavigation().stop();
        }

        @Override
        public void stop() {
            Kindle.this.getNavigation().stop();
            // There is no way in, so it forgets about it for a while.
            if (this.stuck >= 8) this.nextLook = reducedTickDelay(400);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (Kindle.this.isBathing()) {
                this.stuck = 0;
                this.rock();
                return;
            }
            if (this.pool == null) return;
            Vec3 to = Vec3.atCenterOf(this.pool), way = to.subtract(Kindle.this.position());
            Kindle.this.getLookControl().setLookAt(to.x, to.y, to.z, 40, 60);
            if (Kindle.this.onGround() && way.horizontalDistance() < LEAP && way.y < 0.8) {
                Kindle.this.getNavigation().stop();
                // The ground takes half of the first push.
                Vec3 leap = way.multiply(1, 0, 1).scale(0.21);
                Kindle.this.setDeltaMovement(leap.x, 0.42, leap.z);
                Kindle.this.hasImpulse = true;
                Kindle.this.leap = 1;
                Kindle.this.level().broadcastEntityEvent(Kindle.this, LEAP_EVENT);
                this.stuck++;
                return;
            }
            if (--this.nextPath > 0 || !Kindle.this.onGround()) return;
            this.nextPath = 12;
            if (!Kindle.this.getNavigation().moveTo(to.x, this.pool.getY(), to.z, 1.5) || Kindle.this.getNavigation().isDone()) this.stuck++;
        }

        /** Keeps to the middle of its bath and looks around. */
        private void rock() {
            Kindle.this.getNavigation().stop();
            if (Kindle.this.random.nextInt(50) == 0) {
                float around = Kindle.this.random.nextFloat() * 360;
                Vec3 to = Kindle.this.getEyePosition().add(Vec3.directionFromRotation(0, around).scale(4));
                Kindle.this.getLookControl().setLookAt(to.x, to.y, to.z, 10, 20);
            }
        }
    }

    // Fighting

    /** Ticks since it began to butt somebody, or -1. */
    public float butting(float partialTick) {
        return this.butt <= 0 ? -1 : this.butt - 1 + partialTick;
    }

    private final class Butt extends Goal {
        /** From side to side: from here it can get at somebody, and this is how far it keeps away until it is ready again. */
        private static final double NEAR = 2.6, AWAY = 2.8;
        private int nextPath;

        private Butt() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = Kindle.this.getTarget();
            return target != null && target.isAlive() && !Kindle.this.isTumbling() && Kindle.this.canAttack(target);
        }

        @Override
        public void start() {
            this.nextPath = 0;
        }

        @Override
        public void stop() {
            Kindle.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = Kindle.this.getTarget();
            if (target == null) return;
            Kindle.this.getLookControl().setLookAt(target, 40, 60);
            Vec3 way = target.position().subtract(Kindle.this.position());
            double gap = way.horizontalDistance() - (target.getBbWidth() + Kindle.this.getBbWidth()) / 2;
            int butt = Kindle.this.butt;
            if (butt > 0) {
                Kindle.this.getNavigation().stop();
                if (butt == BUTT) {
                    Vec3 dart = way.multiply(1, 0, 1).normalize().scale(Mth.clamp(0.2 + gap * 0.38, 0.35, 1));
                    Kindle.this.setDeltaMovement(dart.x, 0.2, dart.z);
                    Kindle.this.hasImpulse = true;
                }
                return;
            }
            boolean sees = Kindle.this.getSensing().hasLineOfSight(target);
            if (gap < NEAR && Math.abs(way.y) < 1.6 && sees) {
                Kindle.this.getNavigation().stop();
                if (Kindle.this.rest > 0) Kindle.this.getMoveControl().strafe(-0.8F, 0);
                else {
                    Kindle.this.butt = 1;
                    Kindle.this.level().broadcastEntityEvent(Kindle.this, BUTT_EVENT);
                }
            } else if (--this.nextPath <= 0 && (Kindle.this.rest <= 0 || gap > AWAY || !sees)) {
                this.nextPath = 8;
                Kindle.this.getNavigation().moveTo(target, 1.25);
            }
        }
    }

    /** This cannot wait for its next turn: a zombie that walks into it would always be quicker. */
    private void strike() {
        LivingEntity target = this.getTarget();
        if (this.butt < BUTT || this.butt >= BUTT + 7 || target == null || !this.getBoundingBox().inflate(REACH, 0.25, REACH).intersects(target.getBoundingBox())) return;
        this.butt = BUTT + 7;
        this.doHurtTarget(target);
        // It bounces off.
        this.setDeltaMovement(this.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(0.22).add(0, 0.16, 0));
        this.hasImpulse = true;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!super.doHurtTarget(target)) return false;
        target.setSecondsOnFire(4);
        this.playSound(Content.KINDLE_BUTT.get(), 0.9F, 0.95F + this.random.nextFloat() * 0.1F);
        if (this.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.FLAME, target.getX(), this.getY(0.6), target.getZ(), 6, 0.15, 0.15, 0.15, 0.03);
        return true;
    }

    // Being hit

    /** Whether it is rolling about after a blow. */
    public boolean isTumbling() {
        return this.entityData.get(TUMBLING);
    }

    public boolean isAfraid() {
        return this.entityData.get(AFRAID);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!(this.level() instanceof ServerLevel) || !this.isAlive()) return true;
        Vec3 from = source.getSourcePosition();
        this.butt = 0;
        if (this.isWild()) {
            this.afraid = FRIGHT + this.random.nextInt(60);
            this.entityData.set(AFRAID, true);
            this.danger = from != null ? from : this.position();
            this.setTarget(null);
        }
        if (from != null) this.knockAway(from);
        return true;
    }

    /** It weighs next to nothing. */
    private void knockAway(Vec3 from) {
        Vec3 away = this.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? this.getLookAngle().multiply(-1, 0, -1).normalize() : away.normalize();
        this.setDeltaMovement(away.x * FLING, LIFT, away.z * FLING);
        this.hasImpulse = this.hurtMarked = true;
        this.tumble = 1;
        this.entityData.set(TUMBLING, true);
        this.getNavigation().stop();
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // The blow has already sent it off.
        if (this.tumble != 1) super.knockback(strength, x, z);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isTumbling();
    }

    /** Away from where it was hit, until it has got over it. */
    private final class Flee extends Goal {
        private Flee() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return Kindle.this.isAfraid() && !Kindle.this.isTumbling();
        }

        @Override
        public void tick() {
            if (!Kindle.this.getNavigation().isDone()) return;
            Vec3 danger = Kindle.this.getLastHurtByMob() != null && Kindle.this.getLastHurtByMob().isAlive() ? Kindle.this.getLastHurtByMob().position() : Kindle.this.danger;
            Vec3 refuge = danger == null ? DefaultRandomPos.getPos(Kindle.this, 10, 5) : DefaultRandomPos.getPosAway(Kindle.this, 12, 6, danger);
            if (refuge != null) Kindle.this.getNavigation().moveTo(refuge.x, refuge.y, refuge.z, 1.6);
        }

        @Override
        public void stop() {
            Kindle.this.getNavigation().stop();
        }
    }

    // Every tick

    @Override
    public void tick() {
        this.fall = this.getDeltaMovement().y;
        super.tick();
        if (this.popped >= 0 && ++this.popped > POP) this.popped = -1;
        if (!this.level().isClientSide) this.strike();
        if (this.butt > 0 && ++this.butt > BUTT_END) {
            this.butt = 0;
            this.rest = REST;
        }
        if (this.leap > 0 && ++this.leap > 3 && (this.onGround() || this.isBathing() || this.leap > 40)) this.land();
        if (this.level().isClientSide) this.turnOver();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        this.rest--;
        if (this.tumble > 0) this.roll();
        if (this.afraid > 0 && --this.afraid == 0) this.entityData.set(AFRAID, false);
        this.soak(level);
    }

    private void land() {
        this.leap = 0;
        if (!this.isBathing()) return;
        if (!this.level().isClientSide) {
            this.playSound(Content.KINDLE_DIVE.get(), 0.9F, 1);
            return;
        }
        for (int i = 0; i < 9; i++) this.level().addParticle(ParticleTypes.LAVA, this.getRandomX(0.8), this.getY(0.8), this.getRandomZ(0.8), 0, 0, 0);
    }

    /** Like a ball, but not so fast that nobody can see it. */
    private void turnOver() {
        this.rolledO.set(this.rolled);
        this.looseO = this.loose;
        boolean tumbling = this.isTumbling();
        this.loose = Mth.approach(this.loose, tumbling ? 1 : 0, tumbling ? 0.34F : 0.14F);
        double x = this.getX() - this.xo, z = this.getZ() - this.zo, way = Math.sqrt(x * x + z * z);
        if (!tumbling) this.rolled.nlerp(new Quaternionf(), this.loose > 0 ? 0.3F : 1);
        else if (way > 0.004) this.rolled.premul(new Quaternionf().rotationAxis((float) Math.min(way / RADIUS, 0.8), (float) (z / way), 0, (float) (-x / way))).normalize();
    }

    public Quaternionf rolled(float partialTick) {
        return new Quaternionf(this.rolledO).nlerp(this.rolled, partialTick);
    }

    /** From 0 to 1: whether it hovers and looks about, or lies on the ground like a ball. */
    public float loose(float partialTick) {
        return Mth.lerp(partialTick, this.looseO, this.loose);
    }

    /** Bounces, rolls, and gets up again. */
    private void roll() {
        this.tumble++;
        if (this.isBathing() || this.tumble > 60) this.tumble = 0;
        else if (this.onGround()) {
            if (this.fall < -0.18) {
                Vec3 movement = this.getDeltaMovement();
                this.setDeltaMovement(movement.x, -this.fall * 0.45, movement.z);
                this.hasImpulse = true;
                this.playSound(Content.KINDLE_BOUNCE.get(), (float) Mth.clamp(-this.fall, 0.2, 0.7), 1.1F + this.random.nextFloat() * 0.2F);
            } else if (this.tumble > 14 && this.getDeltaMovement().horizontalDistanceSqr() < 0.004) this.tumble = 0;
        }
        if (this.tumble == 0) this.entityData.set(TUMBLING, false);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BUTT_EVENT) this.butt = 1;
        else if (id == POP_EVENT) this.popped = 0;
        else if (id == LEAP_EVENT) this.leap = 1;
        else super.handleEntityEvent(id);
    }

    @Override
    public void aiStep() {
        // It sinks slowly instead of falling, unless somebody has just hit it, or it cannot wait to get there.
        if (!this.isTumbling() && this.leap <= 0 && !this.onGround() && !this.isBathing() && this.getDeltaMovement().y < 0) this.setDeltaMovement(this.getDeltaMovement().multiply(1, 0.75, 1));
        if (this.level().isClientSide) {
            if (this.random.nextInt(30) == 0 && !this.isSilent())
                this.level().playLocalSound(this.getX(), this.getY(0.5), this.getZ(), Content.KINDLE_BURN.get(), this.getSoundSource(), 0.4F + this.random.nextFloat() * 0.3F, 0.9F + this.random.nextFloat() * 0.3F, false);
            if (this.random.nextInt(7) == 0) this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.6), this.getY(0.9), this.getRandomZ(0.6), 0, 0.02, 0);
            if (this.random.nextInt(this.isTumbling() ? 2 : 16) == 0) this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0.01, 0);
        }
        super.aiStep();
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isControlledByLocalInstance()) super.travel(input);
        else if (this.isBathing()) Kindling.swim(this, input, DEEP);
        else if (this.isTumbling()) {
            // Like a ball.
            this.move(MoverType.SELF, this.getDeltaMovement());
            Vec3 movement = this.getDeltaMovement();
            double slower = this.onGround() ? 0.72 : 0.91;
            this.setDeltaMovement(movement.x * slower, (movement.y - this.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get())) * 0.98, movement.z * slower);
            this.calculateEntityAnimation(false);
        } else super.travel(input);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LavaNavigation(this, level);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canDrownInFluidType(FluidType type) {
        return !Metal.isAround(this) && super.canDrownInFluidType(type);
    }

    /** Rain only makes it hiss, as with Flickers. */
    @Override
    public boolean isSensitiveToWater() {
        return this.isInWaterOrBubble();
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
    }

    // It carries its own light.

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override
    public float getLightLevelDependentMagicValue() {
        return 1;
    }

    @Override
    protected void updateNoActionTime() {
    }

    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return this.isWild() && super.isPreventingPlayerRest(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Soaked", this.entityData.get(SOAKED));
        if (this.into() != null) tag.putString("Into", this.into().getSerializedName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(SOAKED, tag.getInt("Soaked"));
        int into = -1;
        for (Metal metal : Metal.values()) if (metal.getSerializedName().equals(tag.getString("Into"))) into = metal.ordinal();
        this.entityData.set(INTO, into);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Content.KINDLE_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.KINDLE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.KINDLE_DEATH.get();
    }
}

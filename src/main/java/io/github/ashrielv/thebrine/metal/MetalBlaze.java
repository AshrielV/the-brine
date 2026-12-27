package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.DefendOwnerGoal;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.StayGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;


/** A blaze raised on a molten metal. It floats instead of walking, and fights in its own way. */
public abstract class MetalBlaze extends Blaze implements MetalMob {
    public static final int RODS = 12;
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(MetalBlaze.class, EntityDataSerializers.INT);
    /** One bit for each rod, set while something is special about it. After those, the rod that is in use, and on which side. */
    private static final EntityDataAccessor<Integer> SPECIAL_RODS = SynchedEntityData.defineId(MetalBlaze.class, EntityDataSerializers.INT);

    private final Metal metal;
    protected final Moves moves;
    private final Fade jolt = new Fade(0.12F, 0);
    /** Ticks until each rod is itself again. */
    private final int[] rodTimers = new int[RODS];
    private float spin, spinO;
    protected int rest;

    protected MetalBlaze(EntityType<? extends MetalBlaze> type, Level level, Metal metal) {
        super(type, level);
        this.metal = metal;
        this.moves = new Moves(this.entityData, MOVE);
        this.moveControl = new HoverControl(this);
    }

    static float voice(Metal metal) {
        return switch (metal) {
            case LEAD -> 0.75F;
            case IRON -> 0.85F;
            case DAWNSTONE -> 0.95F;
            case PLATINUM -> 1.12F;
            case GOLD -> 1.2F;
            case SILVER -> 1.3F;
            case COPPER -> 1.05F;
            case TIN -> 1.4F;
            case ZINC -> 1.1F;
            case ALUMINUM -> 1.35F;
            case ELECTRUM -> 1.25F;
            case NICKEL -> 0.92F;
            case BRONZE -> 0.8F;
            case BRASS -> 1.15F;
            case CONSTANTAN -> 1;
            case INVAR -> 0.88F;
            case MITHRIL -> 1.3F;
            case URANIUM -> 0.82F;
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0);
        builder.define(SPECIAL_RODS, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (MOVE.equals(data)) this.moves.check();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new StayGoal(this));
        this.goalSelector.addGoal(2, new FightGoal<>(this));
        this.goalSelector.addGoal(4, this.createFollowGoal());
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
        this.goalSelector.addGoal(0, new AttuneGoal<>(this));
        this.goalSelector.addGoal(7, this.createStrollGoal());
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, this.createDefendGoal());
        this.targetSelector.addGoal(2, this.createRevengeGoal());
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, player -> this.isWild()));
    }

    protected Goal createFollowGoal() {
        return new FollowOwnerGoal(this);
    }

    /** What it does when there is nothing to do. */
    protected Goal createStrollGoal() {
        return new WaterAvoidingRandomStrollGoal(this, 1, 0);
    }

    protected Goal createDefendGoal() {
        return new DefendOwnerGoal(this);
    }

    protected Goal createRevengeGoal() {
        return new HurtByTargetGoal(this);
    }

    /** Whether to show a particle that it could show now. */
    public boolean smolders() {
        return this.presence(1) > 0.6F;
    }

    /** Whether it is as much at home under water as above it. */
    protected boolean dives() {
        return false;
    }

    @Override
    public Metal metal() {
        return this.metal;
    }

    @Override
    public Moves moves() {
        return this.moves;
    }

    public boolean isWild() {
        return Bond.of(this) == null;
    }

    // Its rods

    public boolean isSpecial(int rod) {
        return (this.entityData.get(SPECIAL_RODS) >> rod & 1) != 0;
    }

    /** The rod it is using at the moment. */
    public int activeRod() {
        return this.entityData.get(SPECIAL_RODS) >> RODS & 15;
    }

    /** The side on which it uses that: 1 for its right, -1 for its left. */
    public int activeSide() {
        return (this.entityData.get(SPECIAL_RODS) >> RODS + 4 & 1) == 0 ? 1 : -1;
    }

    protected void setActiveRod(int rod, int side) {
        this.entityData.set(SPECIAL_RODS, this.entityData.get(SPECIAL_RODS) & (1 << RODS) - 1 | rod << RODS | (side > 0 ? 0 : 1) << RODS + 4);
    }

    /** Marks a rod, for this many ticks or until somebody unmarks it if that is 0. */
    protected void mark(int rod, int ticks) {
        this.entityData.set(SPECIAL_RODS, this.entityData.get(SPECIAL_RODS) | 1 << rod);
        this.rodTimers[rod] = ticks;
    }

    protected void unmark(int rod) {
        this.entityData.set(SPECIAL_RODS, this.entityData.get(SPECIAL_RODS) & ~(1 << rod));
        this.rodTimers[rod] = 0;
    }

    // Fighting

    protected boolean isReady() {
        return this.rest <= 0 && this.moves.idle();
    }

    protected void rest(int ticks) {
        this.moves.end();
        this.rest = ticks;
    }

    protected void watch(LivingEntity target) {
        this.getLookControl().setLookAt(target, 25, 60);
    }

    protected abstract void perform(ServerLevel level, Move move, int ticks);

    protected void show() {
    }

    protected void serverTick(ServerLevel level) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isAlive()) return;
        if (this.level() instanceof ServerLevel level) {
            this.rest--;
            for (int rod = 0; rod < RODS; rod++) if (this.rodTimers[rod] > 0 && --this.rodTimers[rod] == 0) this.unmark(rod);
            this.serverTick(level);
            if (!this.moves.idle() && !this.moves.is(Move.ATTUNE)) this.perform(level, this.moves.current(), this.moves.ticks());
        } else {
            this.spinO = this.spin;
            this.spin += this.spinSpeed();
            this.jolt.tick(0);
            if (this.smolders() && this.random.nextInt(3) == 0) {
                boolean wet = this.isInWater() && this.dives();
                this.level().addParticle(wet ? ParticleTypes.BUBBLE : Glint.flame(this.metal, 0.8F), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, wet ? 0.08 : 0.03, 0);
            }
            this.show();
        }
        this.moves.tick();
    }

    // Moving

    /** How far above the ground it likes to be. */
    protected double hoverHeight() {
        return 0.6;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new HoverNavigation(this, level);
    }

    @Override
    public void glide(Vec3 direction, double speed) {
        this.hover().glide(direction, speed);
    }

    protected HoverControl hover() {
        return (HoverControl) this.moveControl;
    }

    @Override
    protected void customServerAiStep() {
        // Blazes hop up to their target here. This one floats already.
        Vec3 movement = this.getDeltaMovement();
        super.customServerAiStep();
        this.setDeltaMovement(movement);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isControlledByLocalInstance()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.96));
            if (this.isNoAi()) this.setDeltaMovement(Vec3.ZERO);
        }
        this.calculateEntityAnimation(true);
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    // Looks and sounds

    protected float spinSpeed() {
        return 1;
    }

    @Override
    public float getSpin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    protected void jolt() {
        this.level().broadcastEntityEvent(this, MetalFlicker.JOLT);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == MetalFlicker.JOLT) this.jolt.set(1);
        else super.handleEntityEvent(event);
    }

    @Override
    public float jolt(float partialTick) {
        return this.jolt.get(partialTick);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * voice(this.metal);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("RodTimers", this.rodTimers);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] timers = tag.getIntArray("RodTimers");
        for (int rod = 0; rod < Math.min(timers.length, RODS); rod++) if (timers[rod] > 0) this.mark(rod, timers[rod]);
    }
}

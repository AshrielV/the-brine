package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.ai.flicker.DivingNavigation;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.GuardOwnerGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Kicks rods at whoever comes near and sends them flying. Water does not put it out, but it turns green in there,
 * and in the end it falls to pieces. As a pet it is a bodyguard. Brines frighten it.
 */
public class CopperFlicker extends MetalFlicker implements CopperMob {
    private static final EntityDataAccessor<Integer> OXIDATION = SynchedEntityData.defineId(CopperFlicker.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> KICKED = SynchedEntityData.defineId(CopperFlicker.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CONDUCTOR = SynchedEntityData.defineId(CopperFlicker.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LENT = SynchedEntityData.defineId(CopperFlicker.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SCARED = SynchedEntityData.defineId(CopperFlicker.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until the rod hits, and until it is back. */
    public static final int HIT = 11, END = 26;
    public static final double REACH = 4.5;
    private static final double STRENGTH = 1.25, FEAR = 10;
    private static final int REST = 26;

    private final Patina patina = new Patina(this, this.moves, OXIDATION);
    private final Horn horn = new Horn(this, CONDUCTOR);
    private final Duty duty = new Duty(this, REACH - 1.2);
    private final Loans loans = new Loans(this, LENT, () -> this.isAlive() && !this.isDoused() && !this.isTooBusyToFight(), 1, 3, 5, 7);

    public CopperFlicker(EntityType<? extends CopperFlicker> type, Level level) {
        super(type, level, Metal.COPPER);
        this.setPathfindingMalus(PathType.WATER, 0);
        this.setPathfindingMalus(PathType.WATER_BORDER, 0);
        if (!level.isClientSide) this.goalSelector.addGoal(2, this.duty.goal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OXIDATION, 0);
        builder.define(KICKED, (float) REACH);
        builder.define(SCARED, false);
        builder.define(LENT, 0);
        builder.define(CONDUCTOR, -1);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new ShunGoal(this, Brine.class, FEAR, TargetingConditions.forNonCombat()) {
            @Override
            protected double height() {
                return FEAR;
            }
        });
    }

    @Override
    protected Goal createFollowGoal() {
        return new FollowOwnerGoal(this, 4, 2.5);
    }

    @Override
    protected Goal createDefendGoal() {
        return new GuardOwnerGoal(this);
    }

    @Override
    protected Goal createRevengeGoal() {
        return GuardOwnerGoal.revenge(this);
    }

    // The kick

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.horn.isPlaying()) {
            this.getNavigation().stop();
            return;
        }
        this.watch(target);
        double gap = Kick.gap(this, target);
        if (sees && gap < REACH - 0.4 && this.isReady()) this.moves.start(Move.KICK);
        // Just within reach, so that what it bats away stays away.
        if (!this.duty.steer(target)) Footwork.hold(this, target, gap, sees, 1.8, REACH - 1, this.moves.idle() ? 1.15 : 0.5, 0);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.TRUMPET || move == Move.THRUM) this.horn.perform(level, ticks);
        if (move != Move.KICK) return;
        if (ticks == 2) this.playSound(Content.COPPER_COCK.get(), 0.7F, 1.3F);
        LivingEntity target = this.getTarget();
        if (ticks == HIT - 4) this.entityData.set(KICKED, Kick.guess(this, target, REACH));
        if (ticks == HIT) {
            Vec3 aim = target != null ? Combat.center(target).subtract(Combat.center(this)).normalize() : this.getLookAngle();
            this.playSound(Content.COPPER_KICK.get(), 0.8F, 1.2F);
            this.entityData.set(KICKED, (float) Kick.strike(level, this, aim, REACH, STRENGTH, 1));
            // It feels that itself.
            if (!this.isPassenger()) this.setDeltaMovement(this.getDeltaMovement().subtract(aim.x * 0.22, 0, aim.z * 0.22));
        }
        if (ticks >= END) this.rest(REST);
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.KICK) && this.moves.ticks() < HIT) this.moves.end();
    }

    @Override
    public float kickReach() {
        return this.entityData.get(KICKED);
    }

    @Override
    public Duty duty() {
        return this.duty;
    }

    @Override
    public Horn horn() {
        return this.horn;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && source.getEntity() != null) this.horn.onHit();
        return hurt;
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == Horn.NOTE) this.horn.pop();
        else super.handleEntityEvent(event);
    }

    @Override
    public Loans loans() {
        return this.loans;
    }

    // Brines

    /** Whether there is a Brine around. Its rods huddle together then. */
    public boolean isScared() {
        return this.entityData.get(SCARED);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Brine) && super.canAttack(target);
    }

    @Override
    public boolean isTooBusyToFight() {
        return this.isScared() || this.isStiff();
    }

    // Under water

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        // It may have turned into something else.
        if (this.isRemoved()) return;
        if (this.tickCount % 5 == 0) {
            this.entityData.set(SCARED, !this.isStiff() && !level.getEntitiesOfClass(Brine.class, this.getBoundingBox().inflate(FEAR), brine -> brine.isAlive() && this.hasLineOfSight(brine)).isEmpty());
        }
        this.patina.tick(level, this.isBathing(), !this.isDoused());
        if (this.isRemoved()) return;
        this.loans.tick(level);
        this.duty.tick(level);
    }

    @Override
    public float oxidation() {
        return this.patina.share();
    }

    @Override
    public boolean isWaxed() {
        return this.patina.isWaxed();
    }

    @Override
    public void wax(boolean waxed) {
        this.patina.wax(waxed);
    }

    @Override
    public void scrape() {
        this.patina.scrape();
    }

    /** From the pile that is left of it, out cold. */
    void awaken() {
        this.setDoused(true);
        this.patina.set(Patina.FULL);
        this.moves.start(Move.AWAKEN);
    }

    @Override
    public void onFed(@Nullable Metal metal) {
        this.patina.set(0);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isStiff();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isStiff()) this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    public boolean dives() {
        return true;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new DivingNavigation(this, level);
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isInWater() || !this.isControlledByLocalInstance()) {
            super.travel(input);
            return;
        }
        if (this.isStiff() || this.isDoused()) this.patina.drift();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.95));
        this.calculateEntityAnimation(true);
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    protected float spinSpeed() {
        if (this.horn.isPlaying()) return this.moves.is(Move.THRUM) ? 0 : 0.25F;
        return super.spinSpeed() * (1 - 0.75F * this.oxidation()) * (this.isScared() ? 0.4F : 1);
    }

    /** Down there it bubbles instead. The greener it is, the less there is left to burn. */
    @Override
    protected void smoke() {
        if (!this.isInWater()) {
            if (this.isDoused() || this.random.nextFloat() >= this.oxidation()) super.smoke();
        }
        else if (!this.isDoused() && this.random.nextInt(3) != 0) this.addParticle(ParticleTypes.BUBBLE, 0.08);
        else if (this.random.nextInt(12) == 0) this.addParticle(ParticleTypes.BUBBLE, 0.03);
    }

    // One that has a pile already must not come back with it.

    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && !this.isGone();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || this.isGone();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Oxidation", this.patina.ticks());
        tag.putBoolean("Waxed", this.patina.isWaxed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.patina.set(tag.getInt("Oxidation"));
        this.patina.wax(tag.getBoolean("Waxed"));
    }
}

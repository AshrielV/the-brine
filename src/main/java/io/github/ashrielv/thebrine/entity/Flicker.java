package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.ai.flicker.FleeToLavaGoal;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import io.github.ashrielv.thebrine.entity.ai.flicker.ScorchGoal;
import io.github.ashrielv.thebrine.entity.ai.flicker.SoakGoal;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.DefendOwnerGoal;
import io.github.ashrielv.thebrine.pet.FollowOwnerGoal;
import io.github.ashrielv.thebrine.pet.StayGoal;
import io.github.ashrielv.thebrine.pet.Taming;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A blaze that has nearly burnt out. It sits in lava pools of the Overworld, heats up much faster while it is in there,
 * and flees back when it is badly hurt. See {@link io.github.ashrielv.thebrine.pet.Taming} for how it becomes a pet.
 */
public class Flicker extends Monster {
    public enum Attack {
        NONE, WAVE, FOUNTAIN
    }

    private static final EntityDataAccessor<Boolean> DOUSED = SynchedEntityData.defineId(Flicker.class, EntityDataSerializers.BOOLEAN);
    /** The attack, plus four times the ticks it takes to heat up. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(Flicker.class, EntityDataSerializers.INT);
    private static final AttributeModifier DOUSED_SPEED = new AttributeModifier(TheBrine.id("doused"), -0.65, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    /** Ticks for it to regain one health in lava, the same as a Brine under water. */
    private static final int HEAL_INTERVAL = 80;
    /** Ticks to heat up for an attack and to recover from one. */
    private static final int HEAT_UP = 32, HEAT_UP_IN_LAVA = 15, COOL_DOWN = 60, COOL_DOWN_IN_LAVA = 15;
    /** Ticks after an attack until the rods are back in their orbits. */
    public static final int UNWIND = 12;
    /** Shares of its health at which it takes fright and at which it is over it. */
    private static final float FRIGHTENED_AT = 0.35F, CALM_AT = 0.7F;
    /** How deep it sits in lava: only the head looks out. */
    private static final double SOAK_DEPTH = 0.8;
    /** Ticks in a molten metal until it burns with the fire of that, and in anything hot until one that is out burns again. */
    private static final int BATH = 60;
    /** Two of them never spawn this close to each other. */
    private static final int SPACING = 40;

    @Nullable
    private BlockPos lava;
    private boolean searchedLava;
    private boolean frightened;
    private int coolDown;
    private int attackTicks;
    private int bathTicks;
    private float spin, spinO;

    public Flicker(EntityType<? extends Flicker> type, Level level) {
        super(type, level);
        this.xpReward = 6;
        this.setPathfindingMalus(PathType.WATER, -1);
        this.setPathfindingMalus(PathType.LAVA, 0);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 0);
        this.setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.FOLLOW_RANGE, 20).add(Attributes.STEP_HEIGHT, 1);
    }

    /** Anywhere in a natural pool of lava with air above it. */
    public static boolean checkSpawnRules(EntityType<Flicker> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        BlockPos surface = LavaPools.surface(level, pos);
        if (surface == null || !LavaPools.isNatural(level, surface)) return false;
        int rarity = level.canSeeSky(surface.above()) ? Config.FLICKER_SURFACE_RARITY.get() : Config.FLICKER_CAVE_RARITY.get();
        return random.nextInt(rarity) == 0 && level.getEntitiesOfClass(Flicker.class, new AABB(pos).inflate(SPACING)).isEmpty();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOUSED, false);
        builder.define(ATTACK, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FleeToLavaGoal(this));
        this.goalSelector.addGoal(1, new StayGoal(this));
        this.goalSelector.addGoal(2, this.createFightGoal());
        this.goalSelector.addGoal(3, this.createFollowGoal());
        this.goalSelector.addGoal(4, new SoakGoal(this));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1, 0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, this.createDefendGoal());
        this.targetSelector.addGoal(2, this.createRevengeGoal());
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, player -> this.isWild()));
    }

    protected Goal createFightGoal() {
        return new ScorchGoal(this);
    }

    /** Whether it swims under water instead of floating up. */
    public boolean dives() {
        return false;
    }

    /** Whether it sinks slowly instead of falling. */
    protected boolean floatsDown() {
        return true;
    }

    protected Goal createFollowGoal() {
        return new FollowOwnerGoal(this);
    }

    protected Goal createDefendGoal() {
        return new DefendOwnerGoal(this);
    }

    protected Goal createRevengeGoal() {
        return new HurtByTargetGoal(this);
    }

    /** Somebody has poured a bucket over it: of this metal, or of lava if it is null. */
    public void onFed(@Nullable Metal metal) {
    }

    // Out or lit

    public boolean isDoused() {
        return this.entityData.get(DOUSED);
    }

    /** Puts it out or lights it. Without a fire it is slow and harmless. */
    public void setDoused(boolean doused) {
        this.entityData.set(DOUSED, doused);
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(DOUSED_SPEED);
        if (!doused) return;
        speed.addTransientModifier(DOUSED_SPEED);
        this.setAttack(Attack.NONE, 0);
        this.setTarget(null);
        this.frightened = false;
        this.getNavigation().stop();
        this.setPersistenceRequired();
    }

    public boolean isWild() {
        return Bond.of(this) == null;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isDoused() && super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(this.isDoused() ? null : target);
    }

    // Its lava

    /** What it can live in. */
    public boolean isHome(FluidState state) {
        return state.is(FluidTags.LAVA);
    }

    /** Whether it goes to a pool by itself, to live in it or to hide there. Those of a metal have better things to do, except for a few. */
    protected boolean seeksPools() {
        return this.metal() == null;
    }

    /** How much of it is under the surface when it sits in there. */
    protected double soakDepth() {
        return SOAK_DEPTH;
    }

    /** How deep it is in lava or molten metal, which feels just the same to it. */
    private double bathDepth() {
        double lava = this.getFluidHeight(FluidTags.LAVA);
        FluidState state = this.level().getFluidState(this.blockPosition());
        return state.is(Metal.MOLTEN) ? Math.max(lava, this.getFluidTypeHeight(state.getFluidType())) : lava;
    }

    public boolean isBathing() {
        return this.bathDepth() > 0;
    }

    /** The metal whose fire it has, or null for ordinary fire. */
    @Nullable
    public Metal metal() {
        return null;
    }

    /** The surface of the lava it calls home, if there is any left nearby. */
    @Nullable
    public BlockPos lava() {
        if (!this.seeksPools()) return null;
        if (this.lava != null && !this.isHome(this.level().getFluidState(this.lava))) this.lava = this.searchLava();
        return this.lava;
    }

    /** It cannot get there, so it no longer tries. */
    public void giveUpOnLava() {
        this.lava = null;
        this.frightened = false;
    }

    /** Looks around once more, as it may have got somewhere else since. */
    protected void lookForLava() {
        BlockPos found = this.searchLava();
        if (found != null) this.lava = found;
    }

    @Nullable
    private BlockPos searchLava() {
        return this.seeksPools() && this.level() instanceof ServerLevel level ? LavaPools.nearest(level, this.blockPosition(), this::isHome) : null;
    }

    /** The share of its health at which it takes fright. */
    protected float frightenedAt() {
        return FRIGHTENED_AT;
    }

    public boolean isFrightened() {
        return this.frightened;
    }

    /** Badly hurt, and there is lava to flee to. */
    public boolean wantsToFlee() {
        return this.frightened && this.isWild() && !this.isBathing() && this.lava() != null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && this.isAlive() && this.isWild() && !this.isDoused()
                && this.getHealth() <= this.getMaxHealth() * this.frightenedAt() && this.lava() != null) this.frightened = true;
        return hurt;
    }

    // Attacks

    public Attack getAttack() {
        return Attack.values()[this.entityData.get(ATTACK) & 3];
    }

    private int heatUpTicks() {
        return this.entityData.get(ATTACK) >> 2;
    }

    private void setAttack(Attack attack, int heatUpTicks) {
        this.entityData.set(ATTACK, attack.ordinal() | heatUpTicks << 2);
        this.attackTicks = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (ATTACK.equals(data) && this.level().isClientSide) this.attackTicks = 0;
    }

    /** Whether it is in the middle of an attack. */
    public boolean isBusy() {
        return this.getAttack() != Attack.NONE;
    }

    public boolean canStartAttack() {
        return this.coolDown <= 0 && this.getAttack() == Attack.NONE && !this.isDoused();
    }

    public void startAttack(Attack attack) {
        this.setAttack(attack, this.isBathing() ? HEAT_UP_IN_LAVA : HEAT_UP);
        this.playSound(Content.FLICKER_CHARGE.get(), 1, this.isBathing() ? 1.8F : 1);
    }

    /** From 0 to 1 while it heats up, and back to 0 right after. */
    public float heat(float partialTick) {
        if (this.getAttack() == Attack.NONE) return 0;
        float ticks = this.attackTicks + partialTick, heatUp = this.heatUpTicks();
        return ticks < heatUp ? ticks / heatUp : Mth.clamp(1 - (ticks - heatUp) / UNWIND, 0, 1);
    }

    /** From 0 to 1 while the rods fly apart after an attack and settle, or -1 at any other time. */
    public float unwinding(float partialTick) {
        float ticks = this.attackTicks + partialTick - this.heatUpTicks();
        return this.getAttack() == Attack.NONE || ticks < 0 ? -1 : Math.min(ticks / UNWIND, 1);
    }

    private void release(ServerLevel level) {
        if (this.getAttack() == Attack.WAVE) {
            LivingEntity target = this.getTarget();
            Vec3 from = this.position().add(0, this.getBbHeight() * 0.6, 0);
            Vec3 aim = target != null && target.isAlive() ? target.getBoundingBox().getCenter().subtract(from) : this.getLookAngle();
            FlameWave wave = new FlameWave(this, from, aim);
            this.setYRot(wave.getYRot());
            this.yBodyRot = this.yHeadRot = wave.getYRot();
            level.addFreshEntity(wave);
            this.playSound(Content.FLICKER_SHOOT.get(), 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
        } else {
            Ember.fountain(level, this, 3 + this.random.nextInt(4));
            level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(1), this.getZ(), 5, 0.1, 0.1, 0.1, 0);
            this.playSound(Content.FLICKER_ERUPT.get(), 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
        }
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && this.isAlive()) this.serverTick(level);
        if (this.getAttack() != Attack.NONE && this.isAlive()) {
            this.attackTicks++;
            if (this.level() instanceof ServerLevel level) {
                if (this.attackTicks == this.heatUpTicks()) this.release(level);
                else if (this.attackTicks >= this.heatUpTicks() + UNWIND) {
                    this.setAttack(Attack.NONE, 0);
                    this.coolDown = this.isBathing() ? COOL_DOWN_IN_LAVA : COOL_DOWN + this.random.nextInt(20);
                }
            }
        }
        if (this.level().isClientSide) {
            this.spinO = this.spin;
            this.spin += this.spinSpeed() * Forged.pace(this);
        }
    }

    /** How fast its rods circle, where 1 is normal. */
    protected float spinSpeed() {
        return this.isDoused() ? 0.1F : 1 - this.heat(1) * 0.6F;
    }

    protected void serverTick(ServerLevel level) {
        if (!this.searchedLava) {
            // One that spawned in a pool finds that one. Any other looks around once.
            this.searchedLava = true;
            this.lava = this.searchLava();
        }
        // The heat of the lava is there at once.
        this.coolDown = this.isBathing() ? Math.min(this.coolDown - 1, COOL_DOWN_IN_LAVA) : this.coolDown - 1;
        if (this.tickCount % HEAL_INTERVAL == 0 && this.isBathing() && !this.isDoused()) this.heal(1);
        if (this.frightened && this.getHealth() >= this.getMaxHealth() * CALM_AT) this.frightened = false;
        Cold.tick(this);
        // Once it burns with the fire of a metal, no other one gets into it that way.
        Metal bath = this.metal() == null ? Metal.of(level.getFluidState(this.blockPosition())) : null;
        this.bathTicks = this.isBathing() && (bath != null || this.isDoused()) ? this.bathTicks + 1 : 0;
        if (this.bathTicks > 0) Taming.soak(level, this, bath, this.bathTicks >= BATH);
    }

    @Override
    public void aiStep() {
        if (this.floatsDown() && !this.onGround() && this.getDeltaMovement().y < 0 && !(this.dives() && this.isInWater())) this.setDeltaMovement(this.getDeltaMovement().multiply(1, 0.6, 1));
        if (this.level().isClientSide) this.smoke();
        super.aiStep();
    }

    /** Mostly smoke, now and then a flame. */
    protected void smoke() {
        if (this.isDoused()) {
            if (this.random.nextInt(9) == 0) this.addParticle(ParticleTypes.WHITE_SMOKE, 0.02);
            if (this.random.nextInt(12) == 0) this.addParticle(ParticleTypes.FALLING_WATER, 0);
            return;
        }
        if (this.random.nextInt(24) == 0 && !this.isSilent()) {
            this.level().playLocalSound(this.getX(), this.getY(0.5), this.getZ(), Content.FLICKER_BURN.get(), this.getSoundSource(),
                    0.7F + this.random.nextFloat() * 0.5F, 0.8F + this.random.nextFloat() * 0.5F, false);
        }
        float heat = this.heat(1);
        if (this.random.nextInt(5) != 0) this.addParticle(ParticleTypes.SMOKE, 0.02);
        if (this.random.nextInt(6) == 0) this.addParticle(ParticleTypes.LARGE_SMOKE, 0.01);
        if (this.random.nextInt(14) == 0 || this.random.nextFloat() < heat) this.addParticle(this.flame(), 0.01 + heat * 0.03);
    }

    protected ParticleOptions flame() {
        return ParticleTypes.SMALL_FLAME;
    }

    protected void addParticle(ParticleOptions particle, double rise) {
        this.level().addParticle(particle, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, rise, 0);
    }

    /** Clients turn the rods with this. */
    public float getSpin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    // Moving

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LavaNavigation(this, level);
    }

    @Override
    protected void customServerAiStep() {
        // Hovers up to whoever stands above it, like a blaze.
        LivingEntity target = this.getTarget();
        if (target != null && !this.isBathing() && this.distanceToSqr(target) < 100 && this.canAttack(target)) {
            boolean hangs = this.hangsBelow(target);
            if (hangs || target.getEyeY() > this.getEyeY() + 1.5) {
                Vec3 movement = this.getDeltaMovement(), way = hangs ? target.position().subtract(this.position()).multiply(1, 0, 1).normalize().scale(0.04) : Vec3.ZERO;
                this.setDeltaMovement(movement.add(way.x, (0.3 - movement.y) * 0.3, way.z));
                this.hasImpulse = true;
            }
        }
        super.customServerAiStep();
    }

    /** Whether it has slipped off the ledge on which its target stands. It would hover right beside that, and never get back. */
    private boolean hangsBelow(LivingEntity target) {
        if (this.onGround() || this.getY() > target.getY() + 0.2 || this.getY() < target.getY() - 2) return false;
        AABB below = this.getBoundingBox().expandTowards(0, -2, 0);
        // Over a pool it is right where it wants to be.
        return this.level().noCollision(this, below) && !this.level().containsAnyLiquid(below)
                && !this.level().noCollision(target, target.getBoundingBox().expandTowards(0, -0.5, 0));
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isBathing() || !this.isControlledByLocalInstance()) {
            super.travel(input);
            return;
        }
        // Swims as fast as it walks, and floats with its head out.
        this.moveRelative(this.getSpeed() * 0.45F, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        double lift = Mth.clamp((this.bathDepth() - this.soakDepth()) * 0.1, -0.03, 0.06);
        Vec3 movement = this.getDeltaMovement().multiply(0.7, 0.8, 0.7).add(0, lift, 0);
        // Over the edge of the pool.
        boolean leaving = this.horizontalCollision && this.isFree(movement.x, 1, movement.z);
        this.setDeltaMovement(movement.x, leaving ? 0.35 : movement.y, movement.z);
        this.calculateEntityAnimation(false);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Rain only makes it hiss. It could not live in open pools otherwise. */
    @Override
    public boolean isSensitiveToWater() {
        return this.isInWaterOrBubble() || !this.isInWaterRainOrBubble();
    }

    // Keeping it around

    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override
    public float getLightLevelDependentMagicValue() {
        return 1;
    }

    /** Monsters lose interest in the light, but this one lives in it. */
    @Override
    protected void updateNoActionTime() {
    }

    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return !this.isDoused() && super.isPreventingPlayerRest(player);
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return !this.isDoused();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Doused", this.isDoused());
        tag.putBoolean("Frightened", this.frightened);
        tag.putBoolean("SearchedLava", this.searchedLava);
        if (this.lava != null) tag.put("Lava", NbtUtils.writeBlockPos(this.lava));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setDoused(tag.getBoolean("Doused"));
        this.frightened = tag.getBoolean("Frightened");
        this.searchedLava = tag.getBoolean("SearchedLava");
        this.lava = NbtUtils.readBlockPos(tag, "Lava").orElse(null);
    }

    // Sounds

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return this.isDoused() ? null : Content.FLICKER_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.FLICKER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.FLICKER_DEATH.get();
    }
}

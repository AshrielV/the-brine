package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.AvoidGuardiansGoal;
import io.github.ashrielv.thebrine.entity.ai.BrineNavigation;
import io.github.ashrielv.thebrine.entity.ai.CircleRuinsGoal;
import io.github.ashrielv.thebrine.entity.ai.FightGoal;
import io.github.ashrielv.thebrine.entity.ai.FlyControl;
import io.github.ashrielv.thebrine.entity.ai.FollowAidedPlayerGoal;
import io.github.ashrielv.thebrine.entity.ai.HavenGoal;
import io.github.ashrielv.thebrine.entity.ai.PatrolHavenGoal;
import io.github.ashrielv.thebrine.entity.ai.ReturnToWaterGoal;
import io.github.ashrielv.thebrine.entity.ai.SwimControl;
import io.github.ashrielv.thebrine.entity.ai.WanderGoal;
import io.github.ashrielv.thebrine.ruin.GuardPost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A water elemental. Most wander the ocean, keep away from guardians and only fight back. Those with a {@link GuardPost}
 * circle their ruins instead. How it moves and fights comes from the Deep One Mage of Alex's Caves, see {@link MageCombat}.
 */
public class Brine extends PathfinderMob implements GeoEntity {
    /** What the whole body is busy with, and for how many ticks. */
    public enum Move {
        NONE(0), CAST(25), SPIN(70), COLLAPSE(80),
        /** What it feels: that it has found a conduit, and that it has lost it. */
        DANCE(64), MOPE(36);

        public final int ticks;

        Move(int ticks) {
            this.ticks = ticks;
        }
    }

    private static final EntityDataAccessor<Byte> MOVE = SynchedEntityData.defineId(Brine.class, EntityDataSerializers.BYTE);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.brine.idle2");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.brine.walk2");
    private static final RawAnimation CAST = RawAnimation.begin().thenPlay("animation.brine.cast");
    private static final RawAnimation SPIN = RawAnimation.begin().thenPlay("animation.brine.spin");
    private static final RawAnimation COLLAPSE = RawAnimation.begin().thenPlayAndHold("animation.brine.collapse");
    private static final RawAnimation DANCE = RawAnimation.begin().thenPlay("animation.brine.dance");
    private static final RawAnimation MOPE = RawAnimation.begin().thenPlay("animation.brine.mope");
    /** A target that gets this far away has escaped. */
    private static final double ESCAPE_DISTANCE = 64;
    /** Ticks for it to regain one health under water. A well-fed player heals just as fast. */
    private static final int HEAL_INTERVAL = 80;

    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final MageCombat combat = new MageCombat(this);
    private final Allegiance allegiance = new Allegiance(this);
    private final Haven haven = new Haven(this);
    @Nullable
    private GuardPost guardPost;
    private boolean outOfWater;
    private int moveTicks;
    private boolean restartAnimation;

    public Brine(EntityType<? extends Brine> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.setPathfindingMalus(PathType.WATER, 0);
        this.setPathfindingMalus(PathType.WATER_BORDER, 0);
        this.moveControl = new SwimControl(this);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.MAX_HEALTH, 18)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 48);
    }

    public static boolean checkSpawnRules(EntityType<Brine> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        return pos.getY() < level.getSeaLevel() - 5 && level.getFluidState(pos.below()).is(FluidTags.WATER)
                && random.nextInt(Config.WANDERING_RARITY.get()) == 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FightGoal(this));
        this.goalSelector.addGoal(1, new FollowAidedPlayerGoal(this));
        this.goalSelector.addGoal(2, new HavenGoal(this));
        this.goalSelector.addGoal(3, new AvoidGuardiansGoal(this));
        this.goalSelector.addGoal(4, new ReturnToWaterGoal(this));
        this.goalSelector.addGoal(5, new CircleRuinsGoal(this));
        this.goalSelector.addGoal(5, new PatrolHavenGoal(this));
        this.goalSelector.addGoal(6, new WanderGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16) {
            @Override
            public boolean canUse() {
                return !Brine.this.isGuarding() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public MageCombat combat() {
        return this.combat;
    }

    public Allegiance allegiance() {
        return this.allegiance;
    }

    public Haven haven() {
        return this.haven;
    }

    /** Whether it dances or hangs its head. */
    public boolean isMoved() {
        return this.getMove() == Move.DANCE || this.getMove() == Move.MOPE;
    }

    /** Whether nothing else keeps it busy. */
    boolean isFree() {
        return this.isAlive() && !this.isNoAi() && !this.isGuarding() && !this.isCollapsing() && !this.allegiance.isAiding() && this.getTarget() == null;
    }

    // Guarding

    public void guard(GuardPost post) {
        this.guardPost = post;
        this.setPersistenceRequired();
    }

    public boolean isGuarding() {
        return this.guardPost != null;
    }

    @Nullable
    public GuardPost guardPost() {
        return this.guardPost;
    }

    /** Someone meddled with the ruins. */
    public void provoke(LivingEntity intruder) {
        if (!this.isCollapsing() && !(this.getTarget() instanceof Player) && this.canAttack(intruder)) this.setTarget(intruder);
    }

    // Fighting

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isCollapsing() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && this.isAlive() && source.getEntity() instanceof LivingEntity attacker) this.retaliate(attacker);
        return hurt;
    }

    private void retaliate(LivingEntity attacker) {
        // Guardians sting whoever touches them. That is no reason to start a fight with one.
        if (attacker instanceof Guardian || attacker instanceof Brine || this.allegiance.forgives(attacker)) return;
        if (this.canAttack(attacker)) this.setTarget(attacker);
    }

    /** Whether its magic passes this one by: friends, and guardians that nobody asked it to fight. */
    public boolean spares(Entity entity) {
        if (entity == this || entity instanceof Brine) return true;
        if (entity == this.getTarget()) return false;
        if (entity instanceof Guardian guardian && !this.allegiance.hunts(guardian)) return true;
        // Those who come to see its conduit are not to be washed away along with the monsters.
        if (this.haven.isSettled() && !(entity instanceof Enemy)) return true;
        return this.isAlliedTo(entity);
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof Brine) return true;
        Player friend = this.allegiance.player();
        return friend != null && (entity == friend || entity.isAlliedTo(friend)) || super.isAlliedTo(entity);
    }

    private boolean isWithinReach(LivingEntity target) {
        return target.isAlive() && target.level() == this.level() && this.canAttack(target) && this.distanceToSqr(target) < ESCAPE_DISTANCE * ESCAPE_DISTANCE;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.getTarget() != null && !this.isWithinReach(this.getTarget())) this.setTarget(null);
        this.allegiance.tick();
        this.haven.tick((ServerLevel) this.level());
        if (this.isMoved() && this.getTarget() != null) this.setMove(Move.NONE);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || source.is(DamageTypes.IN_WALL);
    }

    // Moves

    public Move getMove() {
        return Move.values()[this.entityData.get(MOVE)];
    }

    /** Ticks since the current move began. */
    public int getMoveTicks() {
        return this.moveTicks;
    }

    void setMove(Move move) {
        this.entityData.set(MOVE, (byte) move.ordinal());
        this.moveTicks = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (MOVE.equals(data) && this.level().isClientSide) {
            this.moveTicks = 0;
            this.restartAnimation = true;
        }
    }

    public boolean isCollapsing() {
        return this.getMove() == Move.COLLAPSE;
    }

    /** Its work is done: the head sinks into the body, the rods draw in, and only the heart of the sea is left. */
    public void collapse() {
        if (this.isCollapsing() || !this.isAlive()) return;
        this.setTarget(null);
        this.getNavigation().stop();
        this.setMove(Move.COLLAPSE);
        this.playSound(Content.BRINE_COLLAPSE.get(), 1.5F, 1);
    }

    private void vanish(ServerLevel level) {
        this.burst(level);
        this.playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 2, 0.6F);
        ItemEntity heart = new ItemEntity(level, this.getX(), this.getY(0.4), this.getZ(), new ItemStack(Items.HEART_OF_THE_SEA), 0, 0, 0);
        heart.setDefaultPickUpDelay();
        level.addFreshEntity(heart);
        this.discard();
    }

    private void burst(ServerLevel level) {
        level.sendParticles(Content.BUBBLE.get(), this.getX(), this.getY(0.5), this.getZ(), 30, 0.35, 0.5, 0.35, 0.15);
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(0.5), this.getZ(), 30, 0.4, 0.6, 0.4, 0.4);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isCollapsing();
    }

    @Override
    public void tick() {
        super.tick();
        boolean dry = !this.isInWaterOrBubble();
        if (dry != this.outOfWater) this.adaptTo(dry);
        if (!this.level().isClientSide) {
            this.chooseNavigation();
            if (this.tickCount % HEAL_INTERVAL == 0 && this.isUnderWater() && this.isAlive()) this.heal(1);
        }

        Move move = this.getMove();
        if (move != Move.NONE && this.isAlive()) {
            this.moveTicks++;
            if (this.level() instanceof ServerLevel level) {
                if (this.moveTicks < move.ticks) this.combat.act(move, this.moveTicks);
                else if (move == Move.COLLAPSE) this.vanish(level);
                else {
                    this.setMove(Move.NONE);
                    if (move == Move.DANCE) this.haven.settle(level);
                }
            }
        }
        this.combat.coolDown();
        if (this.level().isClientSide) this.trailBubbles(move);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) this.burst(level);
    }

    /** The ones it always gives off, and more while it casts or falls apart. */
    private void trailBubbles(Move move) {
        ParticleOptions bubble = this.isInWaterOrBubble() ? ParticleTypes.BUBBLE : Content.BUBBLE.get();
        int count = this.isInWaterOrBubble() ? 2 : this.random.nextInt(4) == 0 ? 1 : 0;
        if (move == Move.CAST && this.moveTicks < MageCombat.RELEASE_TICK) count += 3;
        if (move == Move.SPIN) count += 2;
        if (move == Move.DANCE) count++;
        if (move == Move.COLLAPSE) count += this.moveTicks / 12;
        for (int i = 0; i < count; i++) {
            this.level().addParticle(bubble, this.getRandomX(1), this.getRandomY(), this.getRandomZ(1), 0, 0.1, 0);
        }
    }

    // Moving

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new BrineNavigation.Swimming(this, level);
    }

    /** Swims under water. Anywhere else it floats along inside a bubble. */
    private void adaptTo(boolean dry) {
        this.outOfWater = dry;
        if (this.level().isClientSide) return;
        this.moveControl = dry ? new FlyControl(this) : new SwimControl(this);
        if (dry) this.addDeltaMovement(new Vec3(0, 0.1, 0));
    }

    /** Only a path through the air gets it over a ledge, so it looks for one as soon as whoever it is after is out of the water. */
    private void chooseNavigation() {
        LivingEntity leader = this.getTarget() != null ? this.getTarget() : this.allegiance.player();
        boolean floating = this.outOfWater || leader != null && !leader.isInWaterOrBubble();
        if (floating == this.navigation instanceof BrineNavigation.Floating) return;
        this.navigation.stop();
        this.navigation = floating ? new BrineNavigation.Floating(this, this.level()) : new BrineNavigation.Swimming(this, this.level());
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isEffectiveAi() && this.isInWaterOrBubble()) {
            this.moveRelative(this.getSpeed(), input);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void calculateEntityAnimation(boolean includeHeight) {
        super.calculateEntityAnimation(true);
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
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.isGuarding() || this.isCollapsing() || this.allegiance.isAiding() || this.haven.isSettled();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.guardPost != null) tag.put("GuardPost", this.guardPost.save());
        this.haven.save(tag);
        if (this.isCollapsing()) tag.putInt("CollapseTicks", this.moveTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.guardPost = tag.contains("GuardPost") ? GuardPost.load(tag.getCompound("GuardPost")) : null;
        this.haven.load(tag);
        if (tag.contains("CollapseTicks")) {
            this.setMove(Move.COLLAPSE);
            this.moveTicks = tag.getInt("CollapseTicks");
        }
    }

    // Sounds

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.isCollapsing() ? null : Content.BRINE_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.BRINE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.BRINE_DEATH.get();
    }

    // Animations

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 4, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        // Only touches what the loops above leave alone, so it can start and end at any point of them.
        controllers.add(new AnimationController<>(this, "move", 0, state -> {
            if (this.restartAnimation) {
                this.restartAnimation = false;
                state.getController().forceAnimationReset();
            }
            return switch (this.getMove()) {
                case NONE -> PlayState.STOP;
                case CAST -> state.setAndContinue(CAST);
                case SPIN -> state.setAndContinue(SPIN);
                case COLLAPSE -> state.setAndContinue(COLLAPSE);
                case DANCE -> state.setAndContinue(DANCE);
                case MOPE -> state.setAndContinue(MOPE);
            };
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animations;
    }
}

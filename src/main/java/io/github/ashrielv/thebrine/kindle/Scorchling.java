package io.github.ashrielv.thebrine.kindle;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * A little lump of coal that walks about underground. It minds its own business and only hits back. A light, or a bath in lava, which it loves,
 * makes a {@link Kindle} of it.
 */
public class Scorchling extends PathfinderMob {
    /** How long it has been in lava. */
    private static final EntityDataAccessor<Integer> WARMTH = SynchedEntityData.defineId(Scorchling.class, EntityDataSerializers.INT);
    /** Ticks in lava until it burns. */
    public static final int WARM = 100;
    /** Two of them never spawn this close to each other, nor this close to the surface. */
    private static final int SPACING = 48, DEPTH = 10;
    /** How much of it is in the lava when it swims. */
    private static final double SOAKED = 0.24;
    private static final float DAMAGE = 1.5F;

    /** Clients: the same as the number, but smoothly. */
    private float warmth, warmthO;

    public Scorchling(EntityType<? extends Scorchling> type, Level level) {
        super(type, level);
        this.xpReward = 1;
        this.setPathfindingMalus(BlockPathTypes.WATER, -1);
        this.setPathfindingMalus(BlockPathTypes.LAVA, 0);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, DAMAGE).add(Attributes.FOLLOW_RANGE, 12);
    }

    /** On natural stone, well below the surface. */
    public static boolean checkSpawnRules(EntityType<Scorchling> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER) return true;
        return random.nextInt(Config.SCORCHLING_RARITY.get()) == 0 && level.getBlockState(pos.below()).is(BlockTags.BASE_STONE_OVERWORLD) && !level.canSeeSky(pos)
                && pos.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - DEPTH
                && level.getEntitiesOfClass(Scorchling.class, new AABB(pos).inflate(SPACING)).isEmpty();
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return 0.38F;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WARMTH, 0);
    }

    /** How close it is to burning, from 0 to 1. */
    public float warmth(float partialTick) {
        return Mth.lerp(partialTick, this.warmthO, this.warmth);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return !Scorchling.this.isInLava() && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new Paddle());
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.5, false));
        this.goalSelector.addGoal(3, new Bathe());
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1, 0));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** Every now and then it feels like a swim, and runs all the way if there is lava nearby. */
    private final class Bathe extends Goal {
        private static final int WHIM = 400;
        @Nullable
        private BlockPos pool;
        private int tries;

        private Bathe() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (Scorchling.this.isInLava() || Scorchling.this.random.nextInt(reducedTickDelay(WHIM)) != 0) return false;
            this.pool = LavaPools.nearest((ServerLevel) Scorchling.this.level(), Scorchling.this.blockPosition(), state -> state.is(FluidTags.LAVA) && state.isSource());
            return this.pool != null;
        }

        @Override
        public void start() {
            this.tries = 0;
            this.go();
        }

        private void go() {
            Scorchling.this.getNavigation().moveTo(this.pool.getX() + 0.5, this.pool.getY(), this.pool.getZ() + 0.5, 1.4);
        }

        @Override
        public boolean canContinueToUse() {
            return !Scorchling.this.isInLava() && this.tries < 6;
        }

        @Override
        public void tick() {
            if (!Scorchling.this.getNavigation().isDone()) return;
            this.tries++;
            this.go();
        }

        @Override
        public void stop() {
            Scorchling.this.getNavigation().stop();
        }
    }

    /** Once it is in there it does not want to get out again. It paddles in circles. */
    private final class Paddle extends Goal {
        private float around;
        private int side;

        private Paddle() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return Scorchling.this.isInLava();
        }

        @Override
        public void start() {
            Scorchling.this.getNavigation().stop();
            Scorchling.this.setTarget(null);
            this.around = Scorchling.this.getYRot();
            this.side = Scorchling.this.random.nextBoolean() ? 1 : -1;
            Scorchling.this.playSound(Content.SCORCHLING_SPLASH.get(), 0.8F, 1.1F);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.around += this.side * 5;
            Vec3 at = Scorchling.this.position(), way = Vec3.directionFromRotation(0, this.around);
            // Not onto the shore.
            if (!Scorchling.this.level().getFluidState(BlockPos.containing(at.add(way.scale(0.9)))).is(FluidTags.LAVA)) {
                this.around += this.side * 25;
                way = Vec3.directionFromRotation(0, this.around);
                if (!Scorchling.this.level().getFluidState(BlockPos.containing(at.add(way.scale(0.7)))).is(FluidTags.LAVA)) return;
            }
            Scorchling.this.getMoveControl().setWantedPosition(at.x + way.x, at.y, at.z + way.z, 0.7);
        }
    }

    @Override
    public void aiStep() {
        this.updateSwingTime();
        super.aiStep();
    }

    // Fire

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(ItemTags.CREEPER_IGNITERS)) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.CONSUME;
        level.playSound(null, this.getX(), this.getY(), this.getZ(), stack.isDamageableItem() ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRECHARGE_USE, this.getSoundSource(), 1, this.random.nextFloat() * 0.4F + 0.8F);
        if (Kindling.light(level, this, player) == null) return InteractionResult.PASS;
        if (stack.isDamageableItem()) stack.hurtAndBreak(1, player, holder -> holder.broadcastBreakEvent(hand));
        else if (!player.getAbilities().instabuild) stack.shrink(1);
        if (player instanceof ServerPlayer) player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(stack.getItem()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (!this.isAlive()) return;
            int warmth = this.entityData.get(WARMTH), next = this.isInLava() ? warmth + 1 : Math.max(warmth - 2, 0);
            if (next != warmth) this.entityData.set(WARMTH, next);
            if (next >= WARM) Kindling.light(level, this, null);
            else if (this.isInLava() && this.tickCount % 14 == 0) this.playSound(Content.SCORCHLING_SPLASH.get(), 0.4F, 1.2F + this.random.nextFloat() * 0.4F);
            return;
        }
        this.warmthO = this.warmth;
        this.warmth = Mth.approach(this.warmth, this.entityData.get(WARMTH) / (float) WARM, 0.05F);
        if (this.isInLava() && this.random.nextInt(8) == 0) this.level().addParticle(ParticleTypes.LAVA, this.getRandomX(0.7), this.getY(0.6), this.getRandomZ(0.7), 0, 0, 0);
        // Soot, wherever it goes.
        else if (this.walkAnimation.speed() > 0.2F && this.onGround() && this.random.nextInt(12) == 0)
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COAL_BLOCK.defaultBlockState()), this.getRandomX(0.5), this.getY() + 0.1, this.getRandomZ(0.5), 0, 0.03, 0);
        if (this.warmth > 0.25F && this.random.nextFloat() < this.warmth * 0.35F) this.level().addParticle(Kindling.spark(), this.getRandomX(0.6), this.getY(0.8), this.getRandomZ(0.6), 0, 0.03, 0);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isInLava() && this.isControlledByLocalInstance()) Kindling.swim(this, input, SOAKED);
        else super.travel(input);
    }

    @Override
    public boolean isPushedByFluid() {
        return !this.isInLava() && super.isPushedByFluid();
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LavaNavigation(this, level);
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        // There are more important things.
        return !this.isInLava() && super.canAttack(target);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Warmth", this.entityData.get(WARMTH));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(WARMTH, tag.getInt("Warmth"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Content.SCORCHLING_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.SCORCHLING_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.SCORCHLING_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(Content.SCORCHLING_STEP.get(), 0.25F, 1);
    }
}

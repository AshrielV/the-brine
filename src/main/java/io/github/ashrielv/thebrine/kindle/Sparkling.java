package io.github.ashrielv.thebrine.kindle;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.EnumSet;

/**
 * A spark that has come alive in a fire. It runs at players and sets fire to the ground under their feet, and that is the end of it.
 * It likes {@link Scorchling scorchlings} even better: when it gets to one, that catches fire and is a {@link Kindle}.
 */
public class Sparkling extends Monster {
    /** Two of them do not spawn this close to each other, and only if there is somebody around to see it. */
    private static final int SPACING = 24, WITNESS = 64;
    /** How close it has to get, from side to side. */
    private static final double TOUCH = 0.3;

    public Sparkling(EntityType<? extends Sparkling> type, Level level) {
        super(type, level);
        this.xpReward = 1;
        this.setPathfindingMalus(BlockPathTypes.WATER, -1);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 20);
    }

    /** Called whenever a fire block takes its turn, which is every two seconds or so. */
    public static void tryToSpawn(ServerLevel level, BlockPos fire, RandomSource random) {
        if (random.nextInt(Config.SPARKLING_RARITY.get()) != 0 || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        Vec3 at = Vec3.atBottomCenterOf(fire);
        if (!level.hasNearbyAlivePlayer(at.x, at.y, at.z, WITNESS) || !level.getEntitiesOfClass(Sparkling.class, new AABB(fire).inflate(SPACING)).isEmpty()) return;
        spawn(level, at, random);
    }

    private static void spawn(ServerLevel level, Vec3 at, RandomSource random) {
        Sparkling sparkling = Content.SPARKLING.get().create(level);
        if (sparkling == null) return;
        sparkling.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        if (!ForgeEventFactory.checkSpawnPosition(sparkling, level, MobSpawnType.NATURAL)) return;
        Game.finalizeSpawn(sparkling, level, MobSpawnType.NATURAL);
        level.addFreshEntityWithPassengers(sparkling);
        sparkling.sparks(level, 6);
        sparkling.playSound(Content.SPARKLING_AMBIENT.get(), 0.6F, 1.2F);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return 0.12F;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new RunAt());
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1, 0));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Scorchling.class, 10, true, false, other -> true));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, null));
    }

    /** Straight at whoever it is after, as fast as it can. */
    private final class RunAt extends Goal {
        private int nextPath;

        private RunAt() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = Sparkling.this.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.nextPath = 0;
        }

        @Override
        public void stop() {
            Sparkling.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = Sparkling.this.getTarget();
            if (target == null) return;
            Sparkling.this.getLookControl().setLookAt(target, 60, 60);
            if (Sparkling.this.getBoundingBox().inflate(TOUCH, 0.1, TOUCH).intersects(target.getBoundingBox())) {
                Sparkling.this.arrive(target);
                return;
            }
            double distance = Sparkling.this.distanceToSqr(target);
            if (distance < 2.5 && Math.abs(target.getY() - Sparkling.this.getY()) < 0.6) {
                Sparkling.this.getNavigation().stop();
                Sparkling.this.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.45);
            } else if (--this.nextPath <= 0) {
                this.nextPath = distance > 100 ? 10 : 4;
                Sparkling.this.getNavigation().moveTo(target, 1.45);
            }
        }
    }

    /** It is used up by what it does. */
    private void arrive(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (target instanceof Scorchling scorchling) {
            if (Kindling.light(level, scorchling, null) == null) return;
        } else if (!this.setFire(level, target.blockPosition()) && !this.setFire(level, this.blockPosition())) target.setSecondsOnFire(3);
        this.sparks(level, 12);
        this.playSound(Content.SPARKLING_IGNITE.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        this.discard();
    }

    private boolean setFire(ServerLevel level, BlockPos pos) {
        if (!ForgeEventFactory.getMobGriefingEvent(level, this) || !BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) return false;
        return level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
    }

    private void sparks(ServerLevel level, int count) {
        level.sendParticles(Kindling.spark(), this.getX(), this.getY(0.6), this.getZ(), count, 0.12, 0.1, 0.12, 0.03);
    }

    // What it is like

    /** It cannot. */
    @Override
    public void jumpFromGround() {
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LowNavigation(this, level);
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.random.nextInt(this.walkAnimation.speed() > 0.3F ? 9 : 22) == 0)
            this.level().addParticle(Kindling.spark(), this.getRandomX(0.4), this.getY(0.8), this.getRandomZ(0.4), 0, 0.02 + this.random.nextFloat() * 0.015, 0);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(0.5), this.getZ(), 4, 0.05, 0.05, 0.05, 0.01);
    }

    /** A spark leaves nothing that could topple over. */
    @Override
    protected void tickDeath() {
        if (this.level() instanceof ServerLevel && !this.isRemoved()) this.remove(RemovalReason.KILLED);
    }

    // It comes from a fire, so the light does not keep it from anything.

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
    protected SoundEvent getAmbientSound() {
        return Content.SPARKLING_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.SPARKLING_DEATH.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.SPARKLING_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.FIRE_EXTINGUISH;
    }
}

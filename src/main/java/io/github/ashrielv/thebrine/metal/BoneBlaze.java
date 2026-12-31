package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import java.util.Comparator;
import java.util.Optional;
import io.github.ashrielv.thebrine.pet.Bond;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** What is left of a blaze, raised by a tame bronze one: the skull of a skeleton, and charred bones instead of rods. It puffs out one charge of blue fire after the other. */
public class BoneBlaze extends MetalBlaze {
    /** When the charge leaves its mouth, and when it is itself again. */
    public static final int FIRE = 6, PUFF_END = 16;
    /** Ticks from one charge to the next one. */
    private static final int PERIOD = 60;
    private static final double RANGE = 22, NEAR = 6, FAR = 13;
    /** On patrol: how far it sees enemies, and how far from its route it goes after them. */
    private static final double WATCH = 16, LEASH = 20;
    /** The same on a sub-level, where it would fall overboard. It shoots from where it is, and goes back as soon as it is this far off. */
    private static final double WATCH_ABOARD = 12.5, STRAY_ABOARD = 3, BACK = 1;
    private int side = this.random.nextBoolean() ? 1 : -1;
    private MarchGoal march;
    /** The pylon that has raised it, if it is on patrol. */
    @Nullable
    private Patrol patrol;
    private boolean returns;
    /** For how many more ticks it follows somebody, or 0 if it is not there for that. */
    private int escort;
    /** The aura that it cannot be without, or null if it does not need any. */
    @Nullable
    private SoulAura aura;
    /** Where it was a tick ago, and where that is on the sub-level. */
    @Nullable
    private Vec3 wake, wakeAboard;

    public BoneBlaze(EntityType<? extends BoneBlaze> type, Level level) {
        super(type, level, Metal.BRONZE);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Blaze.createAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 32);
    }

    /** There is nothing left in there that could freeze. That it does not turn cold by itself is up to minecraft:freeze_immune_entity_types. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FREEZING) || source.getDirectEntity() instanceof Snowball || super.isInvulnerableTo(source);
    }

    // On patrol

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, this.march = new MarchGoal(this));
    }

    /** @param along where on the route it begins */
    void join(Patrol patrol, double along) {
        this.patrol = patrol;
        this.march.start(along);
    }

    @Nullable
    Patrol patrol() {
        return this.patrol;
    }

    // As the companion of somebody

    /** Comes out of the ground there for this player, and falls to pieces after so many ticks. */
    @Nullable
    static BoneBlaze raise(ServerLevel level, Player player, Vec3 at, int ticks) {
        BoneBlaze mob = Content.BONE_BLAZE.get().create(level);
        if (mob == null) return null;
        mob.moveTo(at.x, at.y, at.z, player.getYRot(), 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        mob.setData(Content.BOND, new Bond(player.getUUID(), Bond.Order.FOLLOW, mob.blockPosition(), 0, Optional.empty()));
        mob.escort = ticks;
        Raised.begin(level, mob);
        return level.addFreshEntity(mob) ? mob : null;
    }

    /** Whether it has come out of an aura for this player. */
    boolean follows(Player player) {
        Bond bond = Bond.of(this);
        return this.escort > 0 && bond != null && bond.owner().equals(player.getUUID());
    }

    void stayFor(int ticks) {
        this.escort = Math.max(this.escort, ticks);
    }

    void holdBy(SoulAura aura) {
        this.aura = aura;
    }

    boolean isHeld() {
        return this.aura != null;
    }

    int escort() {
        return this.escort;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.escort > 0 && --this.escort == 0 || this.aura != null && !this.aura.holds(level)) {
            Raised.crumble(this);
            return;
        }
        if (this.patrol == null) return;
        if (!this.patrol.commands(this)) {
            Raised.crumble(this);
            return;
        }
        this.sail(level);
        if (this.isNoAi()) return;
        LivingEntity target = this.getTarget();
        boolean aboard = this.patrol.isAboard(level);
        if (aboard) {
            double strays = this.patrol.spot(level, this.patrol.nearest(level, this.position())).distanceTo(this.position());
            this.returns = strays > (this.returns ? BACK : STRAY_ABOARD);
            if (this.returns) {
                if (target != null) this.setTarget(null);
                return;
            }
        }
        double watch = aboard ? WATCH_ABOARD : WATCH;
        if (aboard && target != null && this.distanceTo(target) > watch) this.setTarget(target = null);
        if (this.tickCount % 10 != 0) return;
        if (target != null && !this.isNearRoute(level, target)) this.setTarget(target = null);
        if (target != null && target.isAlive()) return;
        this.setTarget(level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(watch), other -> this.distanceTo(other) < watch && BronzeFlicker.isEnemy(this, other) && this.isNearRoute(level, other) && this.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
    }

    /** Whoever is further away than that cannot lure it away, no matter how close they are to it. */
    private boolean isNearRoute(ServerLevel level, LivingEntity other) {
        return this.patrol.spot(level, this.patrol.nearest(level, other.position())).distanceTo(other.position()) <= LEASH;
    }

    /** It floats, so nothing takes it along when the sub-level below it moves. */
    private void sail(ServerLevel level) {
        if (this.wake != null) {
            Vec3 drift = this.patrol.ashore(level, this.wakeAboard).subtract(this.wake);
            if (drift.lengthSqr() > 1.0E-7 && drift.lengthSqr() < 16) this.setPos(this.position().add(drift));
        }
        this.wake = this.patrol.isAboard(level) ? this.position() : null;
        this.wakeAboard = this.wake == null ? null : this.patrol.aboard(level, this.wake);
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        // Two that both want to be above the other one would never stop rising.
        this.hover().setAltitude(target.getY() + (target instanceof Blaze ? 0 : 0.8));
        if (this.isReady() && sees && distance < RANGE) this.moves.start(Move.PUFF);
        if (this.random.nextInt(90) == 0) this.side = -this.side;
        Footwork.hold(this, target, distance, sees, NEAR, FAR, 0.8, this.side * 0.6);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move != Move.PUFF) return;
        LivingEntity target = this.getTarget();
        if (ticks == FIRE && target != null) {
            Vec3 look = Combat.center(target).subtract(this.getEyePosition()).normalize(), from = this.getEyePosition().add(look.scale(0.5));
            Vec3 aim = Combat.center(target).add(target.getKnownMovement().multiply(1, 0, 1).scale(from.distanceTo(Combat.center(target)) / SoulCharge.PACE * 0.5)).subtract(from);
            level.addFreshEntity(new SoulCharge(this, from, aim.normalize()));
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, from.x, from.y, from.z, 6, 0.05, 0.05, 0.05, 0.05);
            this.playSound(Content.BONE_PUFF.get(), 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
            this.jolt();
        }
        if (ticks >= PUFF_END) this.rest(PERIOD - PUFF_END);
    }

    // Looks and sounds

    /** No fire and no smoke, but see below. */
    @Override
    public boolean smolders() {
        return false;
    }

    @Override
    protected void show() {
        if (Raised.height(this, 1) < 1 || this.isInWater()) return;
        if (this.random.nextInt(5) == 0) this.level().addParticle(ParticleTypes.SOUL, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.04, 0);
        if (this.random.nextInt(9) == 0) this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.015, 0);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Content.BONE_RASP.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Content.BONE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Content.BONE_CRUMBLE.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.9F + this.random.nextFloat() * 0.2F;
    }
}

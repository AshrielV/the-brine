package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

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

    @Override
    protected void serverTick(ServerLevel level) {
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
        if (target != null && this.patrol.spot(level, this.patrol.nearest(level, target.position())).distanceTo(target.position()) > LEASH) this.setTarget(target = null);
        if (target != null && target.isAlive()) return;
        this.setTarget(level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(watch), other -> this.distanceTo(other) < watch && BronzeFlicker.isEnemy(this, other) && this.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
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
        this.hover().setAltitude(target.getY() + 0.8);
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

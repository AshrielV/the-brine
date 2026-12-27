package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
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
    private int side = this.random.nextBoolean() ? 1 : -1;

    public BoneBlaze(EntityType<? extends BoneBlaze> type, Level level) {
        super(type, level, Metal.BRONZE);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Blaze.createAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 32);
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
            Vec3 aim = Combat.center(target).add(Game.movement(target).multiply(1, 0, 1).scale(from.distanceTo(Combat.center(target)) / SoulCharge.PACE * 0.5)).subtract(from);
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

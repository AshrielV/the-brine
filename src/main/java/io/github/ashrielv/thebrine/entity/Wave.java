/*
 * Ported from WaveEntity of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: it belongs to the Brine and spares whoever the Brine spares, and it comes in one size.
 */
package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Rolls straight ahead, over steps, and breaks on the first thing it hits or when it runs out. */
public class Wave extends Projectile {
    private static final EntityDataAccessor<Boolean> BREAKING = SynchedEntityData.defineId(Wave.class, EntityDataSerializers.BOOLEAN);
    private static final int BREAK_TICKS = 10;

    private int lifespan = 10;
    private int breakTicks, lastBreakTicks;

    public Wave(EntityType<? extends Wave> type, Level level) {
        super(type, level);
    }

    Wave(Brine owner, int lifespan) {
        this(Content.WAVE.get(), owner.level());
        this.setOwner(owner);
        this.lifespan = lifespan;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BREAKING, false);
    }

    /** From 0 for a rolling wave to 1 for one that has collapsed. */
    public float getBreakProgress(float partialTick) {
        return Mth.lerp(partialTick, this.lastBreakTicks, this.breakTicks) / BREAK_TICKS;
    }

    @Override
    public float maxUpStep() {
        return 2;
    }

    @Override
    public void tick() {
        super.tick();
        this.lastBreakTicks = this.breakTicks;
        if (this.entityData.get(BREAKING) && ++this.breakTicks >= BREAK_TICKS) {
            this.discard();
            return;
        }
        if (this.level().isClientSide) this.spray();
        else this.sweep();

        float ramp = Math.min(this.tickCount / 10F, 1);
        Vec3 push = new Vec3(0, 0, ramp * ramp * 0.2).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        double fall = this.isInWaterOrBubble() ? 0 : 0.04;
        Vec3 movement = this.getDeltaMovement().add(0, -fall, 0).scale(0.9).add(push);
        this.move(MoverType.SELF, movement);
        this.setDeltaMovement(movement.multiply(0.99, 0.98, 0.99));
        if (!this.level().isClientSide && (this.tickCount > this.lifespan || this.tickCount > 10 && this.getDeltaMovement().horizontalDistance() < 0.04)) {
            this.entityData.set(BREAKING, true);
        }
    }

    private void sweep() {
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        DamageSource source = this.damageSources().mobProjectile(this, owner);
        float strength = this.getBreakProgress(1) * 2 + 2;
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.5))) {
            if (entity == owner || owner instanceof Brine brine && brine.spares(entity)) continue;
            entity.hurt(source, strength + 1);
            entity.knockback(0.1 + 0.5 * strength, Mth.sin(this.getYRot() * Mth.DEG_TO_RAD), -Mth.cos(this.getYRot() * Mth.DEG_TO_RAD));
            this.entityData.set(BREAKING, true);
        }
    }

    private void spray() {
        ParticleOptions drops = this.isInWaterOrBubble() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH;
        for (int i = 0; i <= 4; i++) {
            float across = i / 4F - 0.5F + (this.random.nextFloat() - 0.5F) * 0.2F;
            this.spray(Content.FOAM.get(), across * 1.2F, 1.2F);
            this.spray(drops, across * 1.4F, -0.2F);
        }
    }

    private void spray(ParticleOptions particle, float across, float ahead) {
        Vec3 offset = new Vec3(across, 0.2 + this.random.nextFloat() * 0.2, ahead).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        Vec3 pos = this.position().add(offset);
        this.level().addParticle(particle, pos.x, pos.y, pos.z, this.getDeltaMovement().x, 0.1, this.getDeltaMovement().z);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Lifespan", this.lifespan);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.lifespan = tag.getInt("Lifespan");
    }
}

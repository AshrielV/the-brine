/*
 * Ported from WaterBoltEntity of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: it belongs to the Brine and spares whoever the Brine spares, it does not put creatures that
 * live in water into a bubble, and it has no ricochet.
 */
package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A blob of water that bends toward its target and bursts. Half of them trap what they hit in a bubble. */
public class WaterBolt extends Projectile {
    private static final EntityDataAccessor<Boolean> BUBBLING = SynchedEntityData.defineId(WaterBolt.class, EntityDataSerializers.BOOLEAN);
    private static final int TRAIL = 16;
    private static final float DAMAGE = 3;
    private static final int BUBBLE_TICKS = 200;

    private final Vec3[] trail = new Vec3[TRAIL];
    private int trailPointer = -1;
    private int wooshIn;
    private int dieIn = -1;
    @Nullable
    private UUID target;

    public WaterBolt(EntityType<? extends WaterBolt> type, Level level) {
        super(type, level);
    }

    WaterBolt(Brine shooter, LivingEntity target) {
        this(Content.WATER_BOLT.get(), shooter.level());
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        this.setOwner(shooter);
        this.target = target.getUUID();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BUBBLING, false);
    }

    public boolean isBubbling() {
        return this.entityData.get(BUBBLING);
    }

    void setBubbling(boolean bubbling) {
        this.entityData.set(BUBBLING, bubbling);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            Entity target = this.target == null ? null : level.getEntity(this.target);
            if (target != null && this.tickCount > 3 && this.tickCount < 20 && this.dieIn == -1 && this.distanceTo(target) > 1.5F) {
                Vec3 toTarget = target.position().add(0, 0.85 * target.getBbHeight(), 0).subtract(this.position()).normalize();
                this.addDeltaMovement(toTarget.scale(0.3));
            }
        } else {
            boolean bubbles = this.isInWaterOrBubble();
            for (int i = 0; i < 3 + this.random.nextInt(2); i++) {
                this.level().addParticle(bubbles ? ParticleTypes.BUBBLE_COLUMN_UP : this.isBubbling() ? Content.BUBBLE.get() : ParticleTypes.FALLING_WATER,
                        this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, -0.1, 0);
            }
        }
        if (this.wooshIn-- <= 0) {
            this.wooshIn = 30 + this.random.nextInt(30);
            this.playSound(Content.WATER_BOLT_WOOSH.get());
        }

        this.updateRotation();
        if (this.level().getBlockStates(this.getBoundingBox()).noneMatch(BlockBehaviour.BlockStateBase::isAir) && !this.isInWaterOrBubble()) {
            this.discard();
            return;
        }
        Vec3 movement = this.getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        this.setPos(this.position().add(movement));
        this.setDeltaMovement(movement.scale(0.9).add(0, -0.07, 0));
        this.growTrail();
        if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) this.hitTargetOrDeflectSelf(hit);

        if (this.dieIn > 0 && --this.dieIn == 0) {
            if (this.level() instanceof ServerLevel level) {
                level.sendParticles(Content.BUBBLE.get(), this.getX(), this.getY(0.5), this.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
                level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY(0.5), this.getZ(), 20, 0.4, 0.3, 0.4, 0.2);
            }
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !this.ownedBy(entity) && !(this.getOwner() instanceof Brine brine && brine.spares(entity));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.tickCount > 2) this.splash();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        this.splash();
    }

    /** It keeps going for a moment after the first hit, and hurts everything it still touches. */
    private void splash() {
        if (this.dieIn == -1) {
            this.dieIn = 5;
            this.playSound(Content.WATER_BOLT_HIT.get());
        }
        if (this.level().isClientSide) return;
        DamageSource source = this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2))) {
            if (this.ownedBy(entity) || this.getOwner() instanceof Brine brine && brine.spares(entity)) continue;
            if (entity.hurt(source, DAMAGE) && this.isBubbling() && !entity.canBreatheUnderwater() && !entity.isInWaterOrBubble()) {
                entity.addEffect(new MobEffectInstance(Content.bubbled(), BUBBLE_TICKS));
            }
        }
    }

    private void growTrail() {
        Vec3 now = this.position().add(0, this.getBbHeight() / 2, 0);
        if (this.trailPointer == -1) java.util.Arrays.fill(this.trail, now);
        this.trailPointer = (this.trailPointer + 1) % TRAIL;
        this.trail[this.trailPointer] = now;
    }

    public boolean hasTrail() {
        return this.trailPointer != -1;
    }

    public Vec3 getTrailPosition(int ticksAgo, float partialTick) {
        Vec3 to = this.trail[Math.floorMod(this.trailPointer - ticksAgo, TRAIL)];
        Vec3 from = this.trail[Math.floorMod(this.trailPointer - ticksAgo - 1, TRAIL)];
        return from.lerp(to, partialTick);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Bubbling", this.isBubbling());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setBubbling(tag.getBoolean("Bubbling"));
    }
}

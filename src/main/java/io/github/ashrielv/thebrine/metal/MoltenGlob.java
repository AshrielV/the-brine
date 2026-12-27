package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** An oversized drop of molten metal. It sticks to whoever it hits and slows them down, and sets the ground on fire. */
public class MoltenGlob extends Projectile {
    private static final EntityDataAccessor<Integer> METAL = SynchedEntityData.defineId(MoltenGlob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(MoltenGlob.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HEAVY = SynchedEntityData.defineId(MoltenGlob.class, EntityDataSerializers.BOOLEAN);
    private static final double GRAVITY = 0.035;
    private static final int LIFE = 160;

    private float damage = 4;

    public MoltenGlob(EntityType<? extends MoltenGlob> type, Level level) {
        super(type, level);
    }

    /** One that flies straight. */
    <T extends Mob & MetalMob> MoltenGlob(T owner, Vec3 from, Vec3 movement, float size, float damage) {
        this(Content.MOLTEN_GLOB.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        this.damage = damage;
        this.entityData.set(METAL, owner.metal().ordinal());
        this.entityData.set(SIZE, size);
        this.setDeltaMovement(movement);
    }

    /** One that is lobbed in a slow, high arc and comes down at that point. */
    <T extends Mob & MetalMob> MoltenGlob(T owner, Vec3 from, Vec3 to) {
        this(owner, from, Vec3.ZERO, 1, 4);
        this.entityData.set(HEAVY, true);
        Vec3 way = to.subtract(from);
        double ticks = Mth.clamp(way.horizontalDistance() / 0.38, 18, 46);
        this.setDeltaMovement(way.x / ticks, way.y / ticks + GRAVITY * (ticks - 1) / 2, way.z / ticks);
    }

    /** One of another metal than that of the mob. */
    MoltenGlob of(Metal metal) {
        this.entityData.set(METAL, metal.ordinal());
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(METAL, 0);
        builder.define(SIZE, 1F);
        builder.define(HEAVY, false);
    }

    public Metal metal() {
        return Metal.values()[this.entityData.get(METAL)];
    }

    /** How big it is, where 1 is the usual size. */
    public float size() {
        return this.entityData.get(SIZE);
    }

    @Override
    public void tick() {
        super.tick();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) this.hitTargetOrDeflectSelf(hit);
        Vec3 movement = this.getDeltaMovement();
        if (this.level().isClientSide) {
            for (int i = 0; i < 2; i++) {
                this.level().addParticle(Glint.flame(this.metal(), 1.2F * this.size()), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0.01, 0);
            }
            if (this.random.nextInt(3) == 0) this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.4), this.getRandomY(), this.getRandomZ(0.4), 0, 0.02, 0);
        } else if (this.tickCount > LIFE) this.discard();
        this.setPos(this.position().add(movement));
        if (this.entityData.get(HEAVY)) this.setDeltaMovement(this.getDeltaMovement().add(0, -GRAVITY, 0));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        if (hit.getEntity() instanceof LivingEntity victim && Combat.scorch(victim, this, owner, this.damage, 5) && this.metal() == Metal.LEAD) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2), owner);
        }
        this.splash(level);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
        Combat.light(level, this.getOwner(), pos);
        for (Direction side : Direction.Plane.HORIZONTAL) if (this.random.nextInt(3) != 0) Combat.light(level, this.getOwner(), pos.relative(side));
        this.splash(level);
    }

    private void splash(ServerLevel level) {
        double y = this.getY(0.5);
        level.sendParticles(Glint.flame(this.metal(), 1.6F * this.size()), this.getX(), y, this.getZ(), 26, 0.3, 0.2, 0.3, 0.1);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), y, this.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
        this.playSound(Content.LEAD_SPLASH.get(), 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Metal", this.metal().getSerializedName());
        tag.putFloat("Size", this.size());
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Heavy", this.entityData.get(HEAVY));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(METAL, Metal.CODEC.byName(tag.getString("Metal"), Metal.LEAD).ordinal());
        if (tag.contains("Size")) this.entityData.set(SIZE, tag.getFloat("Size"));
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        this.entityData.set(HEAVY, tag.getBoolean("Heavy"));
    }
}

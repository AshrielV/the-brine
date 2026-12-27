package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A blue flash that turns green while it grows as a cube, through walls and everything. Whoever its sides pass over gets shaken, pushed away
 * a little, and more radiation than is good for them. It does not care whose friend they are.
 */
public class RadiationWave extends Entity {
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(RadiationWave.class, EntityDataSerializers.FLOAT);
    /** Ticks until it is as large as it gets, and until nothing is left of it. */
    public static final int GROWN = 14, GONE = 24;
    private static final double PUSH = 0.27;
    /** What a client does when one of them grows. */
    public static Consumer<RadiationWave> watcher = wave -> {
    };

    private final Set<LivingEntity> reached = new HashSet<>();
    @Nullable
    private LivingEntity source;
    private float damage;

    public RadiationWave(EntityType<? extends RadiationWave> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    /** @param size how far its sides get, in blocks */
    RadiationWave(LivingEntity source, Vec3 at, float size, float damage) {
        this(Content.RADIATION_WAVE.get(), source.level());
        this.source = source;
        this.damage = damage;
        this.entityData.set(SIZE, size);
        this.setPos(at);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(SIZE, 10F);
    }

    public float size() {
        return this.entityData.get(SIZE);
    }

    /** How far its sides are from the middle at this age. */
    public float extent(float age) {
        float left = 1 - Mth.clamp(age / GROWN, 0, 1);
        return this.size() * (1 - left * left);
    }

    public AABB cube(float age) {
        return new AABB(this.position(), this.position()).inflate(this.extent(age));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            watcher.accept(this);
            return;
        }
        if (this.tickCount <= GROWN) for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.cube(this.tickCount))) if (this.reached.add(victim)) this.reach(level, victim);
        if (this.tickCount >= GONE) this.discard();
    }

    private void reach(ServerLevel level, LivingEntity victim) {
        float exposure = victim == this.source || Radiation.isOutOfReach(victim) ? 0 : Radiation.exposure(victim);
        if (exposure <= 0) return;
        victim.hurt(this.damageBy(victim), this.damage * exposure);
        if (!victim.isAlive()) return;
        Radiation.contaminate(level, victim, 1, 400, 0.35F);
        victim.knockback(PUSH * exposure, this.getX() - victim.getX(), this.getZ() - victim.getZ());
        victim.hurtMarked = true;
    }

    /** Nobody is to blame when it hits a friend, or the other pets of its owner would go for its source. */
    private DamageSource damageBy(LivingEntity victim) {
        return this.source == null || Bond.protects(this.source, victim)
                ? new DamageSource(this.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(Content.RADIATION), this.position())
                : Game.source(this.level(), Content.RADIATION, this, this.source);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}

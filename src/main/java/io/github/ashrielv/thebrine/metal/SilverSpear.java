package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;

/** Long and fast. It takes away a part of all the health that somebody can have, no matter how much of that is left. For bosses that part is a small one. */
public class SilverSpear extends SilverSpike {
    private static final String SHARE = "SpearShare", BOSS_SHARE = "SpearBossShare", LEAST = "SpearLeast";
    static final double SPEED = 2.6;

    private static final EntityDataAccessor<Integer> MIGHT = SynchedEntityData.defineId(SilverSpear.class, EntityDataSerializers.INT);

    private float share, bossShare, least;

    public SilverSpear(EntityType<? extends SilverSpear> type, Level level) {
        super(type, level);
    }

    /**
     * @param least the damage that bosses take in any case
     * @param might how many of them it is worth: each one after the first adds half as much damage as the one before it
     */
    SilverSpear(SilverBlaze owner, Vec3 from, Vec3 direction, float share, float bossShare, float least, int might) {
        super(Content.SILVER_SPEAR.get(), owner, from, direction, SPEED);
        // One, and a half, and a quarter, and so on, which never gets to two.
        float strength = (float) (2 - Math.pow(0.5, might - 1));
        this.share = share * strength;
        this.bossShare = bossShare * strength;
        this.least = least * strength;
        this.entityData.set(MIGHT, might);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MIGHT, 1);
    }

    @Override
    public float bulk() {
        return (float) PrismPower.bulk(this.entityData.get(MIGHT));
    }

    @Override
    protected int life() {
        return super.life() * this.entityData.get(MIGHT);
    }

    @Override
    protected float damage(Entity victim) {
        if (!(victim instanceof LivingEntity living)) return this.least;
        return victim.getType().is(Tags.EntityTypes.BOSSES) ? Math.max(living.getMaxHealth() * this.bossShare, this.least) : living.getMaxHealth() * this.share;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat(SHARE, this.share);
        tag.putFloat(BOSS_SHARE, this.bossShare);
        tag.putFloat(LEAST, this.least);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.share = tag.getFloat(SHARE);
        this.bossShare = tag.getFloat(BOSS_SHARE);
        this.least = tag.getFloat(LEAST);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }
}

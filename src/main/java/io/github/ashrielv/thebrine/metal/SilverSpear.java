package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Long and fast. It takes away a part of the health that somebody still has. Bosses only lose a small part of all that they can have. */
public class SilverSpear extends SilverSpike {
    private static final String SHARE = "SpearShare", BOSS_SHARE = "SpearBossShare", LEAST = "SpearLeast";
    private static final double SPEED = 2.6;

    private float share, bossShare, least;

    public SilverSpear(EntityType<? extends SilverSpear> type, Level level) {
        super(type, level);
    }

    /** @param least the damage that bosses take in any case */
    SilverSpear(SilverBlaze owner, Vec3 from, Vec3 direction, float share, float bossShare, float least) {
        super(Content.SILVER_SPEAR.get(), owner, from, direction, SPEED);
        this.share = share;
        this.bossShare = bossShare;
        this.least = least;
    }

    @Override
    protected float damage(Entity victim) {
        if (!(victim instanceof LivingEntity living)) return this.least;
        // Somebody who is nearly dead still feels it.
        return victim.getType().is(Tags.EntityTypes.BOSSES) ? Math.max(living.getMaxHealth() * this.bossShare, this.least) : Math.max(living.getHealth() * this.share, 1);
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

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.nbt.CompoundTag;
import io.github.ashrielv.thebrine.Content;

/** The fire charge of an ordinary blaze in a pylon. It is the one of the game in every way, only that it passes by those whom the blaze must not hurt. Clients, and worlds that have been saved, know it as that, unless it is a larger one. */
public class PylonCharge extends SmallFireball {
    /** How fast they begin, and how much of that is left after each tick. */
    private static final double PUSH = 0.1, KEPT = 0.95;

    private static final float DAMAGE = 5;
    private static final int BURNS = 5;
    private static final String MIGHT = "Might";
    /** Only those of our own kind may ever have anything else in there. */
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(PylonCharge.class, EntityDataSerializers.INT);

    public PylonCharge(EntityType<? extends SmallFireball> type, Level level) {
        super(type, level);
    }

    /** @param might how many of them it is worth */
    PylonCharge(Blaze owner, Vec3 from, Vec3 direction, int might) {
        this(might > 1 ? Content.PYLON_CHARGE.get() : EntityType.SMALL_FIREBALL, owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        if (might > 1) this.entityData.set(SIZE, might);
        this.setRot(owner.getYRot(), owner.getXRot());
        this.setPos(from);
        this.setDeltaMovement(direction.normalize().scale(this.accelerationPower));
        this.hasImpulse = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1);
    }

    /** Ours are fireproof, but they burn like the others. */
    @Override
    public boolean displayFireAnimation() {
        return true;
    }

    /** How much larger than usual it is. */
    private float bulk() {
        return (float) PrismPower.bulk(this.entityData.get(SIZE));
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(this.bulk());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (SIZE.equals(data)) this.refreshDimensions();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        int might = this.entityData.get(SIZE);
        if (might <= 1) {
            super.onHitEntity(hit);
            return;
        }
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity victim = hit.getEntity();
        int before = victim.getRemainingFireTicks();
        victim.igniteForSeconds(BURNS);
        DamageSource source = this.damageSources().fireball(this, this.getOwner());
        if (victim.hurt(source, DAMAGE * might)) EnchantmentHelper.doPostAttackEffects(level, victim, source);
        else victim.setRemainingFireTicks(before);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(MIGHT, this.entityData.get(SIZE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(SIZE, Math.max(tag.getInt(MIGHT), 1));
    }

    /** Ticks that one of them needs for so many blocks. */
    static double flight(double distance) {
        double speed = PUSH;
        int ticks = 0;
        while (distance > 0 && ticks < 200) {
            distance -= speed;
            speed = (speed + PUSH) * KEPT;
            ticks++;
        }
        return ticks;
    }

    @Override
    public void tick() {
        // The game gets lost if there is a sub-level behind whoever it is about to hit.
        if ((SubLevels.isLoaded() || this.bulk() > 1) && !this.level().isClientSide) {
            HitResult hit = SubLevels.getHitResultOnMoveVector(this, this::canHitEntity, this.bulk());
            if (hit instanceof EntityHitResult && !EventHooks.onProjectileImpact(this, hit)) this.hitTargetOrDeflectSelf(hit);
            if (this.isRemoved()) return;
        }
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }
}

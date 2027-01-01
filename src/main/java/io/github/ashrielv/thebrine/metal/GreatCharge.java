package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import io.github.ashrielv.thebrine.Content;

/** The fireball of a ghast, thrown by an ordinary blaze in a prism. It flies past those whom the blaze must not hurt, and its explosion does nothing to them either. Clients, and worlds that have been saved, know it as that of a ghast, unless it is a larger one. */
public class GreatCharge extends Fireball {
    /** Both of them as for a ghast. */
    private static final int POWER = 1;
    private static final float DAMAGE = 6;
    private static final String MIGHT = "Might";
    /** Only those of our own kind may ever have anything else in there. */
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(GreatCharge.class, EntityDataSerializers.INT);

    public GreatCharge(EntityType<? extends Fireball> type, Level level) {
        super(type, level);
    }

    /** @param might how many of them it is worth */
    GreatCharge(Blaze owner, Vec3 from, Vec3 direction, int might) {
        super(might > 1 ? Content.GREAT_CHARGE.get() : EntityType.FIREBALL, owner, direction, owner.level());
        Bond.lend(owner, this);
        if (might > 1) this.entityData.set(SIZE, might);
        this.setPos(from);
    }

    /** How strong the explosion of one is that is worth so many. */
    static float power(int might) {
        return (float) (POWER * PrismPower.bulk(might));
    }

    private int might() {
        return this.entityData.get(SIZE);
    }

    /** Ours are fireproof, but they burn like the others. */
    @Override
    public boolean displayFireAnimation() {
        return true;
    }

    /** How much larger than usual it is. */
    private float bulk() {
        return (float) PrismPower.bulk(this.might());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1);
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
    public void tick() {
        // As with the small ones, see PylonCharge.
        if ((SubLevels.isLoaded() || this.might() > 1) && !this.level().isClientSide) {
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

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        DamageSource source = this.damageSources().fireball(this, this.getOwner());
        hit.getEntity().hurt(source, DAMAGE * this.might());
        EnchantmentHelper.doPostAttackEffects(level, hit.getEntity(), source);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level().isClientSide) return;
        // Where it touches that. It is still a step away, and that would be too far for most blocks.
        Vec3 at = this.position();
        if (hit instanceof BlockHitResult block) {
            Vec3 there = SubLevels.outside(this.level(), block.getBlockPos(), block.getLocation());
            at = there.subtract(this.getDeltaMovement().normalize().scale(0.2));
        }
        this.level().explode(this, null, new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return !Combat.sparesFrom(GreatCharge.this, entity) && super.shouldDamageEntity(explosion, entity);
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return Combat.sparesFrom(GreatCharge.this, entity) ? 0 : super.getKnockbackMultiplier(entity);
            }
        }, at, power(this.might()), EventHooks.canEntityGrief(this.level(), this.getOwner()), Level.ExplosionInteraction.MOB);
        this.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("ExplosionPower", (byte) power(this.might()));
        tag.putInt(MIGHT, this.might());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(SIZE, Math.max(tag.getInt(MIGHT), 1));
    }
}

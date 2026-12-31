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

/** The fireball of a ghast, thrown by an ordinary blaze in a prism. It flies past those whom the blaze must not hurt, and its explosion does nothing to them either. Clients, and worlds that have been saved, know it as that of a ghast. */
final class GreatCharge extends Fireball {
    /** Both of them as for a ghast. */
    static final int POWER = 1;
    private static final float DAMAGE = 6;

    GreatCharge(Blaze owner, Vec3 from, Vec3 direction) {
        super(EntityType.FIREBALL, owner, direction, owner.level());
        Bond.lend(owner, this);
        this.setPos(from);
    }

    @Override
    public void tick() {
        // As with the small ones, see PylonCharge.
        if (SubLevels.isLoaded() && !this.level().isClientSide) {
            HitResult hit = SubLevels.getHitResultOnMoveVector(this, this::canHitEntity);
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
        hit.getEntity().hurt(source, DAMAGE);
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
        }, at, POWER, EventHooks.canEntityGrief(this.level(), this.getOwner()), Level.ExplosionInteraction.MOB);
        this.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("ExplosionPower", (byte) POWER);
    }
}

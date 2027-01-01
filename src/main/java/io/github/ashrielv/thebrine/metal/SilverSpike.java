package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

/** Takes a tenth of the health that its victim has at best, however much that is. Only bosses get off lightly. */
public class SilverSpike extends Projectile {
    private static final double SPEED = 1.5;
    private static final float SHARE = 0.1F;
    private static final int LIFE = 60;

    private float bossDamage = SilverFlicker.BOSS_DAMAGE, share = SHARE;

    public SilverSpike(EntityType<? extends SilverSpike> type, Level level) {
        super(type, level);
    }

    SilverSpike(Mob owner, Vec3 from, Vec3 direction, float bossDamage) {
        this(Content.SILVER_SPIKE.get(), owner, from, direction, SPEED);
        this.bossDamage = bossDamage;
    }

    protected SilverSpike(EntityType<? extends SilverSpike> type, Mob owner, Vec3 from, Vec3 direction, double speed) {
        this(type, owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        this.setDeltaMovement(direction.normalize().scale(speed));
        this.point();
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    /** Makes it do only this part of the damage. */
    SilverSpike weaken(float strength) {
        this.bossDamage *= strength;
        this.share *= strength;
        return this;
    }

    /** How many ticks it needs for so many blocks. */
    static double flight(double distance) {
        return distance / SPEED;
    }

    /** The direction to where the target will be. */
    static Vec3 lead(Vec3 from, LivingEntity target) {
        Vec3 at = Combat.center(target);
        double ticks = Math.min(at.distanceTo(from) / SPEED, 12);
        return at.add(target.getKnownMovement().multiply(ticks, 0, ticks)).subtract(from).normalize();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    /** How much larger than usual it is. */
    public float bulk() {
        return 1;
    }

    /** For how many ticks it flies if it does not hit anything. */
    protected int life() {
        return LIFE;
    }

    private void point() {
        Vec3 movement = this.getDeltaMovement();
        this.setYRot((float) (Math.atan2(movement.x, movement.z) * 180 / Math.PI));
        this.setXRot((float) (Math.atan2(movement.y, movement.horizontalDistance()) * 180 / Math.PI));
    }

    @Override
    public void tick() {
        super.tick();
        this.point();
        HitResult hit = SubLevels.getHitResultOnMoveVector(this, this::canHitEntity, this.bulk());
        if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) this.hitTargetOrDeflectSelf(hit);
        Vec3 movement = this.getDeltaMovement();
        if (this.level().isClientSide) {
            for (int i = 0; i < 8; i++) {
                Vec3 at = this.position().add(movement.scale(i / 8.0));
                this.level().addParticle(Glint.glow(Metal.SILVER, 0.6F), at.x, at.y + this.getBbHeight() / 2, at.z, movement.x * 0.02, movement.y * 0.02, movement.z * 0.02);
            }
        } else if (this.tickCount > this.life()) this.discard();
        this.setPos(this.position().add(movement));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity victim = hit.getEntity();
        victim.hurt(this.damageSources().source(Content.SILVER, this, this.getOwner()), this.damage(victim));
        this.shatter(level, hit.getLocation());
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (this.level() instanceof ServerLevel level) this.shatter(level, SubLevels.real(level, hit).getLocation());
    }

    protected float damage(Entity victim) {
        return victim.getType().is(Tags.EntityTypes.BOSSES) ? this.bossDamage : victim instanceof LivingEntity living ? living.getMaxHealth() * this.share : 1;
    }

    private void shatter(ServerLevel level, Vec3 at) {
        level.sendParticles(Glint.glow(Metal.SILVER, 0.7F), at.x, at.y, at.z, 14, 0.05, 0.05, 0.05, 0.14);
        this.playSound(Content.SILVER_HIT.get(), 0.9F, 0.9F + this.random.nextFloat() * 0.3F);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("BossDamage", this.bossDamage);
        tag.putFloat("Share", this.share);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossDamage")) this.bossDamage = tag.getFloat("BossDamage");
        if (tag.contains("Share")) this.share = tag.getFloat("Share");
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }
}

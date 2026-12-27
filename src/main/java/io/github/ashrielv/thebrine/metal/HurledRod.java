package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

/** A red-hot lead rod. It sweeps whoever it hits off their feet, and if there is a wall behind them it nails them to that. */
public class HurledRod extends Projectile {
    private static final double SPEED = 1.9;
    private static final float DAMAGE = 6, WALL_DAMAGE = 3;
    /** How hard it throws people, in blocks per tick, and for how long it carries them along. */
    private static final double FORCE = 2.1;
    private static final int CARRY = 14, PIN = 35, STUCK = 60, LIFE = 60;
    private static final EntityDataAccessor<Boolean> STUCK_IN_WALL = SynchedEntityData.defineId(HurledRod.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private LivingEntity victim;
    private Vec3 direction = Vec3.ZERO;
    private int stage;
    /** On clients, when it got stuck. */
    private int stuckAt = -1;

    public HurledRod(EntityType<? extends HurledRod> type, Level level) {
        super(type, level);
    }

    HurledRod(LeadBlaze owner, Vec3 from, Vec3 direction) {
        this(Content.HURLED_ROD.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        this.direction = direction;
        this.setDeltaMovement(direction.scale(SPEED));
        this.point(direction);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STUCK_IN_WALL, false);
    }

    public boolean isStuck() {
        return this.entityData.get(STUCK_IN_WALL);
    }

    /** For how long it has been in the wall, or -1 while it flies. */
    public float stuckTicks(float partialTick) {
        return this.stuckAt < 0 ? -1 : this.tickCount - this.stuckAt + partialTick;
    }

    private void point(Vec3 way) {
        this.setYRot((float) (Math.atan2(way.x, way.z) * 180 / Math.PI));
        this.setXRot((float) (Math.atan2(way.y, way.horizontalDistance()) * 180 / Math.PI));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (!this.isStuck()) {
                Vec3 movement = this.getDeltaMovement();
                for (int i = 0; i < 9; i++) {
                    Vec3 at = this.position().add(movement.scale(this.random.nextDouble()));
                    this.level().addParticle(Glint.flame(Metal.IRON, 0.7F + this.random.nextFloat() * 0.6F), at.x + this.random.nextGaussian() * 0.08, at.y + 0.1 + this.random.nextGaussian() * 0.08,
                            at.z + this.random.nextGaussian() * 0.08, movement.x * 0.12, movement.y * 0.12, movement.z * 0.12);
                }
                this.setPos(this.position().add(movement));
            } else if (this.stuckAt < 0) this.stuckAt = this.tickCount;
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        this.stage++;
        if (this.isStuck()) {
            if (this.stage > STUCK) this.discard();
        } else if (this.victim != null) this.carry(level, this.victim);
        else {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hit)) this.onHit(hit);
            if (this.isRemoved() || this.isStuck() || this.victim != null) return;
            if (this.stage > LIFE) this.discard();
            this.setPos(this.position().add(this.getDeltaMovement()));
        }
    }

    /** Stays in the chest of its victim, and looks out for walls in their way. */
    private void carry(ServerLevel level, LivingEntity victim) {
        if (!victim.isAlive() || victim.level() != level || this.stage > CARRY) {
            this.discard();
            return;
        }
        Vec3 center = Combat.center(victim), ahead = this.direction.multiply(1, 0, 1).normalize().scale(0.6);
        this.setPos(center.subtract(this.direction.scale(0.25)));
        this.setDeltaMovement(Vec3.ZERO);
        if (Game.isFree(level, victim, victim.getBoundingBox().move(ahead).deflate(0, 0.1, 0))) return;
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
        victim.addEffect(new MobEffectInstance(Content.PINNED.get(), PIN, 0, false, false, true), this.getOwner());
        victim.invulnerableTime = 0;
        victim.hurt(this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null), WALL_DAMAGE);
        this.stick(level, PIN);
    }

    /** @param ticks how long until it is gone */
    private void stick(ServerLevel level, int ticks) {
        this.entityData.set(STUCK_IN_WALL, true);
        this.setDeltaMovement(Vec3.ZERO);
        this.stage = STUCK - ticks;
        level.sendParticles(Glint.flame(Metal.IRON, 1), this.getX(), this.getY(), this.getZ(), 16, 0.1, 0.1, 0.1, 0.1);
        this.playSound(Content.LEAD_IMPACT.get(), 1.4F, 1);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        boolean hurt = hit.getEntity().hurt(this.damageSources().mobProjectile(this, owner), DAMAGE);
        if (!hurt || !(hit.getEntity() instanceof LivingEntity victim)) {
            this.discard();
            return;
        }
        this.playSound(Content.LEAD_SMACK.get(), 1.3F, 0.7F);
        double force = FORCE * Math.max(0, 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (force <= 0 || !victim.isAlive()) {
            this.discard();
            return;
        }
        Vec3 away = this.direction.multiply(1, 0, 1).normalize().scale(force);
        victim.setDeltaMovement(away.x, 0.32 * force / FORCE, away.z);
        victim.hurtMarked = true;
        victim.hasImpulse = true;
        this.victim = victim;
        this.stage = 0;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        this.setPos(hit.getLocation().subtract(this.direction.scale(0.15)));
        this.stick(level, STUCK);
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
        // It keeps pointing where it flew, also when it is stuck.
        this.setDeltaMovement(x, y, z);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }
}

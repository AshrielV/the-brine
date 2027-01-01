package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.Thrust;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;

/** A small rod that nails people to the wall behind them. It is an arrow, so it sticks to whatever it hits, also to the sub-levels of Sable, which it weighs down for as long as it is there. */
public class LeadPin extends AbstractArrow {
    private static final String REST = "PinRest", FELL = "PinFell", MIGHT = "PinMight";
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(LeadPin.class, EntityDataSerializers.INT);
    static final double SPEED = 2.2;
    private static final double FORCE = 1.1;
    private static final float DAMAGE = 3, WALL_DAMAGE = 1;
    /** How long it takes its victim along, for how long they are stuck, how far it may fly, and for how long it stays where it is, in ticks. */
    private static final int CARRY = 8, PIN = 30, FLIGHT = 100, LASTING = 6000;
    /** How many of them can be heard in the same tick when they fall on something. */
    private static final int CLATTERS = 3;
    /** In kpg, as much as an ordinary block. */
    private static final double WEIGHT = 1;

    @Nullable
    private LivingEntity victim;
    private Vec3 direction = Vec3.ZERO;
    private int carried, rest;
    /** Only on clients: whether they have seen it on its way out of the nozzle, and whether they have seen it fall. */
    private boolean flew, dropped;
    /** Whether it has been stuck before. After that it is just a piece of lead that falls: it is cold, and it does not hurt anybody any more. */
    private boolean fell;
    /** When the last ones of them have fallen on something, and how many of them could be heard then. There may be hundreds. */
    private static long clattered;
    private static int clatters;

    public LeadPin(EntityType<? extends LeadPin> type, Level level) {
        super(type, level);
        this.setSoundEvent(Content.LEAD_IMPACT.get());
    }

    /** @param might how many of them it is worth */
    LeadPin(LeadBlaze owner, Vec3 from, Vec3 direction, int might) {
        this(Content.LEAD_PIN.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        this.entityData.set(SIZE, might);
        this.direction = direction;
        this.shoot(direction.x, direction.y, direction.z, (float) SPEED, 0.4F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1);
    }

    private int might() {
        return this.entityData.get(SIZE);
    }

    /** How much larger than usual it is. */
    public float bulk() {
        return (float) PrismPower.bulk(this.might());
    }

    /** Whether it is in a wall. */
    public boolean isStuck() {
        return this.inGround;
    }

    /** Only on clients: whether it has lost its heat long ago, as it has come loose, or was there before anybody looked. */
    public boolean isCold() {
        return this.dropped || !this.flew;
    }

    public float stuckTicks(float partialTick) {
        return this.inGround ? this.inGroundTime + partialTick : -1;
    }

    @Override
    public void tick() {
        if (this.victim != null && this.level() instanceof ServerLevel level) {
            this.baseTick();
            this.carry(level, this.victim);
            return;
        }
        super.tick();
        if (this.isRemoved()) return;
        if (this.inGround) {
            this.fell = true;
            if (this.level() instanceof ServerLevel level) Thrust.weigh(level, this.blockPosition(), this.position(), WEIGHT * this.might());
            return;
        }
        this.rest = 0;
        if (this.level().isClientSide) {
            if (this.fell) {
                this.dropped = true;
                return;
            }
            this.flew = true;
            Vec3 movement = this.getDeltaMovement();
            for (int i = 0; i < 3; i++) {
                Vec3 at = this.position().add(movement.scale(this.random.nextDouble()));
                this.level().addParticle(Glint.flame(Metal.IRON, 0.5F + this.random.nextFloat() * 0.4F), at.x, at.y, at.z, movement.x * 0.1, movement.y * 0.1, movement.z * 0.1);
            }
        } else if (!this.fell && this.tickCount > FLIGHT * this.might()) this.discard();
    }

    @Override
    protected double getDefaultGravity() {
        return this.fell ? 0.05 : 0;
    }

    /** Like other arrows, but five times as long. */
    @Override
    protected void tickDespawn() {
        if (++this.rest >= LASTING) this.discard();
    }

    /** Stays in the chest of its victim until there is a wall. */
    private void carry(ServerLevel level, LivingEntity victim) {
        if (!victim.isAlive() || victim.level() != level || ++this.carried > CARRY) {
            this.discard();
            return;
        }
        Vec3 center = Combat.center(victim), ahead = this.direction.multiply(1, 0, 1).normalize().scale(0.6);
        this.setPos(center.subtract(this.direction.scale(0.25)));
        this.setDeltaMovement(Vec3.ZERO);
        if (level.noBlockCollision(victim, victim.getBoundingBox().move(ahead).deflate(0, 0.1, 0))) return;
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
        victim.addEffect(new MobEffectInstance(Content.PINNED, PIN, 0, false, false, true), this.getOwner());
        victim.invulnerableTime = 0;
        victim.hurt(this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null), WALL_DAMAGE * this.might());
        this.victim = null;
        // Into the wall behind them, if it is right there.
        BlockHitResult wall = level.clip(new ClipContext(center, center.add(this.direction.scale(2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() == HitResult.Type.MISS) {
            this.playSound(Content.LEAD_IMPACT.get(), 1, 1.2F);
            this.discard();
            return;
        }
        this.setPos(SubLevels.real(level, wall).getLocation().subtract(this.direction.scale(0.4)));
        this.setDeltaMovement(this.direction.scale(SPEED));
        this.hasImpulse = true;
    }

    /** With hundreds of them in the same place, looking for somebody to hit is a lot of work. */
    @Override
    @Nullable
    protected EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return this.fell ? null : super.findHitEntity(from, to);
    }

    /** If many of them fall at once, a few of them make enough noise. */
    @Override
    protected void onHitBlock(BlockHitResult hit) {
        boolean silent = this.isSilent();
        if (this.fell && !this.level().isClientSide) {
            long now = this.level().getGameTime();
            if (now != clattered) clatters = 0;
            clattered = now;
            if (++clatters > CLATTERS) this.setSilent(true);
        }
        super.onHitBlock(hit);
        this.setSilent(silent);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity) && !(entity instanceof LivingEntity living && living.hasEffect(Content.PINNED) && this.carried > 0);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(this.level() instanceof ServerLevel)) return;
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        // They come faster than people get used to it.
        hit.getEntity().invulnerableTime = 0;
        if (!hit.getEntity().hurt(this.damageSources().mobProjectile(this, owner), DAMAGE * this.might()) || !(hit.getEntity() instanceof LivingEntity victim) || !victim.isAlive()) {
            this.discard();
            return;
        }
        this.playSound(Content.LEAD_SMACK.get(), 1, 1);
        double force = FORCE * Math.sqrt(this.might()) * Math.max(0, 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (force <= 0) {
            this.discard();
            return;
        }
        Vec3 away = this.direction.multiply(1, 0, 1).normalize().scale(force);
        victim.setDeltaMovement(away.x, 0.2 * force / FORCE, away.z);
        victim.hurtMarked = true;
        victim.hasImpulse = true;
        this.victim = victim;
        this.carried = 0;
    }

    /** Nobody can pick it up, but the game wants to know. */
    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Content.FLICKERING_ROD.get());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(REST, this.rest);
        tag.putInt(MIGHT, this.might());
        tag.putBoolean(FELL, this.fell);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.rest = tag.getInt(REST);
        this.entityData.set(SIZE, Math.max(tag.getInt(MIGHT), 1));
        this.fell = tag.getBoolean(FELL);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }
}

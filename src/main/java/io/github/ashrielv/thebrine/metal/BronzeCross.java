package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The cross of a bronze Flicker, thrown. It bounces off whoever it hits, or off a wall, and goes straight back to its Flicker. */
public class BronzeCross extends Entity {
    private static final EntityDataAccessor<Boolean> BACK = SynchedEntityData.defineId(BronzeCross.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(BronzeCross.class, EntityDataSerializers.INT);
    /** 0 for its own one, and otherwise which one of those from others it is, and after that what the two rods look like. */
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BronzeCross.class, EntityDataSerializers.INT);
    /** Blocks per tick, and by how much it can turn after its target. */
    private static final double PACE = 1.15, RETURN = 1.5, TURN = 0.13;
    private static final int FARTHEST = 12, LATE = 40;
    private Vec3 direction = Vec3.ZERO;
    @Nullable
    private LivingEntity target;
    private int stage;
    // Clients
    @Nullable
    private Vec3 sent;
    private Vec3 heading = new Vec3(0, 0, 1);
    private float spin, spinO;
    private int turnedAt = -100;

    public BronzeCross(EntityType<? extends BronzeCross> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    BronzeCross(BronzeFlicker master, Vec3 from, LivingEntity target) {
        this(Content.BRONZE_CROSS.get(), master.level());
        this.entityData.set(MASTER, master.getId());
        Bond bond = Bond.of(master);
        if (bond != null) this.setData(Content.BOND, bond);
        this.target = target;
        this.direction = Combat.center(target).subtract(from).normalize();
        this.setPos(from.x, from.y - this.getBbHeight() / 2, from.z);
        this.setOldPosAndRot();
        this.setDeltaMovement(this.direction.scale(PACE));
    }

    /** One of those that it has from others, see {@link Spares}. */
    BronzeCross(BronzeFlicker master, Vec3 from, LivingEntity target, int number, int looks) {
        this(master, from, target);
        this.entityData.set(KIND, number | looks << 2);
    }

    /** 0 for its own one, and otherwise which one of those from others it is. */
    public int number() {
        return this.entityData.get(KIND) & 3;
    }

    /** The place that this rod, 0 or 1, had around a tin one, plus 16 if that is a blaze. */
    public int look(int rod) {
        return this.entityData.get(KIND) >> 2 + rod * 5 & 31;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(BACK, false);
        builder.define(MASTER, -1);
    }

    Vec3 center() {
        return this.position().add(0, this.getBbHeight() / 2, 0);
    }

    public boolean isComingBack() {
        return this.entityData.get(BACK);
    }

    @Nullable
    public BronzeFlicker master() {
        return this.level().getEntity(this.entityData.get(MASTER)) instanceof BronzeFlicker flicker && flicker.isAlive() ? flicker : null;
    }

    void comeHome() {
        if (this.isComingBack()) return;
        this.entityData.set(BACK, true);
        this.stage = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.follow();
            return;
        }
        this.stage++;
        BronzeFlicker master = this.master();
        if (master == null || !master.owns(this)) {
            level.sendParticles(Glint.flame(Metal.BRONZE, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 12, 0.2, 0.2, 0.2, 0.06);
            this.discard();
        } else if (this.isComingBack()) this.goHome(master);
        else this.fly(level, master);
    }

    private void fly(ServerLevel level, BronzeFlicker master) {
        if (this.target != null && this.target.isAlive()) this.direction = Combat.turn(this.direction, Combat.center(this.target).subtract(this.center()).normalize(), TURN);
        Vec3 from = this.center(), to = from.add(this.direction.scale(PACE));
        BlockHitResult wall = SubLevels.clip(level, new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) to = wall.getLocation();
        LivingEntity hit = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.8))) {
            if (Combat.spares(master, entity)) continue;
            AABB box = entity.getBoundingBox().inflate(0.35);
            double distance = box.contains(from) ? 0 : box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
            if (distance >= nearest) continue;
            nearest = distance;
            hit = entity;
        }
        if (hit != null) {
            Vec3 at = nearest <= 0 ? from : from.add(this.direction.scale(Math.sqrt(nearest)));
            // For a shield it matters where it came from.
            DamageSource source = new DamageSource(this.damageSources().source(Content.POMMEL).typeHolder(), this, master) {
                @Override
                public Vec3 getSourcePosition() {
                    return from;
                }
            };
            master.lands(hit, source, 1);
            this.setPos(at.x, at.y - this.getBbHeight() / 2, at.z);
            this.bounce(level, this.direction.scale(-0.55).add(0, 0.28, 0));
        } else if (blocked) {
            this.setPos(to.x - this.direction.x * 0.25, to.y - this.direction.y * 0.25 - this.getBbHeight() / 2, to.z - this.direction.z * 0.25);
            Vec3 out = Vec3.atLowerCornerOf(wall.getDirection().getNormal());
            this.bounce(level, this.direction.subtract(out.scale(2 * this.direction.dot(out))).scale(0.6));
        } else {
            this.setPos(to.x, to.y - this.getBbHeight() / 2, to.z);
            if (this.stage >= FARTHEST) this.comeHome();
        }
    }

    private void bounce(ServerLevel level, Vec3 movement) {
        this.setDeltaMovement(movement);
        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(0.5), this.getZ(), 7, 0.1, 0.1, 0.1, 0.25);
        level.sendParticles(Glint.glow(Metal.BRONZE, 1), this.getX(), this.getY(0.5), this.getZ(), 3, 0.05, 0.05, 0.05, 0.05);
        this.playSound(Content.BRONZE_BOUNCE.get(), 0.9F, 0.92F + this.random.nextFloat() * 0.16F);
        this.comeHome();
    }

    /** Through whatever is in the way. */
    private void goHome(BronzeFlicker master) {
        Vec3 way = (this.number() == 0 ? master.grip() : master.spares().grip(this.number() - 1)).subtract(this.center());
        double distance = way.length();
        if (this.stage > 1 && distance < 0.9 || this.stage > LATE) {
            master.caught(this);
            this.discard();
            return;
        }
        Vec3 wish = way.scale(Math.min(0.5 + this.stage * 0.16, RETURN) / Math.max(distance, 0.01));
        this.setDeltaMovement(this.getDeltaMovement().lerp(wish, this.stage < 4 ? 0.3 : 0.55));
        if (this.getDeltaMovement().length() > distance) this.setDeltaMovement(way);
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (BACK.equals(data)) this.turnedAt = this.tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.sent = new Vec3(x, y, z);
    }

    private void follow() {
        if (this.sent != null) this.setPos(this.sent);
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        if (!this.isComingBack() && moved.lengthSqr() > 0.01) this.heading = moved.normalize();
        this.spinO = this.spin;
        // A blow turns it the other way around, and it is a little slower for a moment.
        this.spin += this.isComingBack() ? -Math.min(0.35F + (this.tickCount - this.turnedAt) * 0.12F, 1) : 1.05F;
        for (int i = 0; i < 2; i++) {
            Vec3 at = this.center().subtract(moved.scale(this.random.nextDouble()));
            this.level().addParticle(Glint.flame(Metal.BRONZE, 0.5F), at.x + this.random.nextGaussian() * 0.12, at.y + this.random.nextGaussian() * 0.06, at.z + this.random.nextGaussian() * 0.12, 0, 0.005, 0);
        }
    }

    public float spin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    /** Which way it was thrown. */
    public Vec3 heading() {
        return this.heading;
    }

    /** Ticks since it hit something. */
    public float bounced(float partialTick) {
        return this.isComingBack() ? this.tickCount - this.turnedAt + partialTick : -1;
    }

    /** Where its middle is, seen from its feet. */
    public Vec3 middle() {
        return new Vec3(0, this.getBbHeight() / 2, 0);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        BronzeFlicker master = this.master();
        if (this.isComingBack() && master != null && master.distanceToSqr(this) < 16) master.arrive(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 80 * 80;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }
}

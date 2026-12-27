package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A rod that a bronze blaze has sent out. It flies over some spot, comes straight down, and sticks in the ground. A flame lights on it, and
 * something rises from below. When that is gone, the rod flies home.
 */
public class BronzeRod extends Entity {
    public enum State {
        FLYING, FALLING, STANDING, LIT, RETURNING
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(BronzeRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(BronzeRod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SLOT = SynchedEntityData.defineId(BronzeRod.class, EntityDataSerializers.BYTE);
    /** Blocks per tick. */
    private static final double PACE = 0.85, FALL = 1.1, RETURN = 1.2;
    /** How high above its spot it turns around, and how far its middle is above the ground when it sticks in that. */
    private static final double ABOVE = 2.8, OUT = 0.17;
    /** Ticks after it has hit the ground until there is a flame, and from that until something rises. */
    private static final int LIGHT = 9, RAISE = 7;
    private static final int LATE = 60;
    private Vec3 spot = Vec3.ZERO;
    @Nullable
    private Mob risen;
    private boolean raised;
    private int stage;
    // Clients
    @Nullable
    private Vec3 sent;
    private Vec3 pointing = new Vec3(0, -1, 0), pointingO = this.pointing;
    private boolean fresh = true;
    private int stateSince;

    public BronzeRod(EntityType<? extends BronzeRod> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** @param spot a point on the ground */
    BronzeRod(BronzeBlaze master, int slot, Vec3 from, Vec3 spot) {
        this(Content.BRONZE_ROD.get(), master.level());
        this.entityData.set(MASTER, master.getId());
        this.entityData.set(SLOT, (byte) slot);
        Bond bond = Bond.of(master);
        if (bond != null) Content.BOND.set(this, bond);
        this.spot = spot;
        this.center(from);
        this.setOldPosAndRot();
        this.setDeltaMovement(from.subtract(Combat.center(master)).multiply(1, 0, 1).normalize().scale(0.4).add(0, 0.35, 0));
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STATE, (byte) 0);
        this.entityData.define(MASTER, -1);
        this.entityData.define(SLOT, (byte) 0);
    }

    private Vec3 center() {
        return this.position().add(0, this.getBbHeight() / 2, 0);
    }

    private void center(Vec3 at) {
        this.setPos(at.x, at.y - this.getBbHeight() / 2, at.z);
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stage = 0;
    }

    public int slot() {
        return this.entityData.get(SLOT);
    }

    @Nullable
    public BronzeBlaze master() {
        return this.level().getEntity(this.entityData.get(MASTER)) instanceof BronzeBlaze blaze && blaze.isAlive() ? blaze : null;
    }

    /** What it has called out of the ground, as long as that is there. */
    @Nullable
    Mob risen() {
        return this.risen;
    }

    /** Whether something will still come out of the ground here. */
    boolean isExpecting() {
        return !this.raised && this.state() != State.RETURNING;
    }

    void comeHome() {
        if (this.state() == State.RETURNING) return;
        if (this.level() instanceof ServerLevel level && (this.state() == State.LIT || this.state() == State.STANDING)) this.splinter(level, 6);
        this.setDeltaMovement(0, 0.5, 0);
        this.setState(State.RETURNING);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.follow();
            return;
        }
        this.stage++;
        BronzeBlaze master = this.master();
        if (master == null || !master.owns(this)) {
            level.sendParticles(Glint.flame(Metal.BRONZE, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 9, 0.12, 0.12, 0.12, 0.06);
            this.discard();
            return;
        }
        switch (this.state()) {
            case FLYING -> {
                Vec3 way = this.spot.add(0, ABOVE, 0).subtract(this.center());
                double distance = way.length();
                if (distance < 0.35 || this.stage > LATE) {
                    this.center(this.spot.add(0, ABOVE, 0));
                    this.setDeltaMovement(Vec3.ZERO);
                    this.setState(State.FALLING);
                    return;
                }
                // Up at first, and over in a curve.
                Vec3 wish = way.scale(Math.min(PACE, distance * 0.35) / distance).add(0, Math.max(0, 0.45 - this.stage * 0.06), 0);
                this.setDeltaMovement(this.getDeltaMovement().lerp(wish, 0.28));
                this.setPos(this.position().add(this.getDeltaMovement()));
            }
            case FALLING -> {
                // It hangs there for a moment.
                if (this.stage < 5) return;
                double low = this.spot.y + OUT, y = this.center().y - Math.min(FALL, 0.3 * (this.stage - 4));
                this.center(new Vec3(this.spot.x, Math.max(y, low), this.spot.z));
                if (y > low) return;
                this.setState(State.STANDING);
                this.splinter(level, 14);
                this.playSound(Content.BRONZE_PLANT.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
            }
            case STANDING -> {
                if (this.stage < LIGHT) return;
                this.setState(State.LIT);
                this.playSound(Content.BRONZE_LIGHT.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.2F);
                level.sendParticles(Glint.flame(Metal.BRONZE, 0.8F), this.getX(), this.center().y + 0.45, this.getZ(), 8, 0.06, 0.06, 0.06, 0.04);
            }
            case LIT -> {
                if (!this.raised) {
                    if (this.stage < RAISE) return;
                    this.raised = true;
                    this.risen = master.raise(level, this.spot);
                } else if (this.risen == null || !this.risen.isAlive() || this.risen.level() != level) {
                    this.risen = null;
                    this.comeHome();
                }
            }
            case RETURNING -> this.goHome(master);
        }
    }

    private void goHome(BronzeBlaze master) {
        Vec3 way = Combat.center(master).subtract(this.center());
        double distance = way.length();
        if (this.stage > 3 && distance < 1.2 || this.stage > LATE * 2) {
            master.rejoin(this);
            this.discard();
            return;
        }
        Vec3 wish = way.scale(Math.min(0.3 + this.stage * 0.07, RETURN) / Math.max(distance, 0.01));
        this.setDeltaMovement(this.getDeltaMovement().lerp(wish, this.stage < 6 ? 0.15 : 0.35));
        if (this.stage > 6 && this.getDeltaMovement().length() > distance) this.setDeltaMovement(way);
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    /** Bits of the ground. */
    private void splinter(ServerLevel level, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(this.spot.x, this.spot.y - 0.2, this.spot.z));
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.spot.x, this.spot.y + 0.05, this.spot.z, count, 0.08, 0.02, 0.08, 0.12);
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (STATE.equals(data)) this.stateSince = this.tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.sent = new Vec3(x, y, z);
    }

    private void follow() {
        if (this.sent != null) this.setPos(this.sent);
        State state = this.state();
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo), wanted = new Vec3(0, -1, 0);
        boolean travels = state == State.RETURNING || state == State.FLYING && moved.horizontalDistance() > 0.25;
        if (travels && moved.lengthSqr() > 0.01) wanted = moved.normalize();
        // It has no front, so it never turns around for that.
        if (travels && !this.fresh && this.pointing.dot(wanted) < 0) wanted = wanted.scale(-1);
        this.pointingO = this.pointing;
        this.pointing = this.fresh ? wanted : this.pointing.lerp(wanted, 0.35);
        this.pointing = this.pointing.lengthSqr() < 0.01 ? wanted : this.pointing.normalize();
        if (this.fresh) this.pointingO = this.pointing;
        this.fresh = false;
        if (state == State.FLYING || state == State.RETURNING) {
            for (int i = 0; i < 2; i++) {
                Vec3 at = this.center().subtract(moved.scale(this.random.nextDouble()));
                this.level().addParticle(Glint.flame(Metal.BRONZE, 0.5F), at.x, at.y, at.z, 0, 0.005, 0);
            }
        }
    }

    /** Ticks since it began to do what it is doing. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    public Vec3 pointing(float partialTick) {
        return this.pointingO.lerp(this.pointing, partialTick).normalize();
    }

    /** Where its middle is, seen from its feet. */
    public Vec3 middle() {
        return new Vec3(0, this.getBbHeight() / 2, 0);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        BronzeBlaze master = this.master();
        if (this.state() == State.RETURNING && master != null && master.distanceToSqr(this) < 16) master.arrive(this.slot(), this.center(), ElectrumRod.turn(this.pointing));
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

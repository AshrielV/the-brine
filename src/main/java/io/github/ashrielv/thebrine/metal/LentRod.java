package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A rod that a copper Flicker or blaze has lent to somebody of constantan. It sits on a corner of a field of force and points outwards. The
 * first hit is its own: it takes all of that, and flies back to where it came from.
 */
public class LentRod extends Entity {
    public enum State {
        LEAVING, GUARDING, RETURNING
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(LentRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(LentRod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIELD = SynchedEntityData.defineId(LentRod.class, EntityDataSerializers.INT);
    /** The corner it is for, and which of the rods of its owner it is. */
    private static final EntityDataAccessor<Byte> CORNER = SynchedEntityData.defineId(LentRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SLOT = SynchedEntityData.defineId(LentRod.class, EntityDataSerializers.BYTE);
    /** How far its middle is from the corner. */
    public static final double GAP = 0.42;
    /** How far above the ground it is if it lies on that. */
    private static final double LIFT = 0.1;
    /** Blocks per tick at most: on its way there, and on its way back. */
    private static final double PACE = 1.05, RETURN = 1.3;
    /** Ticks after which it gives up, and after which it is back in any case. */
    private static final int LOST = 50, LATE = 90;
    /** Ticks for which it is flung away from a hit before it turns around. */
    private static final int FLUNG = 7;
    private int stage;
    private boolean hit;
    // Clients
    @Nullable
    private Vec3 sent;
    private float lying, lyingO;
    private Vec3 pointing = new Vec3(0, 1, 0), pointingO = this.pointing;
    private int stateSince;
    private boolean fresh = true;

    public LentRod(EntityType<? extends LentRod> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    LentRod(Loans master, int slot, ForceField field, int corner, Vec3 from, Vec3 movement) {
        this(Content.LENT_ROD.get(), master.mob().level());
        this.entityData.set(MASTER, master.mob().getId());
        this.entityData.set(SLOT, (byte) slot);
        this.entityData.set(FIELD, field.getId());
        this.entityData.set(CORNER, (byte) corner);
        Bond bond = Bond.of(master.mob());
        if (bond != null) this.setData(Content.BOND, bond);
        this.setPos(from.x, from.y - this.getBbHeight() / 2, from.z);
        this.setOldPosAndRot();
        this.setDeltaMovement(movement);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) 0);
        builder.define(MASTER, -1);
        builder.define(FIELD, -1);
        builder.define(CORNER, (byte) 0);
        builder.define(SLOT, (byte) 0);
    }

    Vec3 center() {
        return this.position().add(0, this.getBbHeight() / 2, 0);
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

    /** Whose it is, or null if they are gone. */
    @Nullable
    public Loans master() {
        Entity entity = this.level().getEntity(this.entityData.get(MASTER));
        return entity instanceof CopperMob mob && entity.isAlive() ? mob.loans() : null;
    }

    @Nullable
    public ForceField field() {
        return this.level().getEntity(this.entityData.get(FIELD)) instanceof ForceField field && field.stands() ? field : null;
    }

    public int corner() {
        return this.entityData.get(CORNER);
    }

    /** Whether it is on this one, or on its way there. */
    boolean isBoundFor(ForceField field) {
        return !this.isRemoved() && this.state() != State.RETURNING && this.entityData.get(FIELD) == field.getId();
    }

    boolean isGuarding() {
        return this.state() == State.GUARDING;
    }

    // What it does

    void comeHome() {
        if (this.state() != State.RETURNING) this.setState(State.RETURNING);
    }

    /** Somebody has hit what it sits on. */
    void takeHit(ServerLevel level) {
        ForceField field = this.field();
        Vec3 out = field == null ? new Vec3(0, 1, 0) : field.outwards(this.corner());
        this.hit = true;
        this.setDeltaMovement(out.scale(0.42).add(0, 0.26, 0));
        this.comeHome();
        Vec3 at = this.center();
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 9, 0.1, 0.1, 0.1, 0.3);
        level.sendParticles(Glint.flame(Metal.COPPER, 0.9F), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.07);
        this.playSound(Content.COPPER_BONK.get(), 0.9F, 1.35F + this.random.nextFloat() * 0.15F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.show();
            return;
        }
        this.stage++;
        Loans master = this.master();
        if (master == null || !master.owns(this)) {
            // There is nobody left to go back to.
            level.sendParticles(Glint.flame(Metal.COPPER, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 9, 0.12, 0.12, 0.12, 0.06);
            this.discard();
            return;
        }
        if (this.state() == State.RETURNING) {
            this.goHome(master);
            return;
        }
        ForceField field = this.field();
        if (field == null || field.distanceTo(master.mob()) > Loans.FAR || this.state() == State.LEAVING && this.stage > LOST) {
            this.setDeltaMovement(field == null ? Vec3.ZERO : field.outwards(this.corner()).scale(0.2));
            this.comeHome();
            return;
        }
        Vec3 out = field.outwards(this.corner()), flat = flat(out), to = field.corner(this.corner());
        to = to.add(this.isOnGround(field) ? flat.scale(GAP).add(0, LIFT, 0) : out.scale(GAP));
        Vec3 way = to.subtract(this.center());
        if (this.state() == State.LEAVING) {
            double pace = Math.min(0.3 + this.stage * 0.08, PACE);
            if (way.length() > pace + 0.15) {
                this.fly(way, pace);
                return;
            }
            this.setState(State.GUARDING);
            this.playSound(Content.COPPER_COCK.get(), 0.6F, 1.45F + this.random.nextFloat() * 0.15F);
        }
        this.setDeltaMovement(way);
        this.setPos(this.position().add(way));
    }

    /** Whether there is no room for it to point down on its corner. */
    private boolean isOnGround(ForceField field) {
        Vec3 out = field.outwards(this.corner());
        return out.y < 0 && !this.level().noBlockCollision(this, AABB.ofSize(field.corner(this.corner()).add(out.scale(GAP)), 0.2, 0.2, 0.2));
    }

    private static Vec3 flat(Vec3 out) {
        Vec3 flat = new Vec3(out.x, 0, out.z);
        return flat.lengthSqr() < 0.001 ? out : flat.normalize();
    }

    private void fly(Vec3 way, double pace) {
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.normalize().scale(pace), Math.min(0.12 + this.stage * 0.04, 0.6)));
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    private void goHome(Loans master) {
        if (this.hit && this.stage <= FLUNG) {
            this.setPos(this.position().add(this.getDeltaMovement()));
            this.setDeltaMovement(this.getDeltaMovement().scale(0.86).add(0, -0.02, 0));
            return;
        }
        Vec3 way = Combat.center(master.mob()).subtract(this.center());
        if (way.length() < 1.2 || this.stage > LATE) {
            master.rejoin(this, this.hit);
            this.discard();
            return;
        }
        this.fly(way, Math.min(Math.min(0.3 + this.stage * 0.07, RETURN), way.length()));
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (STATE.equals(data)) this.stateSince = this.tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.sent = new Vec3(x, y, z);
    }

    private void show() {
        if (this.sent != null) this.setPos(this.sent);
        ForceField field = this.isGuarding() ? this.field() : null;
        this.lyingO = this.lying;
        this.lying = Mth.approach(this.lying, field != null && this.isOnGround(field) ? 1 : 0, 0.25F);
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
        Vec3 wanted = field != null ? this.out(field, 1) : moved.lengthSqr() > 0.001 ? moved.normalize() : this.pointing;
        this.pointingO = this.pointing;
        this.pointing = this.fresh ? wanted : this.pointing.lerp(wanted, 0.45);
        this.pointing = this.pointing.lengthSqr() < 0.01 ? wanted : this.pointing.normalize();
        if (this.fresh) this.pointingO = this.pointing;
        this.fresh = false;
        if (field == null || this.random.nextInt(12) == 0) this.level().addParticle(Glint.flame(Metal.COPPER, 0.45F), this.getX(), this.getY(0.5), this.getZ(), 0, 0.01, 0);
    }

    private Vec3 out(ForceField field, float partialTick) {
        Vec3 out = field.outwards(this.corner());
        return new Vec3(field.turn(partialTick).transform(out.lerp(flat(out), Mth.lerp(partialTick, this.lyingO, this.lying)).normalize().toVector3f()));
    }

    /** Ticks since it began to do what it is doing. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    public Vec3 pointing(float partialTick) {
        return this.pointingO.lerp(this.pointing, partialTick).normalize();
    }

    /** Where it is drawn, seen from where it is: on its corner, wherever that is drawn itself. */
    public Vec3 shown(float partialTick) {
        Vec3 middle = new Vec3(0, this.getBbHeight() / 2, 0);
        ForceField field = this.isGuarding() ? this.field() : null;
        if (field == null) return middle;
        Vec3 corner = field.middle(partialTick).add(field.corner(this.corner(), partialTick)).add(this.out(field, partialTick).scale(GAP)).add(0, LIFT * Mth.lerp(partialTick, this.lyingO, this.lying), 0);
        return middle.lerp(corner.subtract(this.getPosition(partialTick)), Math.min(this.stateTicks(partialTick) / 5, 1));
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        Loans master = this.master();
        if (this.state() == State.RETURNING && master != null && master.mob().distanceToSqr(this) < 16) master.arrive(this.slot(), this.center(), ElectrumRod.turn(this.pointing));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(1);
    }

    @Override
    public boolean isPushable() {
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

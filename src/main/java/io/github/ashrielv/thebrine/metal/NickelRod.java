package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * One of the rods with which a nickel Flicker or blaze fights from far away. It hovers at the end of a magnetic tether, goes where its owner
 * wants it, and strikes. Whoever hits it does not hurt the owner, but enough of that makes them take their rods back for a moment.
 */
public class NickelRod extends Entity {
    public enum State {
        REACHING, WINDING, STRIKING, RETURNING, GRIPPING
    }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(NickelRod.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(NickelRod.class, EntityDataSerializers.INT);
    /** Which of them it is. */
    private static final EntityDataAccessor<Byte> ARM = SynchedEntityData.defineId(NickelRod.class, EntityDataSerializers.BYTE);
    /** Which way it wants to point. */
    private static final EntityDataAccessor<Vector3f> HEADING = SynchedEntityData.defineId(NickelRod.class, EntityDataSerializers.VECTOR3);
    private static final byte STRUCK = 60;
    /** Ticks for which it draws back before it strikes, in which nothing but a blow can stop it any more. */
    public static final int WIND_UP = 9;
    /** Blocks per tick: on its way, when it strikes, and on its way back. */
    private static final double PACE = 0.95, STRIKE = 1.3, RETURN = 1.5;
    /** How far it draws back, and how far it goes on behind whoever it strikes. */
    private static final double DRAWN = 0.8, BEYOND = 1.5;
    /** Ticks behind a wall after which it gives up, and after which it is back in any case. */
    private static final int CUT_OFF = 14, LATE = 60;
    /** For how long it has to hold on to a field of force before that has got its share, how far away from its middle, and from how far away its owner can do that. */
    private static final int ZAP = 14;
    private static final double OFF = 0.3, REACH = 27;
    private Vec3 goal = Vec3.ZERO, direction = new Vec3(0, -1, 0);
    @Nullable
    private LivingEntity target;
    private double left;
    private int stage, hidden, gripped;
    /** The one that it goes to, or holds on to. */
    @Nullable
    private ForceField field;
    private final Set<Entity> struck = new HashSet<>();
    // Clients
    private Vec3 pointing = new Vec3(0, 1, 0), pointingO = this.pointing;
    @Nullable
    private Vec3 sent;
    private final Fade pull = new Fade(0.2F, 0);
    private boolean fresh = true;
    private int stateSince, hitAt = -100;

    public NickelRod(EntityType<? extends NickelRod> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    NickelRod(Arms master, int arm, Vec3 from, Vec3 direction) {
        this(Content.NICKEL_ROD.get(), master.mob().level());
        this.entityData.set(MASTER, master.mob().getId());
        this.entityData.set(ARM, (byte) arm);
        Bond bond = Bond.of(master.mob());
        if (bond != null) this.setData(Content.BOND, bond);
        this.point(direction);
        this.setPos(from.x, from.y - this.getBbHeight() / 2, from.z);
        this.setOldPosAndRot();
        this.goal = from;
        this.setDeltaMovement(direction.scale(PACE * 0.8));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) 0);
        builder.define(MASTER, -1);
        builder.define(ARM, (byte) 0);
        builder.define(HEADING, new Vector3f(0, -1, 0));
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

    public int arm() {
        return this.entityData.get(ARM);
    }

    /** Whose it is, or null if they are gone. */
    @Nullable
    public Arms master() {
        Entity entity = this.level().getEntity(this.entityData.get(MASTER));
        return entity instanceof NickelMob mob && entity.isAlive() ? mob.arms() : null;
    }

    private void point(Vec3 way) {
        this.direction = way.normalize();
        this.entityData.set(HEADING, this.direction.toVector3f());
    }

    // What it is told

    /** Hovers here, facing somebody. */
    void hover(Vec3 at, LivingEntity target) {
        this.goal = at;
        this.target = target;
    }

    /** Whether it is where it should be, with nothing else to do. */
    boolean isInPlace() {
        return this.state() == State.REACHING && this.center().distanceToSqr(this.goal) < 1;
    }

    boolean isStriking() {
        return this.state() == State.WINDING || this.state() == State.STRIKING;
    }

    /** Draws back, and then it strikes. */
    void strike() {
        if (this.state() != State.REACHING || this.target == null) return;
        this.setState(State.WINDING);
        this.playSound(Content.NICKEL_WIND.get(), 0.7F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    /** Goes to a field of force instead, and holds on to that. */
    void grip(ForceField field) {
        this.field = field;
        this.gripped = 0;
        this.noPhysics = true;
        this.setState(State.GRIPPING);
    }

    boolean isBoundFor(ForceField field) {
        return !this.isRemoved() && this.field == field && this.state() == State.GRIPPING;
    }

    @Nullable
    ForceField field() {
        return this.field;
    }

    boolean isAttached() {
        return this.gripped > 0;
    }

    void comeHome() {
        if (this.state() == State.RETURNING) return;
        this.setState(State.RETURNING);
        this.noPhysics = true;
    }

    // What it does

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.follow();
            return;
        }
        this.stage++;
        Arms master = this.master();
        if (master == null || !master.owns(this)) {
            this.crumble(level);
            return;
        }
        if (this.state() == State.RETURNING) {
            this.goHome(master);
            return;
        }
        if (this.state() == State.GRIPPING) {
            this.hold(level, master);
            return;
        }
        if (this.target == null || !this.target.isAlive()) {
            this.comeHome();
            return;
        }
        // The tether does not go through walls.
        this.hidden = Combat.isClear(this, Combat.center(master.mob()), this.center()) ? 0 : this.hidden + 1;
        if (this.hidden > CUT_OFF) {
            this.comeHome();
            return;
        }
        Vec3 towards = Combat.center(this.target).subtract(this.center());
        switch (this.state()) {
            case REACHING -> {
                Vec3 way = this.goal.subtract(this.center());
                double distance = way.length();
                this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(Math.min(PACE, distance * 0.35) / Math.max(distance, 0.01)), 0.24));
                this.move(MoverType.SELF, this.getDeltaMovement());
                this.point(distance > 4 ? this.getDeltaMovement() : towards);
            }
            case WINDING -> {
                Vec3 way = towards.normalize();
                this.point(way);
                // Quickly at first. Then it hangs there and trembles.
                this.setDeltaMovement(way.scale(-DRAWN * 0.42 * Math.pow(0.58, this.stage - 1)));
                this.move(MoverType.SELF, this.getDeltaMovement());
                if (this.stage < WIND_UP) return;
                this.left = towards.length() + BEYOND;
                this.struck.clear();
                this.setState(State.STRIKING);
                this.playSound(Content.NICKEL_STRIKE.get(), 0.9F, 0.95F + this.random.nextFloat() * 0.15F);
            }
            default -> this.pierce(level, master);
        }
    }

    /** Goes to the outside of the field, and then it is there wherever that goes. */
    private void hold(ServerLevel level, Arms master) {
        Vec3 from = Combat.center(master.mob());
        this.hidden = Combat.isClear(this, from, this.center()) ? 0 : this.hidden + 1;
        if (this.field == null || !this.field.stands() || this.hidden > CUT_OFF || this.field.position().distanceToSqr(from) > REACH * REACH) {
            this.comeHome();
            return;
        }
        Vec3 off = from.subtract(this.field.position()).normalize(), to = this.field.isBubble() ? this.field.nearest(from).add(off.scale(OFF)) : this.field.position().add(off.scale(OFF));
        Vec3 way = to.subtract(this.center());
        if (this.gripped == 0) {
            double pace = Math.min(0.5 + this.stage * 0.15, STRIKE);
            this.point(way);
            if (way.length() > pace) {
                this.setDeltaMovement(way.normalize().scale(pace));
                this.setPos(this.position().add(this.getDeltaMovement()));
                return;
            }
            this.playSound(Content.NICKEL_CLANG.get(), 0.7F, 1.5F);
            if (this.field.master() instanceof ConstantanBlaze blaze) blaze.lend(this.field);
        }
        this.gripped++;
        this.setDeltaMovement(way);
        this.setPos(this.position().add(way));
        this.point(off.reverse());
        if (this.gripped != ZAP) return;
        this.field.charge(level);
        // It has got its own place. Nobody can move that.
        if (this.field.isBubble()) this.comeHome();
    }

    /** Darts through everyone in its way. */
    private void pierce(ServerLevel level, Arms master) {
        Vec3 from = this.center(), wish = this.direction.scale(Math.min(STRIKE, this.left));
        this.setDeltaMovement(wish);
        this.move(MoverType.SELF, wish);
        Vec3 step = this.center().subtract(from);
        boolean stopped = step.lengthSqr() < wish.lengthSqr() * 0.6, blocked = false;
        // It may already be on the other side of somebody. For a shield it matters from where it came.
        DamageSource source = new DamageSource(this.damageSources().source(Content.POMMEL).typeHolder(), this, master.mob()) {
            @Override
            public Vec3 getSourcePosition() {
                return from;
            }
        };
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(step)).inflate(0.6))) {
            if (Combat.spares(master.mob(), entity) || this.struck.contains(entity)) continue;
            AABB box = entity.getBoundingBox().inflate(0.3);
            if (!box.contains(from) && box.clip(from, from.add(step)).isEmpty()) continue;
            this.struck.add(entity);
            if (entity.hurt(source, (float) master.mob().getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                level.sendParticles(Glint.glow(Arms.PUSH, 0xD8E2FF, 1), entity.getX(), entity.getY(0.6), entity.getZ(), 7, 0.15, 0.25, 0.15, 0.13);
                this.playSound(Content.NICKEL_HIT.get(), 1.1F, 0.9F + this.random.nextFloat() * 0.25F);
            } else if (entity.isAlive()) blocked = true;
        }
        this.left -= wish.length();
        if (stopped || blocked) {
            level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(0.5), this.getZ(), 5, 0.05, 0.05, 0.05, 0.2);
            this.playSound(Content.NICKEL_CLANG.get(), 0.6F, 1.3F);
            this.setDeltaMovement(this.direction.scale(-0.5).add(0, 0.1, 0));
        } else if (this.left > 0.1) return;
        this.setState(State.REACHING);
        master.struck(this);
    }

    /** As fast as the tether pulls it in, through whatever is in the way. */
    private void goHome(Arms master) {
        Vec3 way = Combat.center(master.mob()).subtract(this.center());
        double distance = way.length();
        if (distance < 1.3 || this.stage > LATE) {
            master.rejoin(this);
            this.discard();
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().lerp(way.scale(Math.min(0.3 + this.stage * 0.11, RETURN) / distance), 0.4));
        if (this.getDeltaMovement().length() > distance) this.setDeltaMovement(way);
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    /** There is nobody left at the other end. */
    private void crumble(ServerLevel level) {
        level.sendParticles(Glint.flame(Metal.NICKEL, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 9, 0.12, 0.12, 0.12, 0.06);
        this.discard();
    }

    // Getting hit

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.state() != State.RETURNING;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || !this.isPickable() || this.isInvulnerableTo(source) || amount <= 0) return false;
        Entity attacker = source.getEntity();
        Arms master = this.master();
        if (master == null || attacker == null || attacker == master.mob() || source.is(DamageTypeTags.IS_FIRE) || Bond.befriends(master.mob(), attacker)) return false;
        level.broadcastEntityEvent(this, STRUCK);
        this.playSound(Content.NICKEL_CLANG.get(), 1, 0.9F + this.random.nextFloat() * 0.15F);
        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(0.5), this.getZ(), 8, 0.1, 0.1, 0.1, 0.25);
        // It is knocked away, and whatever it was about to do is off.
        Vec3 from = source.getSourcePosition() != null ? source.getSourcePosition() : attacker.position();
        this.setDeltaMovement(this.center().subtract(from).normalize().scale(0.75).add(0, 0.15, 0));
        if (this.isStriking()) {
            this.setState(State.REACHING);
            master.struck(this);
        }
        master.strain(this, attacker, amount);
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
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

    private void follow() {
        if (this.sent != null) this.setPos(this.sent);
        Arms master = this.master();
        if (master != null) master.notice(this);
        State state = this.state();
        Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo), wanted = new Vec3(this.entityData.get(HEADING));
        // It comes back with its other end first, so that it never turns around.
        if (state == State.RETURNING && moved.lengthSqr() > 0.01) wanted = moved.normalize().scale(-1);
        this.pointingO = this.pointing;
        this.pointing = this.fresh ? wanted : this.pointing.lerp(wanted, state == State.STRIKING ? 0.9 : 0.35);
        this.pointing = this.pointing.lengthSqr() < 0.01 ? wanted : this.pointing.normalize();
        if (this.fresh) this.pointingO = this.pointing;
        this.fresh = false;
        this.pull.tick(state == State.RETURNING ? 1 : 0);
        if (state == State.STRIKING) for (int i = 0; i < 3; i++) {
            Vec3 at = this.center().subtract(moved.scale(this.random.nextDouble()));
            this.level().addParticle(Glint.glow(Arms.PUSH, 0xD8E2FF, 0.5F), at.x, at.y, at.z, 0, 0.005, 0);
        }
        if (this.random.nextInt(8) == 0) this.level().addParticle(Glint.flame(Metal.NICKEL, 0.45F), this.getX(), this.getY(0.5), this.getZ(), 0, 0.01, 0);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == STRUCK) this.hitAt = this.tickCount;
        else super.handleEntityEvent(event);
    }

    /** Ticks since it began to do what it is doing. */
    public float stateTicks(float partialTick) {
        return this.tickCount - this.stateSince + partialTick;
    }

    /** From 1 just after somebody has hit it, down to 0. */
    public float jolt(float partialTick) {
        return Mth.clamp(1 - (this.tickCount - this.hitAt + partialTick) / 9, 0, 1);
    }

    /** What the tether does: 0 while it pushes, which is blue, and 1 while it pulls, which is red. */
    public float pull(float partialTick) {
        return this.pull.get(partialTick);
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
        Arms master = this.master();
        if (this.state() == State.RETURNING && master != null && master.mob().distanceToSqr(this) < 16) master.arrive(this.arm(), this.center(), ElectrumRod.turn(this.pointing));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    /** The tether is a part of it. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(0.5);
        Arms master = this.master();
        return master == null ? box : box.minmax(master.mob().getBoundingBox());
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

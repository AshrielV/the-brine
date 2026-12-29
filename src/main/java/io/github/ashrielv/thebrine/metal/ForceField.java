package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Pure force: one of the walls of a constantan blaze, or the cube around a constantan Flicker. Whoever is up against its master cannot get
 * through it, and neither can what they shoot, and it takes along whoever is in its way when it moves. For everybody else it is not there.
 */
public class ForceField extends Entity implements Barrier {
    /** What becomes of it. */
    public enum State {
        STANDS, FADES, BROKEN
    }

    /** How thick a wall is. */
    static final double SHEET = 0.125;
    /** Ticks for which one can still see it after its end. */
    public static final int LEFTOVER = 10;
    private static final byte FLASH = 101;
    /** The side of the cube around somebody, for those that are a cube of their own. */
    private static final byte BUBBLE = 6;
    /** How high somebody is lifted over a step instead of being pushed into it. */
    private static final double[] STEPS = {0.5, 1};
    private static final EntityDataAccessor<Vector3f> HALF = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> MASTER = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FOE = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.INT);
    /** The wall that this one hangs from, and how far away from that it is. */
    private static final EntityDataAccessor<Integer> LID = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> OFFSET = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> SIDE = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.BYTE);
    /** Whether it is only there for one, and not for the enemies of its master. */
    private static final EntityDataAccessor<Boolean> TRAP = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.BOOLEAN);
    /** Whether somebody of nickel is just taking it somewhere else, and whether it has become stronger from that. */
    private static final EntityDataAccessor<Boolean> TRAVELS = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(ForceField.class, EntityDataSerializers.BOOLEAN);
    /** How much more it can take then. */
    public static final float CHARGE = 10;
    /** Blocks per tick on its way to another place, ticks that takes at least and at most, and how high it swings on the way. */
    private static final double PACE = 0.75, SWING = 0.9;
    private static final int SOONEST = 5, LATEST = 12;
    /** Ticks for it to turn around on the way. */
    private static final int TURN = 7;

    /** Who looks at the world from this side of the connection. Set by the client. */
    public static Supplier<Player> viewer = () -> null;

    private float strength = 1;
    private int left = Integer.MAX_VALUE, ended, movedAt = -100;
    @Nullable
    private DamageSource lastSource;
    private long lastHit;
    /** The rod of a nickel one that holds it, or is on its way to do that. */
    @Nullable
    private NickelRod holder;
    /** The rods of copper ones that sit on its corners, or are on their way there. */
    private final LentRod[] guards = new LentRod[8];
    private Vec3 start = Vec3.ZERO;
    private AABB goal = new AABB(Vec3.ZERO, Vec3.ZERO);
    private int flown, flight, settledAt;
    // Clients
    @Nullable
    private Vec3 sent;
    private Vector3f half = new Vector3f(0.5F), halfO = this.half;
    private final Fade flash = new Fade(0.14F, 0), blue = new Fade(0.09F, 0);
    private Direction seen = Direction.UP, turnedFrom = Direction.UP;
    private int turnedAt = -100;
    private boolean travelled;

    public ForceField(EntityType<? extends ForceField> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    private ForceField(Mob master, AABB box, byte side, float health) {
        this(Content.FORCE_FIELD.get(), master.level());
        this.entityData.set(MASTER, master.getId());
        this.entityData.set(SIDE, side);
        this.entityData.set(HEALTH, health);
        this.strength = health;
        this.fit(box);
        this.setOldPosAndRot();
    }

    /** A cube around its master that goes wherever that goes. */
    static ForceField bubble(ServerLevel level, Mob master, double size, float health) {
        return spring(level, new ForceField(master, around(master, size), BUBBLE, health));
    }

    static ForceField wall(ServerLevel level, Mob master, AABB sheet, Direction side, float health) {
        return spring(level, new ForceField(master, sheet, (byte) side.ordinal(), health));
    }

    /** One of the walls around somebody whom a sign has trapped. It has no master, and nobody else notices it. */
    static ForceField trap(ServerLevel level, LivingEntity prisoner, AABB sheet, Direction side, float health, int ticks) {
        ForceField field = new ForceField(Content.FORCE_FIELD.get(), level);
        field.entityData.set(SIDE, (byte) side.ordinal());
        field.entityData.set(HEALTH, field.strength = health);
        field.entityData.set(FOE, prisoner.getId());
        field.entityData.set(TRAP, true);
        field.fit(sheet);
        field.setOldPosAndRot();
        field.left = ticks;
        level.addFreshEntity(field);
        field.shove(Vec3.ZERO);
        return field;
    }

    private static ForceField spring(ServerLevel level, ForceField field) {
        level.addFreshEntity(field);
        field.playSound(Content.CONSTANTAN_SPRING.get(), 1.1F, 0.95F + level.random.nextFloat() * 0.1F);
        field.shove(Vec3.ZERO);
        return field;
    }

    private static AABB around(Entity master, double size) {
        return AABB.ofSize(master.position().add(0, size / 2, 0), size, size, size);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HALF, new Vector3f(0.5F));
        builder.define(MASTER, -1);
        builder.define(FOE, -1);
        builder.define(LID, -1);
        builder.define(OFFSET, new Vector3f());
        builder.define(HEALTH, 1F);
        builder.define(SIDE, BUBBLE);
        builder.define(STATE, (byte) 0);
        builder.define(TRAP, false);
        builder.define(TRAVELS, false);
        builder.define(CHARGED, false);
    }

    // Its shape. Where it is counts from its middle.

    private void fit(AABB box) {
        Vector3f half = new Vector3f((float) box.getXsize() / 2, (float) box.getYsize() / 2, (float) box.getZsize() / 2);
        if (!half.equals(this.entityData.get(HALF))) this.entityData.set(HALF, half);
        this.setPos(box.getCenter());
    }

    @Override
    protected AABB makeBoundingBox() {
        Vector3f half = this.entityData.get(HALF);
        return new AABB(this.getX() - half.x, this.getY() - half.y, this.getZ() - half.z, this.getX() + half.x, this.getY() + half.y, this.getZ() + half.z);
    }

    public boolean isBubble() {
        return this.entityData.get(SIDE) == BUBBLE;
    }

    /** Which side of a cage it is. */
    public Direction side() {
        return Direction.values()[Math.min(this.entityData.get(SIDE), 5)];
    }

    /** Moves it there, or makes it larger or smaller. Whoever is in the way comes along. */
    void place(AABB box) {
        Vec3 before = this.position();
        this.fit(box);
        this.carryAlong(this.position().subtract(before));
    }

    /** From now on it stays where it is next to that one, wherever that goes. */
    void hangFrom(ForceField lid) {
        if (lid == this) return;
        this.entityData.set(OFFSET, this.position().subtract(lid.position()).toVector3f());
        this.entityData.set(LID, lid.getId());
    }

    // What those of nickel do with it

    /** Whether one of them has sent out a rod to it. */
    boolean isReserved() {
        return this.holder != null && this.holder.isBoundFor(this);
    }

    /** Whether one of them has got hold of it. */
    boolean isHeld() {
        return this.isReserved() && this.holder.isAttached();
    }

    void reserve(NickelRod rod) {
        this.holder = rod;
    }

    void release() {
        if (this.isReserved()) this.holder.comeHome();
        this.holder = null;
    }

    /** Whether it is on its way to another place. It does not stop anybody until it is there. */
    public boolean isTravelling() {
        return this.entityData.get(TRAVELS);
    }

    /** For how long it has been where it is. */
    int settled() {
        return this.isTravelling() ? 0 : this.tickCount - this.settledAt;
    }

    /** Swings over to another place, and turns around on the way if it has to. */
    void travel(AABB sheet, Direction side) {
        Vec3 way = sheet.getCenter().subtract(this.position());
        if (side == this.side() && way.lengthSqr() < 0.01) return;
        this.start = this.position();
        this.goal = sheet;
        this.flown = 0;
        this.flight = Mth.clamp((int) (way.length() / PACE), SOONEST, LATEST);
        this.entityData.set(TRAVELS, true);
        this.entityData.set(SIDE, (byte) side.ordinal());
        this.fit(sheet.move(this.start.subtract(sheet.getCenter())));
    }

    private void fly(ServerLevel level) {
        double share = Math.min(++this.flown / (double) this.flight, 1), eased = share * share * (3 - 2 * share);
        Vec3 end = this.goal.getCenter(), at = this.start.lerp(end, eased).add(0, Math.sin(share * Math.PI) * SWING, 0);
        this.fit(share >= 1 ? this.goal : this.goal.move(at.subtract(end)));
        if (share < 1) return;
        this.entityData.set(TRAVELS, false);
        this.settledAt = this.movedAt = this.tickCount;
        this.charge(level);
        this.shove(this.inwards());
    }

    /** Whoever is in its way when it gets there should be on the inside of it. */
    private Vec3 inwards() {
        return Vec3.atLowerCornerOf(this.side().getNormal()).scale(-0.01);
    }

    public boolean isCharged() {
        return this.entityData.get(CHARGED);
    }

    /** What a nickel one has had its hands on can take more. Only once, or there would be no end to it. */
    void charge(ServerLevel level) {
        if (this.isCharged() || !this.stands()) return;
        this.entityData.set(CHARGED, true);
        this.strength += CHARGE;
        this.entityData.set(HEALTH, this.health() + CHARGE);
        level.broadcastEntityEvent(this, FLASH);
        AABB box = this.getBoundingBox();
        level.sendParticles(Glint.glow(Arms.PUSH, 0xD8E2FF, 0.9F), this.getX(), this.getY(), this.getZ(), 16, box.getXsize() * 0.3, box.getYsize() * 0.3, box.getZsize() * 0.3, 0.05);
        this.playSound(Content.NICKEL_CHARGE.get(), 1, 1.35F + this.random.nextFloat() * 0.1F);
    }

    /** How blue it looks from that. */
    public float blue(float partialTick) {
        return this.blue.get(partialTick);
    }

    private Glint glint(float size) {
        return this.isCharged() ? Glint.glow(Arms.PUSH, 0xD8E2FF, size) : Glint.flame(Metal.CONSTANTAN, size);
    }

    // What those of copper do for it

    public int corners() {
        return this.isBubble() ? 8 : 4;
    }

    /** Which way something on this corner points: away from the middle. */
    public Vec3 outwards(int corner) {
        double one = (corner & 1) == 0 ? -1 : 1, two = (corner & 2) == 0 ? -1 : 1, three = (corner & 4) == 0 ? -1 : 1;
        if (this.isBubble()) return new Vec3(one, two, three).normalize();
        return (switch (this.side().getAxis()) {
            case X -> new Vec3(0, one, two);
            case Y -> new Vec3(one, 0, two);
            case Z -> new Vec3(one, two, 0);
        }).normalize();
    }

    /** Where this corner is, seen from its middle. */
    private Vec3 corner(int corner, Vector3f half) {
        Vec3 way = this.outwards(corner);
        return new Vec3(Math.signum(way.x) * half.x, Math.signum(way.y) * half.y, Math.signum(way.z) * half.z);
    }

    Vec3 corner(int corner) {
        return this.position().add(this.corner(corner, this.entityData.get(HALF)));
    }

    /** A corner on which there is nothing yet, or -1. The upper ones come first. */
    int freeCorner() {
        int best = -1;
        for (int corner = 0; corner < this.corners(); corner++) {
            if ((this.guards[corner] == null || !this.guards[corner].isBoundFor(this)) && (best < 0 || this.outwards(corner).y > this.outwards(best).y)) best = corner;
        }
        return best;
    }

    void reserve(LentRod rod, int corner) {
        this.guards[corner] = rod;
    }

    /** The one that takes a hit there instead of it, if there is any. */
    @Nullable
    private LentRod guard(Vec3 at) {
        LentRod best = null;
        for (int corner = 0; corner < this.corners(); corner++) {
            LentRod rod = this.guards[corner];
            if (rod == null || !rod.isBoundFor(this) || !rod.isGuarding()) continue;
            if (best == null || rod.distanceToSqr(at) < best.distanceToSqr(at)) best = rod;
        }
        return best;
    }

    // Moving somebody

    private void carryAlong(Vec3 moved) {
        if (moved.lengthSqr() < 1.0E-6) return;
        this.movedAt = this.tickCount;
        this.shove(moved);
    }

    // Whom it stops

    public boolean stands() {
        return !this.isRemoved() && this.entityData.get(STATE) == 0;
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    @Nullable
    public Mob master() {
        return this.level().getEntity(this.entityData.get(MASTER)) instanceof Mob mob && mob instanceof MetalMob ? mob : null;
    }

    public float health() {
        return this.entityData.get(HEALTH);
    }

    /** The same for what they have shot. */
    @Override
    public boolean stops(Entity entity) {
        if (this.entityData.get(TRAP)) return this.stands() && this.holds(entity instanceof Projectile shot ? shot.getOwner() : entity);
        Mob master = this.master();
        if (!this.stands() || this.isTravelling() || master == null || entity == master || entity.isSpectator()) return false;
        if (entity instanceof Projectile shot) return shot.getOwner() == null ? !Bond.spares(shot, master) : this.stops(shot.getOwner());
        for (Entity passenger : entity.getPassengers()) if (this.stops(passenger)) return true;
        if (!(entity instanceof LivingEntity living)) return false;
        // Both sides have to agree about players, as those move on their own computers.
        if (living instanceof Player player) return !Bond.protects(master, player) && master.canAttack(player) && (Bond.of(master) == null || player.getId() == this.entityData.get(FOE));
        // Clients only have to guess whether an arrow gets stuck.
        return this.level().isClientSide ? Bond.of(master) == null != living instanceof Enemy : BronzeFlicker.isEnemy(master, living);
    }

    private boolean holds(@Nullable Entity entity) {
        if (entity == null) return false;
        if (entity.getId() == this.entityData.get(FOE)) return !entity.isSpectator();
        for (Entity passenger : entity.getPassengers()) if (this.holds(passenger)) return true;
        return false;
    }

    /** Whether somebody it stops is right at it. */
    boolean touches(LivingEntity living) {
        return this.getBoundingBox().inflate(0.35, this.plunges() ? 0.35 : 0, 0.35).intersects(living.getBoundingBox()) && this.stops(living);
    }

    /** Whether one of them is moving this player around right now. Wherever that puts them is fine, also if it is inside of a wall. */
    public static boolean isMoving(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(ForceField.class, player.getBoundingBox().inflate(2.5), field -> field.tickCount - field.movedAt < 15 && field.stops(player)).isEmpty();
    }

    /** Whether it is up to this side of the connection where somebody goes. */
    private boolean moves(Entity entity) {
        Entity driver = entity instanceof Player ? entity : entity.getControllingPassenger();
        return driver instanceof Player player ? player.isLocalPlayer() : !this.level().isClientSide;
    }

    private boolean plunges() {
        return this.isBubble() && this.master() instanceof ConstantanFlicker flicker && flicker.plunges();
    }

    /** Takes along whoever is in its way. */
    private void shove(Vec3 moved) {
        if (!this.stands()) return;
        AABB box = this.getBoundingBox();
        if (moved.y > 0 && this.isBubble() && this.master() instanceof ConstantanFlicker flicker && flicker.pulls()) this.lift(box, moved.y);
        for (Entity entity : this.level().getEntities(this, box)) {
            if (entity.isPassenger() || entity instanceof Projectile || !this.moves(entity) || !this.stops(entity)) continue;
            Vec3 to = this.wayOut(box, entity.getBoundingBox(), moved);
            if (to == null) continue;
            // Into the ground nothing stops them but the one who comes after them.
            if (this.plunges()) entity.setPos(entity.position().add(to));
            else if (this.isBubble()) this.press(entity, to);
            else entity.move(MoverType.SHULKER, to);
            Vec3 now = entity.getDeltaMovement(), way = moved.lengthSqr() < 1.0E-6 ? to : moved;
            // Whoever is pushed over an edge flies on.
            entity.setDeltaMovement(carry(now.x, way.x), now.y, carry(now.z, way.z));
            entity.hasImpulse = true;
        }
    }

    /** Whoever it has buried comes up out of the ground behind it, like a cork. */
    private void lift(AABB box, double rise) {
        for (Entity entity : this.level().getEntities(this, box.expandTowards(0, -3, 0))) {
            if (entity.isPassenger() || entity instanceof Projectile || !this.moves(entity) || !this.stops(entity)) continue;
            if (entity.getY() > box.minY || this.level().noBlockCollision(entity, entity.getBoundingBox().deflate(1.0E-3))) continue;
            entity.setPos(entity.getX(), entity.getY() + rise, entity.getZ());
            entity.setDeltaMovement(0, 0.08, 0);
            entity.resetFallDistance();
        }
    }

    private static double carry(double has, double gets) {
        return Math.abs(gets) < 0.001 ? has * 0.5 : gets > 0 ? Math.max(has, gets) : Math.min(has, gets);
    }

    /** The shortest way that gets somebody out of it: ahead of it, unless they are behind it already. */
    @Nullable
    private Vec3 wayOut(AABB box, AABB other, Vec3 moved) {
        Vec3 off = other.getCenter().subtract(box.getCenter());
        Vec3 way = this.plunges() ? moved.multiply(0, 1, 0) : this.isBubble() ? moved.multiply(1, 0, 1) : moved;
        if (way.lengthSqr() > 1.0E-6 && (this.isBubble() ? way.dot(off) > -0.2 * way.length() : true)) {
            way = way.normalize();
            double far = Double.MAX_VALUE;
            for (Direction.Axis axis : Direction.Axis.values()) {
                double pace = way.get(axis);
                if (Math.abs(pace) < 1.0E-4) continue;
                far = Math.min(far, (pace > 0 ? box.max(axis) - other.min(axis) : other.max(axis) - box.min(axis)) / Math.abs(pace));
            }
            return far <= 0 ? null : way.scale(far + 0.001);
        }
        Vec3 best = null;
        for (Direction out : Direction.values()) {
            if (this.isBubble() ? out.getAxis().isVertical() : out.getAxis() != this.side().getAxis()) continue;
            Direction.Axis axis = out.getAxis();
            double far = out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(axis) - other.min(axis) : other.max(axis) - box.min(axis);
            if (best == null || far * far < best.lengthSqr()) best = Vec3.atLowerCornerOf(out.getNormal()).scale(far + 0.001);
        }
        return best;
    }

    /** Over steps, and into walls. */
    private void press(Entity entity, Vec3 to) {
        AABB there = entity.getBoundingBox().move(to).deflate(1.0E-5);
        double up = 0;
        if (!this.level().noBlockCollision(entity, there)) {
            for (double step : STEPS) {
                if (!this.level().noBlockCollision(entity, there.move(0, step, 0))) continue;
                up = step;
                break;
            }
        }
        entity.setPos(entity.getX() + to.x, entity.getY() + up, entity.getZ() + to.z);
    }

    @Override
    public boolean canBeCollidedWith() {
        return this.stands();
    }

    @Override
    public boolean isPickable() {
        if (!this.stands()) return false;
        Player viewer = this.level().isClientSide ? ForceField.viewer.get() : null;
        return viewer == null || this.stops(viewer);
    }

    @Override
    public boolean canBeHitByProjectile() {
        return this.stands();
    }

    // Hits

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || !this.stands() || amount <= 0) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.shatter(level);
            return true;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && Combat.spares(this.master(), attacker)) return false;
        // A blast reaches both the one behind it and itself, but that is still a single blast.
        if (source == this.lastSource && level.getGameTime() == this.lastHit) return true;
        this.lastSource = source;
        this.lastHit = level.getGameTime();
        Vec3 at = this.nearest(source.getSourcePosition());
        if (source.is(Content.CANNOT_HURT_FORCE_FIELDS)) {
            level.sendParticles(this.glint(0.6F), at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.01);
            return false;
        }
        Mob master = this.master();
        if (attacker instanceof LivingEntity living && master != null) master.setLastHurtByMob(living);
        LentRod guard = this.guard(at);
        if (guard != null) {
            guard.takeHit(level);
            level.broadcastEntityEvent(this, FLASH);
            return true;
        }
        this.entityData.set(HEALTH, this.health() - amount);
        level.sendParticles(this.glint(0.8F), at.x, at.y, at.z, 7, 0.2, 0.2, 0.2, 0.05);
        if (this.health() <= 0) {
            this.shatter(level);
            return true;
        }
        level.broadcastEntityEvent(this, FLASH);
        // The closer it is to its end, the higher it sounds.
        this.playSound(Content.CONSTANTAN_HIT.get(), 1, 0.9F + 0.4F * (1 - this.health() / this.strength) + this.random.nextFloat() * 0.06F);
        return true;
    }

    /** Buckets and the like are for the one inside. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        Mob master = this.master();
        return this.isBubble() && master != null ? player.interactOn(master, hand) : InteractionResult.PASS;
    }

    Vec3 nearest(@Nullable Vec3 from) {
        AABB box = this.getBoundingBox();
        if (from == null) return box.getCenter();
        return new Vec3(Mth.clamp(from.x, box.minX, box.maxX), Mth.clamp(from.y + 1, box.minY, box.maxY), Mth.clamp(from.z, box.minZ, box.maxZ));
    }

    private void shatter(ServerLevel level) {
        this.end(State.BROKEN);
        this.playSound(Content.CONSTANTAN_SHATTER.get(), 1.3F, 0.95F + this.random.nextFloat() * 0.1F);
        switch (this.master()) {
            case ConstantanFlicker flicker -> flicker.onShattered();
            case ConstantanBlaze blaze -> blaze.onShattered(this);
            case null, default -> {
            }
        }
    }

    /** It is no longer needed. */
    void fade() {
        this.end(State.FADES);
    }

    private void end(State state) {
        if (!this.stands()) return;
        this.entityData.set(STATE, (byte) state.ordinal());
        this.ejectPassengers();
    }

    /** It stands for this many ticks more, unless somebody asks for it again. */
    void last(int ticks) {
        this.left = ticks;
    }

    public static void listen(IEventBus bus) {
        // Blows and blasts that would reach through it, but not what somebody has shot past it.
        bus.addListener(EventPriority.HIGH, (LivingIncomingDamageEvent event) -> {
            DamageSource source = event.getSource();
            LivingEntity victim = event.getEntity();
            Vec3 from = source.getSourcePosition(), to = Combat.center(victim);
            Entity attacker = source.getEntity();
            if (from == null || attacker == null || attacker == victim || event.getAmount() <= 0 || !(victim.level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            if (source.getDirectEntity() == attacker) from = Combat.center(attacker);
            if (from.distanceToSqr(to) > 64 * 64) return;
            for (ForceField field : level.getEntitiesOfClass(ForceField.class, new AABB(from, to).inflate(0.2), field -> field.master() != attacker)) {
                AABB box = field.getBoundingBox();
                if (box.contains(from) || box.clip(from, to).isEmpty() || !field.stops(attacker)) continue;
                field.hurt(source, event.getAmount());
                event.setCanceled(true);
                return;
            }
        });
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            Mob master = this.master();
            if (!this.stands()) {
                if (++this.ended > LEFTOVER) this.discard();
                return;
            }
            boolean trap = this.entityData.get(TRAP);
            if (--this.left <= 0 || (trap ? !(level.getEntity(this.entityData.get(FOE)) instanceof LivingEntity prisoner) || !prisoner.isAlive() : master == null || !master.isAlive())) {
                this.fade();
                return;
            }
            if (trap) return;
            LivingEntity foe = master.getTarget();
            this.entityData.set(FOE, foe instanceof Player ? foe.getId() : -1);
            if (this.isTravelling()) this.fly(level);
            else this.follow(master);
            return;
        }
        this.flash.tick(0);
        this.blue.tick(this.isCharged() ? 1 : 0);
        this.halfO = this.half;
        this.half = new Vector3f(this.entityData.get(HALF));
        if (!this.stands()) {
            this.ended++;
            return;
        }
        // Whoever it has sprung up around.
        if (this.tickCount == 1) this.shove(Vec3.ZERO);
        Vec3 before = this.position();
        if (this.isBubble()) this.follow(this.master());
        else if (this.sent != null) {
            // News of each wall may arrive at a different time, but those that belong together move together.
            Vec3 lid = this.level().getEntity(this.entityData.get(LID)) instanceof ForceField field ? field.sent : null;
            this.setPos(lid != null ? lid.add(new Vec3(this.entityData.get(OFFSET))) : this.sent);
            this.carryAlong(this.position().subtract(before));
            if (this.travelled && !this.isTravelling()) this.shove(this.inwards());
            this.travelled = this.isTravelling();
        }
    }

    /** Clients see its master a little later than the server does, so there it is around the one that they see. */
    private void follow(@Nullable Mob master) {
        if (this.isBubble() && master != null) this.place(around(master, this.entityData.get(HALF).x * 2));
    }

    // Whoever is squeezed in between the walls hangs from the one at the top, so that they move together

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        move.accept(rider, this.getX(), this.getBoundingBox().minY - Cage.MARGIN - rider.getBbHeight(), this.getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        return rider.position();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    // Clients

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (HALF.equals(data)) this.setBoundingBox(this.makeBoundingBox());
        if (!SIDE.equals(data) || !this.level().isClientSide || this.isBubble() || this.side() == this.seen) return;
        // The first news of that is where it has sprung up.
        this.turnedFrom = this.tickCount == 0 ? this.side() : this.seen;
        this.turnedAt = this.tickCount;
        this.seen = this.side();
    }

    @Override
    public void recreateFromPacket(net.minecraft.network.protocol.game.ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        this.sent = new Vec3(packet.getX(), packet.getY(), packet.getZ());
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.sent = new Vec3(x, y, z);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == FLASH) this.flash.set(1);
        else super.handleEntityEvent(event);
    }

    public float flash(float partialTick) {
        return this.flash.get(partialTick);
    }

    /** Half of its size in every direction. */
    public Vector3f half(float partialTick) {
        // Nobody has seen it any smaller yet.
        return this.tickCount <= 1 ? new Vector3f(this.entityData.get(HALF)) : new Vector3f(this.halfO).lerp(this.half, partialTick);
    }

    /** Its middle, wherever that is drawn: a shield is around the one inside of it. */
    public Vec3 middle(float partialTick) {
        Entity master = this.isBubble() && this.stands() ? this.master() : null;
        return master == null ? this.getPosition(partialTick) : master.getPosition(partialTick).add(0, this.half(partialTick).y, 0);
    }

    /** How far it still has to turn on its way to another side. */
    public Quaternionf turn(float partialTick) {
        float left = 1 - Mth.clamp((this.tickCount - this.turnedAt + partialTick) / TURN, 0, 1);
        if (this.isBubble() || left <= 0 || this.turnedFrom.getAxis() == this.side().getAxis()) return new Quaternionf();
        return new Quaternionf().slerp(new Quaternionf().rotationTo(this.side().step(), this.turnedFrom.step()), left * left * (3 - 2 * left));
    }

    /** Where this corner is drawn, seen from its middle. */
    public Vec3 corner(int corner, float partialTick) {
        return new Vec3(this.turn(partialTick).transform(this.corner(corner, this.half(partialTick)).toVector3f()));
    }

    /** Ticks since it came to its end. */
    public float ended(float partialTick) {
        return this.stands() ? 0 : this.ended + partialTick;
    }

    /** From 0 to 1, how much it has been through. */
    public float damage() {
        float full = (this.isBubble() ? ConstantanFlicker.SHIELD : ConstantanBlaze.WALL) + (this.isCharged() ? CHARGE : 0);
        return this.health() <= 0 ? 1 : 1 - Math.min(this.health() / full, 1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(0.5);
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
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

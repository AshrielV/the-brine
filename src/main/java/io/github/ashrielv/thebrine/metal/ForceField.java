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
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Pure force: one of the walls of a constantan blaze, or the cube around a constantan Flicker. Whoever is up against its master cannot get
 * through it, and neither can what they shoot, and it takes along whoever is in its way when it moves. For everybody else it is not there.
 */
public class ForceField extends Entity {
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

    /** Who looks at the world from this side of the connection. Set by the client. */
    public static Supplier<Player> viewer = () -> null;

    private float strength = 1;
    private int left = Integer.MAX_VALUE, ended, movedAt = -100;
    @Nullable
    private DamageSource lastSource;
    private long lastHit;
    // Clients
    @Nullable
    private Vec3 sent;
    private Vector3f half = new Vector3f(0.5F), halfO = this.half;
    private final Fade flash = new Fade(0.14F, 0);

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

    /** Whether this one, or what they have shot, cannot get through. */
    public boolean stops(Entity entity) {
        Mob master = this.master();
        if (!this.stands() || master == null || entity == master || entity.isSpectator()) return false;
        if (entity instanceof Projectile shot) return shot.getOwner() == null ? !Bond.spares(shot, master) : this.stops(shot.getOwner());
        for (Entity passenger : entity.getPassengers()) if (this.stops(passenger)) return true;
        if (!(entity instanceof LivingEntity living)) return false;
        // Both sides have to agree about players, as those move on their own computers.
        if (living instanceof Player player) return !Bond.protects(master, player) && master.canAttack(player) && (Bond.of(master) == null || player.getId() == this.entityData.get(FOE));
        // Clients only have to guess whether an arrow gets stuck.
        return this.level().isClientSide ? Bond.of(master) == null != living instanceof Enemy : BronzeFlicker.isEnemy(master, living);
    }

    /** Whether somebody it stops is right at it. */
    boolean touches(LivingEntity living) {
        return this.getBoundingBox().inflate(0.35, 0, 0.35).intersects(living.getBoundingBox()) && this.stops(living);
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

    /** Takes along whoever is in its way. */
    private void shove(Vec3 moved) {
        if (!this.stands()) return;
        AABB box = this.getBoundingBox();
        for (Entity entity : this.level().getEntities(this, box)) {
            if (entity.isPassenger() || entity instanceof Projectile || !this.moves(entity) || !this.stops(entity)) continue;
            Vec3 to = this.wayOut(box, entity.getBoundingBox(), moved);
            if (to == null) continue;
            if (this.isBubble()) this.press(entity, to);
            else entity.move(MoverType.SHULKER, to);
            Vec3 now = entity.getDeltaMovement(), way = moved.lengthSqr() < 1.0E-6 ? to : moved;
            // Whoever is pushed over an edge flies on.
            entity.setDeltaMovement(carry(now.x, way.x), now.y, carry(now.z, way.z));
            entity.hasImpulse = true;
        }
    }

    private static double carry(double has, double gets) {
        return Math.abs(gets) < 0.001 ? has * 0.5 : gets > 0 ? Math.max(has, gets) : Math.min(has, gets);
    }

    /** The shortest way that gets somebody out of it: ahead of it, unless they are behind it already. */
    @Nullable
    private Vec3 wayOut(AABB box, AABB other, Vec3 moved) {
        Vec3 off = other.getCenter().subtract(box.getCenter());
        Vec3 way = this.isBubble() ? moved.multiply(1, 0, 1) : moved;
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
            level.sendParticles(Glint.flame(Metal.CONSTANTAN, 0.6F), at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.01);
            return false;
        }
        Mob master = this.master();
        if (attacker instanceof LivingEntity living && master != null) master.setLastHurtByMob(living);
        this.entityData.set(HEALTH, this.health() - amount);
        level.sendParticles(Glint.flame(Metal.CONSTANTAN, 0.8F), at.x, at.y, at.z, 7, 0.2, 0.2, 0.2, 0.05);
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

    private Vec3 nearest(@Nullable Vec3 from) {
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
        if (this.level() instanceof ServerLevel) {
            Mob master = this.master();
            if (!this.stands()) {
                if (++this.ended > LEFTOVER) this.discard();
                return;
            }
            if (master == null || !master.isAlive() || --this.left <= 0) {
                this.fade();
                return;
            }
            LivingEntity foe = master.getTarget();
            this.entityData.set(FOE, foe instanceof Player ? foe.getId() : -1);
            this.follow(master);
            return;
        }
        this.flash.tick(0);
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

    /** Ticks since it came to its end. */
    public float ended(float partialTick) {
        return this.stands() ? 0 : this.ended + partialTick;
    }

    /** From 0 to 1, how much it has been through. */
    public float damage() {
        return this.entityData.get(HEALTH) <= 0 ? 1 : 1 - Math.min(this.entityData.get(HEALTH) / (this.isBubble() ? ConstantanFlicker.SHIELD : ConstantanBlaze.WALL), 1);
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

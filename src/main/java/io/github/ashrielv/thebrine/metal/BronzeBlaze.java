package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Quaternionf;

/**
 * Would rather have others fight. Its clang puts every monster around under its command, and if those are not enough, it sends its rods to
 * raise some more. A tame one scares monsters away instead, and what it raises is on the side of its owner.
 */
public class BronzeBlaze extends MetalBlaze {
    /** How many it wants under its command. */
    public static final int WANTED = 10;
    /** When its rods meet, and how long the whole gesture takes. */
    public static final int CLANG = 12, CALL_END = 28;
    /** The bell: ticks from one stroke to the next one, how many there are, when the first rod leaves, and ticks from one of those to the next one. */
    public static final int STROKE = 11, STROKES = 4, RELEASE = STROKE * STROKES + 4, APART = 3;
    /** The two rods that it conducts with. They are the last ones to leave. */
    public static final int BATON = 0;
    private static final int[] LEAVE = {8, 10, 9, 11, 4, 6, 5, 7, 2, 3, 0, 1};
    /** How far its clang is heard, up to where they follow it, and how far away a tame one scares monsters. */
    private static final double HEARD = 24, LEASH = 44, SCARES = 14;
    /** How far it wants to be from everybody who is up against it. */
    private static final double SAFE = 8, NEAR = 11, FAR = 19;
    private static final int CALL_REST = 40, SCARE_REST = 200, TOLL_REST = 200;
    /** Ticks after a fight until everybody may go. */
    private static final int PEACE = 100;
    private static final double SOUND_PACE = 1.1;
    private static final EntityDataAccessor<Boolean> COMMANDING = SynchedEntityData.defineId(BronzeBlaze.class, EntityDataSerializers.BOOLEAN);

    /** Somebody whom the sound will reach in so many ticks. */
    private static final class Listener {
        private final Mob mob;
        private int ticks;

        private Listener(Mob mob, int ticks) {
            this.mob = mob;
            this.ticks = ticks;
        }
    }

    private final List<Mob> ranks = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private final List<BronzeRod> rods = new ArrayList<>();
    private final Phalanx phalanx = new Phalanx();
    private int callRest, tollRest = 20, quiet, side = 1, quota, raisings;
    // Clients
    private final Rods.Arrival[] arrivals = new Rods.Arrival[RODS];

    public BronzeBlaze(EntityType<? extends BronzeBlaze> type, Level level) {
        super(type, level, Metal.BRONZE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COMMANDING, false);
    }

    /** Whether there is anybody who does what it wants. */
    public boolean isCommanding() {
        return this.entityData.get(COMMANDING);
    }

    /** Those under its command, for the tests. */
    public List<Mob> ranks() {
        return List.copyOf(this.ranks);
    }

    // Whom it calls

    private Stream<Mob> around(double range) {
        AABB box = this.getBoundingBox().inflate(range, range / 2, range);
        return this.level().getEntitiesOfClass(Mob.class, box, mob -> mob != this && mob.isAlive() && !mob.isNoAi() && this.distanceTo(mob) < range).stream();
    }

    private boolean isNew(Mob mob) {
        return Orders.of(mob) == null && this.listeners.stream().noneMatch(listener -> listener.mob == mob);
    }

    /** Whether this one would do what it says. */
    private boolean obeys(Mob mob) {
        if (mob.getType().is(Content.CANNOT_BE_COMMANDED) || mob instanceof BronzeBlaze) return false;
        if (!this.isWild()) return mob instanceof BronzeFlicker && Bond.befriends(this, mob);
        // Those who want nothing from anybody are left alone.
        boolean calm = mob instanceof NeutralMob && mob.getTarget() == null;
        return mob instanceof Enemy && !calm && Bond.of(mob) == null && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    private List<Mob> recruits() {
        return this.around(HEARD).filter(mob -> this.isNew(mob) && this.obeys(mob)).toList();
    }

    /** The monsters that a tame one can scare away from its owner. */
    private List<Mob> intruders() {
        return this.isWild() ? List.of() : this.around(SCARES).filter(mob -> mob instanceof Enemy && BronzeFlicker.isEnemy(this, mob) && !Fear.isAfraid(mob)).toList();
    }

    private int missing() {
        long coming = this.rods.stream().filter(BronzeRod::isExpecting).count() + this.listeners.stream().filter(listener -> this.obeys(listener.mob)).count();
        return WANTED - this.ranks.size() - (int) coming;
    }

    private int freeRod() {
        for (int rod : LEAVE) if (!this.isSpecial(rod)) return rod;
        return -1;
    }

    // While there is somebody to fight

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.isReady()) {
            if (this.callRest <= 0 && !(this.recruits().isEmpty() && this.intruders().isEmpty())) this.moves.start(Move.CALL);
            else if (this.tollRest <= 0 && this.missing() > 0 && this.freeRod() >= 0) this.moves.start(Move.TOLL);
        }
        LivingEntity near = this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SAFE, 4, SAFE), other -> BronzeFlicker.isEnemy(this, other))
                .stream().min(Comparator.comparingDouble(this::distanceTo)).orElse(null);
        if (this.random.nextInt(140) == 0) this.side = -this.side;
        if (near != null && this.distanceTo(near) < SAFE) Footwork.flee(this, near.position(), 1.2);
        else Footwork.hold(this, target, distance, sees, NEAR, FAR, this.moves.is(Move.TOLL) ? 0.35 : 0.8, this.side * 0.5);
    }

    @Override
    protected double hoverHeight() {
        return this.isCommanding() ? 2.6 : super.hoverHeight();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.CALL) {
            if (ticks == CLANG) this.call(level);
            if (ticks >= CALL_END) this.rest(6);
        } else if (move == Move.TOLL) {
            // Each stroke is a little louder.
            if (ticks % STROKE == STROKE / 2 && ticks < STROKE * STROKES) {
                int stroke = ticks / STROKE;
                this.playSound(Content.BRONZE_TOLL.get(), 2 + stroke * 0.5F, 1 - stroke * 0.02F);
                this.jolt();
            }
            if (ticks == RELEASE) this.quota = this.missing();
            if (ticks < RELEASE || (ticks - RELEASE) % APART != 0) return;
            if (this.quota-- <= 0 || !this.release(level)) {
                this.tollRest = TOLL_REST;
                this.rest(20);
            }
        }
    }

    /** The sound flies out to everybody. */
    private void call(ServerLevel level) {
        this.callRest = this.isWild() ? CALL_REST : SCARE_REST;
        this.playSound(Content.BRONZE_CALL.get(), 3, 0.97F + this.random.nextFloat() * 0.06F);
        this.jolt();
        Vec3 from = this.position().add(0, 1.5, 0).add(Vec3.directionFromRotation(0, this.getYHeadRot()).scale(0.6));
        level.sendParticles(Glint.glow(Metal.BRONZE, 2), from.x, from.y, from.z, 9, 0.1, 0.1, 0.1, 0.12);
        for (Mob mob : Stream.concat(this.recruits().stream(), this.intruders().stream()).toList()) {
            int ticks = Mth.clamp((int) (this.distanceTo(mob) / SOUND_PACE), 6, 24);
            this.listeners.add(new Listener(mob, ticks));
            level.getServer().getPlayerList().broadcast(null, from.x, from.y, from.z, 64, level.dimension(),
                    new ClientboundLevelParticlesPacket(new Chime(mob.getId(), ticks), true, from.x, from.y, from.z, 0, 0, 0, 0, 1));
        }
    }

    /** What the sound does to somebody. */
    private void reach(ServerLevel level, Mob mob) {
        if (!mob.isAlive() || mob.level() != level) return;
        if (!this.obeys(mob)) {
            if (!this.isWild()) Fear.strike(level, mob, this.position());
            return;
        }
        if (Orders.of(mob) != null) return;
        this.enlist(mob);
        level.sendParticles(Glint.flame(Metal.BRONZE, 0.9F), mob.getX(), mob.getY() + mob.getBbHeight() + 0.4, mob.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
        level.playSound(null, mob, Content.BRONZE_LIGHT.get(), this.getSoundSource(), 0.7F, 1 + this.random.nextFloat() * 0.2F);
    }

    private void enlist(Mob mob) {
        Orders.give(mob, this);
        this.ranks.add(mob);
        this.entityData.set(COMMANDING, true);
        if (this.getTarget() != null) Orders.direct(mob, this.getTarget());
    }

    // Raising the dead

    private boolean release(ServerLevel level) {
        int rod = this.freeRod();
        Vec3 spot = rod < 0 ? null : this.findSpot(level);
        if (spot == null) return false;
        double around = rod * Mth.HALF_PI + this.tickCount * 0.1;
        Vec3 from = this.position().add(Math.cos(around) * 0.45, rod < 4 ? 1.4 : rod < 8 ? 1.1 : 0.6, Math.sin(around) * 0.45);
        BronzeRod sent = new BronzeRod(this, rod, from, spot);
        this.rods.add(sent);
        this.mark(rod, 0);
        this.entityData.set(COMMANDING, true);
        level.addFreshEntity(sent);
        this.playSound(Content.BRONZE_SEND.get(), 1, 0.85F + this.random.nextFloat() * 0.3F);
        return true;
    }

    /** Some dry ground around it with room for a skeleton, not right under somebody's feet. */
    @Nullable
    private Vec3 findSpot(ServerLevel level) {
        for (int i = 0; i < 40; i++) {
            double around = this.random.nextDouble() * Mth.TWO_PI, far = 2.5 + this.random.nextDouble() * 7;
            BlockPos.MutableBlockPos pos = BlockPos.containing(this.getX() + Math.cos(around) * far, this.getY() + 2, this.getZ() + Math.sin(around) * far).mutable();
            if (!level.isLoaded(pos)) continue;
            for (int down = 0; down < 11; down++, pos.move(0, -1, 0)) {
                if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                Vec3 spot = Vec3.atBottomCenterOf(pos);
                AABB room = AABB.ofSize(spot.add(0, 1.05, 0), 0.6, 1.9, 0.6);
                boolean free = level.noCollision(room) && !level.containsAnyLiquid(room) && this.rods.stream().noneMatch(rod -> rod.position().distanceToSqr(spot) < 1.2)
                        && level.getEntitiesOfClass(LivingEntity.class, room.inflate(0.8)).isEmpty() && (i > 25 || Combat.isClear(this, Combat.center(this), spot.add(0, 0.5, 0)));
                if (free) return spot;
                break;
            }
        }
        return null;
    }

    /** Called by a rod that stands in the ground. */
    @Nullable
    Mob raise(ServerLevel level, Vec3 spot) {
        Bond bond = Bond.of(this);
        Mob mob = bond == null ? EntityType.SKELETON.create(level) : Content.BONE_BLAZE.get().create(level);
        if (mob == null) return null;
        // Next to the rod, if there is room.
        Vec3 at = spot;
        for (int i = 0, first = this.random.nextInt(8); i < 8 && at == spot; i++) {
            double around = (first + i) * Mth.PI / 4;
            Vec3 beside = spot.add(Math.cos(around) * 0.75, 0, Math.sin(around) * 0.75);
            BlockPos ground = BlockPos.containing(beside).below();
            if (level.noCollision(AABB.ofSize(beside.add(0, 1.05, 0), 0.6, 1.9, 0.6)) && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) at = beside;
        }
        mob.moveTo(at.x, at.y, at.z, this.random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        if (bond != null) mob.setData(Content.BOND, new Bond(bond.owner(), Bond.Order.FOLLOW, mob.blockPosition(), 0, Optional.empty()));
        else if (this.raisings++ % 2 == 0) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        }
        Raised.begin(level, mob);
        if (!level.addFreshEntity(mob)) return null;
        this.enlist(mob);
        return mob;
    }

    boolean owns(BronzeRod rod) {
        return this.rods.contains(rod);
    }

    void rejoin(BronzeRod rod) {
        this.rods.remove(rod);
        this.unmark(rod.slot());
        this.playSound(Content.BRONZE_CATCH.get(), 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    // Every tick

    @Override
    protected void serverTick(ServerLevel level) {
        this.callRest--;
        this.tollRest--;
        for (Iterator<Listener> all = this.listeners.iterator(); all.hasNext(); ) {
            Listener listener = all.next();
            if (--listener.ticks > 0) continue;
            all.remove();
            this.reach(level, listener.mob);
        }
        LivingEntity target = this.getTarget();
        this.quiet = target != null && target.isAlive() ? 0 : this.quiet + 1;
        if (this.quiet == PEACE) this.dismiss();
        this.ranks.removeIf(mob -> {
            boolean gone = !mob.isAlive() || mob.isRemoved() || mob.level() != level, strays = !gone && this.distanceTo(mob) > LEASH;
            if (strays && !Raised.is(mob)) mob.removeData(Content.ORDERS);
            return gone || strays && !Raised.is(mob);
        });
        this.rods.removeIf(rod -> {
            if (!rod.isRemoved()) return false;
            this.unmark(rod.slot());
            return true;
        });
        boolean commanding = !this.ranks.isEmpty() || !this.rods.isEmpty();
        if (commanding != this.isCommanding()) this.entityData.set(COMMANDING, commanding);
        if (target != null && this.tickCount % 10 == 0) for (Mob mob : this.ranks) if (!(mob instanceof BronzeFlicker flicker && flicker.isPouncing())) Orders.direct(mob, target);
        this.phalanx.tick(this.ranks.stream().filter(BronzeFlicker.class::isInstance).map(BronzeFlicker.class::cast).toList(), target);
    }

    /** Everybody may go, and what it has raised falls to pieces. */
    private void dismiss() {
        for (BronzeRod rod : this.rods) {
            if (rod.risen() != null) Raised.crumble(rod.risen());
            rod.comeHome();
        }
        for (Mob mob : this.ranks) {
            if (Raised.is(mob)) Raised.crumble(mob);
            else mob.removeData(Content.ORDERS);
        }
        this.ranks.clear();
        this.listeners.clear();
        this.phalanx.disband();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.isDeadOrDying()) this.dismiss();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        // If only its part of the world goes to sleep, the others notice that by themselves.
        if (!this.level().isClientSide && reason.shouldDestroy()) this.dismiss();
        super.remove(reason);
    }

    // Looks

    void arrive(int rod, Vec3 at, Quaternionf turn) {
        this.arrivals[rod] = new Rods.Arrival(at, turn, this.tickCount);
    }

    /** Where this rod was a moment ago, if it has just come back. */
    @Nullable
    public Rods.Arrival arrival(int rod) {
        Rods.Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }

    @Override
    protected float spinSpeed() {
        return this.moves.is(Move.TOLL) ? 0.35F : this.isCommanding() ? 0.75F : 1;
    }
}

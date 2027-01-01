package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.metal.PrismPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * What a seeker does: it finds something by itself, and turns a tether that is on what it holds, so that a powered side of that is in front of it. If the tether can not do the rest from there, it also leans over.
 * A link on one of its sides says which tether that is, and what to look for. It may also be another seeker, with a tether on top of that. Its panel locks each of the two to its own axis.
 */
public class SeekerEntity extends HolderEntity {
    private static final String OWNER = "Owner", LOCK = "Axes", CHOSEN = "Chosen", KNOWN = "Head";
    /** Close enough, in radians, and from where on it stands straight. */
    private static final double AIMED = Math.toRadians(3), STRAIGHT = 1.0E-4;
    /** Ticks until it tries to lean over another side if it does not find anything, and for how long it keeps to that. */
    private static final int OTHER = 40, KEEPS = 200;
    /** Whoever has put it there. */
    @Nullable
    private UUID owner;
    private Lock lock = Lock.NONE;
    /** Whether somebody has set the panel to that, and which tether it has seen last. */
    private boolean chosen;
    @Nullable
    private UUID known;
    /** Until then it does not matter which side would be faster, as that one did not work. */
    private long kept;

    public SeekerEntity(BlockPos pos, BlockState state) {
        super(TetherParts.SEEKER_ENTITY.get(), pos, state);
        this.swivel = Swivel.FLAT;
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    // Its panel

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        Choice<Lock> panel = new Choice<>(Lock.class, List.of(Lock.values()), Component.translatable("the_brine.seeker.lock"), this, new TetherSlot(TetherSlot.MIDDLE), false);
        panel.withCallback(value -> {
            this.lock = panel.get();
            this.chosen = true;
        });
        behaviours.add(panel);
    }

    @SuppressWarnings("unchecked")
    private void showLock() {
        if (this.getBehaviour(Choice.TYPE) instanceof Choice<?> panel) ((Choice<Lock>) panel).set(this.lock);
    }

    public Lock lock() {
        return this.lock;
    }

    /** For tests and the like: as if somebody had chosen that. */
    public void choose(Lock lock) {
        this.lock = lock;
        this.chosen = true;
        this.showLock();
        this.notifyUpdate();
    }

    /**
     * There is a link for this one now. If that has another axis, one of them can take care of the sides and the other one of the height, so both of them only have to turn around their own.
     *
     * @param placed whether somebody has just put the link there, even if it is for the same one as before
     * @return whether the panel says something else now
     */
    boolean meet(ServerLevel level, HolderEntity head, boolean placed) {
        if (head.id().equals(this.known) && !placed) return false;
        this.known = head.id();
        this.setChanged();
        // A turret that points straight away from its tether has to tip over for anything.
        Nozzle nozzle = head instanceof TetherEntity tether ? tether.nozzle(level) : null;
        boolean across = head.mount().top().getAxis() != this.mount().top().getAxis() && (nozzle == null || !nozzle.swivel().isUpright());
        Lock next = across ? Lock.BOTH : this.chosen ? this.lock : Lock.NONE;
        if (across) this.chosen = false;
        if (next == this.lock) return false;
        this.lock = next;
        this.showLock();
        this.notifyUpdate();
        return true;
    }

    /** Whether it may only turn around its own axis, as its own panel says that, or the one of a seeker below it. */
    boolean isLocked(ServerLevel level) {
        if (this.lock.holdsSeeker()) return true;
        SeekerEntity below = this.seeker(level);
        return below != null && below.lock.holdsTether();
    }

    // Its link

    /** At which of its four sides this link is, as it sees that itself, or null if it is at one of its ends. */
    @Nullable
    Direction side(LinkEntity link) {
        Direction side = this.mount().wayBack(link.getBlockState().getValue(TetherLink.FACING));
        return side.getAxis().isHorizontal() ? side : null;
    }

    @Override
    boolean owns(ServerLevel level, LinkEntity link) {
        return link.seeker() == this && this.side(link) != null && this.head(level, link) != null;
    }

    /** What it is about, as long as that is on what it holds. */
    @Nullable
    private HolderEntity head(ServerLevel level, @Nullable LinkEntity link) {
        HolderEntity head = link == null || link.tether() == null ? null : find(level, link.tether());
        return head != null && this.carries(level, head.getBlockPos()) ? head : null;
    }

    @Nullable
    HolderEntity head(ServerLevel level) {
        return this.rig.holds() ? this.head(level, this.link(level)) : null;
    }

    /** The side with the link counts as if it had the strongest signal there is. Without that, it does nothing. */
    @Override
    int sides(ServerLevel level) {
        LinkEntity link = this.rig.holds() ? this.link(level) : null;
        Direction side = link == null ? null : this.side(link);
        return side == null ? 0 : this.signals(level) | FieldOfFire.bit(side);
    }

    @Override
    @Nullable
    Barrel barrel(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head == null ? null : head.barrel(level);
    }

    @Override
    double arm(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head == null ? 0 : this.sight(level, head, 0, true).length() + head.arm(level);
    }

    @Override
    @Nullable
    Vec3 gaze(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head == null ? null : head.gaze(level);
    }

    @Override
    boolean isGripping(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head != null && head.isGripping(level);
    }

    // Every tick

    private Compass sight(ServerLevel level, HolderEntity head, int faces, boolean walls) {
        return Compass.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), head, faces, head instanceof TetherEntity tether ? tether.nozzle(level) : null, this.swivel, this.clearance, walls);
    }

    private boolean isStraight() {
        return Math.abs(this.pose.pitch()) < STRAIGHT;
    }

    /** From now on it leans over another side. Returns whether that is news. */
    private boolean lean(Swivel swivel) {
        if (swivel.equals(this.swivel)) return false;
        this.swivel = swivel;
        this.pose = new Pose(this.pose.yaw(), 0);
        this.way.clear();
        this.clearance = null;
        return true;
    }

    @Override
    Mood think(ServerLevel level, ServerSubLevel ship, int sides, double speed) {
        LinkEntity link = this.link(level);
        HolderEntity head = this.head(level, link);
        if (sides == 0 || link == null || head == null) {
            this.hunt.clear();
            return !this.isHome() && speed > 0 ? Mood.HOMING : Mood.RIGID;
        }
        int faces = head.sides(level);
        // If all of its sides will do, there is always one in front of everything.
        if (faces == 0 || FieldOfFire.hasAll(faces) || speed == 0) {
            this.hunt.clear();
            return faces == 0 ? Mood.LOOSE : speed == 0 ? Mood.STILL : Mood.SPOILT;
        }
        boolean leans = !this.isLocked(level);
        if (this.isStraight()) this.lean(this.sight(level, head, faces, true).wish(leans, null, this.pose));
        this.look(level, ship);
        if (!leans && !this.isStraight()) {
            this.goal = new Pose(this.pose.yaw(), 0);
            return Mood.TURNING;
        }
        Compass sight = this.sight(level, head, faces, link.purpose().walls());
        Vec3 gaze = head.gaze(level);
        if (gaze != null) {
            // The same goes for both of them, or somebody who aims by hand would not get anywhere.
            this.hunt.clear();
            this.goal = this.isStraight() && this.lean(sight.wish(leans, gaze, this.pose)) ? this.pose : sight.follow(sides, gaze, this.pose);
            return Mood.STEERED;
        }
        PrismPower power = head.power(level);
        if (power != null && head.isGripping(level)) {
            Vec3 grip = power.grip(level);
            Pose pose = grip == null ? this.pose : sight.pose(grip, this.pose);
            if (pose != null && (grip == null || sight.mayAim(sides, pose, grip))) {
                this.goal = pose;
                return this.aim(level);
            }
        }
        Quarry quarry = link.quarry();
        if (quarry == null || this.clearance == null) return Mood.SEARCHING;
        Barrel barrel = head.barrel(level);
        UUID owner = barrel == null || barrel.owner() == null ? this.owner : barrel.owner();
        this.goal = this.hunt.tick(level, new Hunt.Look(sight, ship, tower(level, ship), sides, link.purpose(), quarry, link.sieve(), power, barrel == null ? 0 : barrel.speed(), owner, this.clearance, this.pose, this.taken(level), link.bans()));
        long now = level.getGameTime();
        Prey prey = this.hunt.prey();
        if (this.isStraight() && prey != null && now >= this.kept && this.lean(sight.wish(leans, prey.at(level), this.pose))) {
            this.goal = this.pose;
            return Mood.TURNING;
        }
        if (this.isStraight() && prey == null && leans && (now + this.worldPosition.hashCode()) % OTHER == 0 && sight.other() != null) {
            this.lean(sight.other());
            this.kept = now + KEEPS;
        }
        return this.goal != null ? this.aim(level) : this.hunt.isBlocked() ? Mood.BLOCKED : Mood.SEARCHING;
    }

    private Mood aim(ServerLevel level) {
        return this.goal != null && this.rig.off(level, this.worldPosition, this.turned(this.goal)) < AIMED ? Mood.AIMED : Mood.TURNING;
    }

    @Override
    void finish(ServerLevel level, Mood mood) {
        Prey target = this.hunt.prey();
        this.tell(mood, target == null ? null : target.name());
    }

    @Override
    void rest() {
        this.hunt.clear();
    }

    /** Its link does not set off anything, so there is nothing to stop. */
    @Override
    void letGo(ServerLevel level) {
    }

    @Override
    String key() {
        return "the_brine.seeker.";
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString(LOCK, this.lock.name());
        if (clientPacket) return;
        if (this.owner != null) tag.putUUID(OWNER, this.owner);
        if (this.known != null) tag.putUUID(KNOWN, this.known);
        tag.putBoolean(CHOSEN, this.chosen);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        tag.putString(LOCK, this.lock.name());
        tag.putBoolean(CHOSEN, this.chosen);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // It remembers over which side it leans, but not whether it may.
        if (this.isStraight()) this.swivel = Swivel.FLAT;
        this.lock = Lock.NONE;
        for (Lock one : Lock.values()) if (one.name().equals(tag.getString(LOCK))) this.lock = one;
        this.showLock();
        if (clientPacket) return;
        this.owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        this.known = tag.hasUUID(KNOWN) ? tag.getUUID(KNOWN) : null;
        this.chosen = tag.getBoolean(CHOSEN);
    }
}

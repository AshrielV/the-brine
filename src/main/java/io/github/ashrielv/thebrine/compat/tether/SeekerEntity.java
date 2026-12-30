package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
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
 * What a seeker does: it finds something by itself, and turns a tether that is on what it holds, so that a powered side of that is in front of it. Then the tether only has to aim up and down.
 * A link on one of its sides says which tether that is, and what to look for. It may also be another seeker, with a tether on top of that. Its panel says which of the two may turn to the side.
 */
public class SeekerEntity extends HolderEntity {
    private static final String OWNER = "Owner", LOCK = "Lock", CHOSEN = "Chosen", KNOWN = "Known";
    /** Close enough, in radians. */
    private static final double AIMED = Math.toRadians(3);
    /** Whoever has put it there. */
    @Nullable
    private UUID owner;
    private Lock lock = Lock.NONE;
    /** Whether somebody has set the panel to that, and which tether it has seen last. */
    private boolean chosen;
    @Nullable
    private UUID known;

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
     * There is a link for this one now. If that has another axis, it can take care of the height by turning around that, so it does not have to tip over as well.
     *
     * @param placed whether somebody has just put the link there, even if it is for the same one as before
     * @return whether the panel says something else now
     */
    boolean meet(HolderEntity head, boolean placed) {
        if (head.id().equals(this.known) && !placed) return false;
        this.known = head.id();
        this.setChanged();
        boolean across = head.mount().top().getAxis() != this.mount().top().getAxis();
        Lock next = across ? Lock.TETHER : this.chosen ? this.lock : Lock.NONE;
        if (across) this.chosen = false;
        if (next == this.lock) return false;
        this.lock = next;
        this.showLock();
        this.notifyUpdate();
        return true;
    }

    /** Whether it may not turn, as its own panel says that, or the one of a seeker below it that already does the same. */
    boolean isLocked(ServerLevel level) {
        if (this.lock.holdsSeeker()) return true;
        SeekerEntity below = this.seeker(level);
        return below != null && below.lock.holdsTether() && below.mount().top().getAxis() == this.mount().top().getAxis();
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

    /** What it really has to line up, and where that is on what it holds. */
    private record End(HolderEntity holder, BlockPos pos) {
    }

    /** Another seeker that may not turn is like any other block, so then it is about whatever that one is linked to. */
    private End end(ServerLevel level, HolderEntity head) {
        BlockPos pos = head.getBlockPos();
        while (head instanceof SeekerEntity seeker && seeker.isLocked(level)) {
            HolderEntity next = seeker.head(level);
            if (next == null) break;
            pos = pos.relative(seeker.mount().top()).offset(next.getBlockPos().subtract(seeker.rig.first()));
            head = next;
        }
        return new End(head, pos);
    }

    /** The side with the link counts as if it had the strongest signal there is. Without that, or if it may not turn, it does nothing. */
    @Override
    int sides(ServerLevel level) {
        LinkEntity link = this.rig.holds() ? this.link(level) : null;
        Direction side = link == null ? null : this.side(link);
        return side == null || this.isLocked(level) ? 0 : this.signals(level) | FieldOfFire.bit(side);
    }

    @Override
    @Nullable
    Pylon pylon(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head == null ? null : head.pylon(level);
    }

    @Override
    double arm(ServerLevel level) {
        HolderEntity head = this.head(level);
        return head == null ? 0 : this.sight(level, new End(head, head.getBlockPos()), 0).length() + head.arm(level);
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

    private Compass sight(ServerLevel level, End end, int faces) {
        Nozzle nozzle = faces != 0 && end.holder instanceof TetherEntity tether ? tether.railed(level, faces) : null;
        return Compass.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), end.pos, end.holder.mount(), faces, end.holder instanceof SeekerEntity, nozzle);
    }

    @Override
    Mood think(ServerLevel level, ServerSubLevel ship, int sides, double speed) {
        LinkEntity link = this.link(level);
        HolderEntity head = this.head(level, link);
        if (sides == 0 || link == null || head == null) return !this.isHome() && speed > 0 ? Mood.HOMING : link != null && head != null ? Mood.LOCKED : Mood.RIGID;
        End end = this.end(level, head);
        int faces = end.holder.sides(level);
        // If all of its sides will do, there is always one in front of everything.
        if (faces == 0 || FieldOfFire.hasAll(faces) || speed == 0) {
            this.hunt.clear();
            return faces == 0 ? Mood.LOOSE : speed == 0 ? Mood.STILL : Mood.SPOILT;
        }
        this.look(level, ship);
        Compass sight = this.sight(level, end, faces);
        Vec3 gaze = head.gaze(level);
        if (gaze != null) {
            // The same goes for both of them, or somebody who aims by hand would not get anywhere.
            this.hunt.clear();
            this.goal = sight.follow(sides, gaze, this.pose);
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
        UUID owner = power == null || power.pylon().placer() == null ? this.owner : power.pylon().placer();
        this.goal = this.hunt.tick(level, new Hunt.Look(sight, ship, tower(level, ship), sides, link.purpose(), quarry, link.sieve(), power, owner, this.clearance, this.pose));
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
        this.swivel = Swivel.FLAT;
        this.lock = Lock.NONE;
        for (Lock one : Lock.values()) if (one.name().equals(tag.getString(LOCK))) this.lock = one;
        this.showLock();
        if (clientPacket) return;
        this.owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        this.known = tag.hasUUID(KNOWN) ? tag.getUUID(KNOWN) : null;
        this.chosen = tag.getBoolean(CHOSEN);
    }
}

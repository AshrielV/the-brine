package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What a seeker does: it finds something by itself, and turns a tether that is on what it holds, so that a powered side of that is in front of it. Then the tether only has to aim up and down.
 * A link on one of its sides says which tether that is, and what to look for. It may also be another seeker, with a tether on top of that.
 */
public class SeekerEntity extends HolderEntity {
    private static final String OWNER = "Owner";
    /** Close enough, in radians. */
    private static final double AIMED = Math.toRadians(3);
    /** Whoever has put it there. */
    @Nullable
    private UUID owner;

    public SeekerEntity(BlockPos pos, BlockState state) {
        super(TetherParts.SEEKER_ENTITY.get(), pos, state);
        this.swivel = Swivel.FLAT;
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        this.setChanged();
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
    private HolderEntity head(ServerLevel level) {
        return this.rig.holds() ? this.head(level, this.link(level)) : null;
    }

    /** The side with the link counts as if it had a signal. Without that it does nothing. */
    @Override
    int sides(ServerLevel level) {
        LinkEntity link = this.rig.holds() ? this.link(level) : null;
        Direction side = link == null ? null : this.side(link);
        return side == null ? 0 : this.signals(level) | FieldOfFire.bit(side);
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
        return head == null ? 0 : this.sight(level, head, 0).length() + head.arm(level);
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

    private Compass sight(ServerLevel level, HolderEntity head, int faces) {
        return Compass.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), head, faces);
    }

    @Override
    Mood think(ServerLevel level, ServerSubLevel ship, int sides, double speed) {
        LinkEntity link = this.link(level);
        HolderEntity head = this.head(level, link);
        if (sides == 0 || link == null || head == null) return this.isHome() || speed == 0 ? Mood.RIGID : Mood.HOMING;
        int faces = head.sides(level);
        if (faces == 0 || speed == 0) {
            this.hunt.clear();
            return faces == 0 ? Mood.LOOSE : Mood.STILL;
        }
        this.look(level, ship);
        Compass sight = this.sight(level, head, faces);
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
        if (this.owner != null && !clientPacket) tag.putUUID(OWNER, this.owner);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.swivel = Swivel.FLAT;
        if (!clientPacket) this.owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }
}

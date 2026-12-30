package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * How a seeker has to turn so that a powered side of the tether on it is in front of something. It only turns around its own axis, so it does not matter to it how high that is.
 * If none of these sides would go anywhere, as they are all along the axis, it turns the tether so that this only has to turn, and not to tip over.
 *
 * @param own     how the seeker itself is mounted
 * @param home    what it is on, or null
 * @param head    where the pivot of the tether is if nothing has been turned, seen from that of the seeker
 * @param fronts  where its powered sides are then, only around the axis
 * @param mounted how it is mounted itself
 * @param faces   those sides as it knows them
 * @param isFlat  whether it is another seeker, which does not care about the height either
 */
record Compass(BlockPos tether, Mount own, @Nullable ServerSubLevel home, Vec3 head, List<Vec3> fronts, Mount mounted, int faces, boolean isFlat) implements Sight {
    /** So close to the axis, seen from the pivot, everything is always in front of it. */
    private static final double STEEP = 0.05;

    /**
     * @param first   where the block is now that has been right above the seeker
     * @param head    where the tether is, or the other seeker
     * @param mounted how that is mounted
     * @param nozzle  what the tether points with if it is on rails, or null
     */
    static Compass of(BlockPos seeker, Mount own, @Nullable ServerSubLevel home, BlockPos first, BlockPos head, Mount mounted, int faces, boolean isFlat, @Nullable Nozzle nozzle) {
        // One that must not turn only points towards one of its sides.
        int open = nozzle == null || nozzle.rail() == null ? faces : nozzle.rail().only(faces);
        Vec3 pivot = own.wayBack(Vec3.atLowerCornerOf(head.relative(mounted.top()).subtract(first)));
        List<Vec3> fronts = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction there = own.wayBack(mounted.way(side));
            if (FieldOfFire.has(open, side) && there.getAxis().isHorizontal()) fronts.add(Vec3.atLowerCornerOf(there.getNormal()));
        }
        if (fronts.isEmpty()) {
            Direction across = own.wayBack(mounted.top()).getClockWise(Direction.Axis.Y);
            fronts.add(Vec3.atLowerCornerOf(across.getNormal()));
            fronts.add(Vec3.atLowerCornerOf(across.getOpposite().getNormal()));
        }
        // Then it has to be the nozzle that comes in front of the target, as the tether cannot make up for the rest.
        if (nozzle != null) pivot = pivot.add(own.wayBack(mounted.way(nozzle.shift(mounted.wayBack(own.way(fronts.getFirst())), Pose.HOME))));
        return new Compass(seeker, own, home, pivot, List.copyOf(fronts), mounted, open, isFlat);
    }

    // As the seeker sees it, which believes that it is upright, from its pivot

    private static Vec3 turned(Pose pose, Vec3 way) {
        return way.yRot((float) pose.yaw());
    }

    private static Vec3 flat(Vec3 way) {
        return new Vec3(way.x, 0, way.z);
    }

    private static double yaw(Vec3 way) {
        return Math.atan2(way.x, way.z);
    }

    private Vec3 middle() {
        return Vec3.atCenterOf(this.tether.relative(this.own.top()));
    }

    private Vec3 inside(Vec3 real) {
        return this.own.wayBack((this.home == null ? real : this.home.logicalPose().transformPositionInverse(real)).subtract(this.middle()));
    }

    /** Whichever side is the closest one turns there. The tether may be next to the axis, so that side points past the goal at first. */
    private Pose towards(Vec3 goal, Vec3 head, Pose now) {
        Pose best = null;
        double far = flat(goal).length();
        if (far < 1.0E-3) return now;
        for (Vec3 front : this.fronts) {
            double aside = head.x * front.z - head.z * front.x, along = head.x * front.x + head.z * front.z;
            // What is closer than the tether would be behind it.
            if (Math.abs(aside) >= far || Math.sqrt(far * far - aside * aside) <= along) continue;
            Pose pose = new Pose(Swivel.wrap(yaw(goal) - yaw(front) - Math.asin(aside / far)), 0);
            if (best == null || Math.abs(Swivel.wrap(pose.yaw() - now.yaw())) < Math.abs(Swivel.wrap(best.yaw() - now.yaw()))) best = pose;
        }
        return best;
    }

    /** Null if that is closer to the axis than the tether. */
    @Override
    @Nullable
    public Pose pose(Vec3 real, Pose now) {
        return this.towards(this.inside(real), this.head, now);
    }

    /** The same for somebody who aims by hand. Further than it may, it follows along the edge. */
    @Nullable
    Pose follow(int sides, Vec3 real, Pose now) {
        Vec3 goal = this.inside(real), way = flat(goal);
        return isInArcs(sides, goal) ? this.pose(real, now) : this.towards(FieldOfFire.clamp(sides, way).normalize().scale(way.length()), this.head, now);
    }

    /** The arcs are around the axis of the seeker, no matter where the tether is on it. And the tether has to be able to point there afterwards. */
    @Override
    public boolean mayAim(int sides, Pose pose, Vec3 real) {
        Vec3 goal = this.inside(real), there = this.mounted.wayBack(this.own.way(goal.yRot((float) -pose.yaw()).subtract(this.head)));
        return isInArcs(sides, goal) && (this.isFlat ? isInArcs(this.faces, there) : FieldOfFire.contains(this.faces, there));
    }

    private static boolean isInArcs(int sides, Vec3 way) {
        Vec3 flat = flat(way);
        return flat.length() < STEEP * way.length() ? sides != 0 : FieldOfFire.contains(sides, flat);
    }

    @Override
    public boolean mightAim(int sides, Vec3 real) {
        return isInArcs(sides, this.inside(real));
    }

    @Override
    public List<Vec3> spread(int sides, double degrees) {
        return FieldOfFire.spread(FieldOfFire.finer(sides, degrees), way -> isInArcs(sides, way));
    }

    @Override
    public Ray ray(Vec3 way, Pose now) {
        return new Ray(this.towards(way, Vec3.ZERO, now), this.real(way));
    }

    // As everybody sees it

    @Override
    public double length() {
        return this.head.length();
    }

    @Override
    public Vec3 mouth(Pose pose) {
        return Rig.outside(this.home, this.middle().add(this.own.way(turned(pose, this.head))));
    }

    @Override
    public Vec3 pivot() {
        return Rig.outside(this.home, this.middle());
    }

    private Vec3 real(Vec3 way) {
        Vec3 there = this.own.way(way);
        return this.home == null ? there : this.home.logicalPose().transformNormal(there);
    }
}

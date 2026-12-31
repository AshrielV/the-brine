package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * How a seeker has to turn so that a powered side of the tether on it is in front of something, and that tether can do the rest. As long as it can, the seeker only turns around its own axis.
 * If it can not, because that is too high, or because something is in its way, the seeker leans over with everything that is on it, but no further than it has to. One that is locked to its axis never does that.
 * If none of these sides would go anywhere, as they are all along the axis, it turns the tether so that this only has to turn, and not to tip over.
 *
 * @param own     how the seeker itself is mounted
 * @param home    what it is on, or null
 * @param head    where the pivot of the tether is if nothing has been turned, seen from that of the seeker
 * @param plane   the same for the place around which a tether that is locked to its axis turns its nozzle
 * @param fronts  where its powered sides are then, only around the axis
 * @param swivel  how the seeker turns at the moment, and over which of its sides it can lean
 * @param mounted how the tether is mounted itself
 * @param faces   those sides as it knows them
 * @param nozzle  what the tether points with, or null if it is another seeker, or has nothing to point with
 * @param turned  how that one is turned right now
 * @param around  what the seeker could run into, or null if it does not know yet
 * @param beyond  the same for the tether
 */
record Compass(BlockPos tether, Mount own, @Nullable ServerSubLevel home, Vec3 head, Vec3 plane, List<Vec3> fronts, Swivel swivel, Mount mounted, int faces, @Nullable Nozzle nozzle, Pose turned,
               @Nullable Clearance around, @Nullable Clearance beyond) implements Sight {
    /** So close to the axis, seen from the pivot, everything is always in front of it. */
    private static final double STEEP = 0.05;
    /** How far it leans over at most, and how much further each time that it tries to, in radians. */
    private static final double MOST = Math.toRadians(45.01), STEP = Math.toRadians(5);
    /** How much room the tether should have left if the seeker leans over for it, and how much further than it has to the seeker may stay leaned over. Otherwise it would go back and forth all the time. */
    private static final double SPARE = Math.toRadians(3), LAZY = Math.toRadians(8);
    /** For how many of its poses it looks for a way around whatever is in the way of the tether. */
    private static final int WAYS = 3;

    /**
     * @param first  where the block is now that has been right above the seeker
     * @param pos    where the tether is, or the other seeker
     * @param head   that one itself
     * @param nozzle what it points with, or null
     */
    static Compass of(BlockPos seeker, Mount own, @Nullable ServerSubLevel home, BlockPos first, HolderEntity head, int faces, @Nullable Nozzle nozzle, Swivel swivel, @Nullable Clearance around) {
        Mount mounted = head.mount();
        Vec3 pivot = own.wayBack(Vec3.atLowerCornerOf(head.getBlockPos().relative(mounted.top()).subtract(first)));
        List<Vec3> fronts = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction there = own.wayBack(mounted.way(side));
            if (FieldOfFire.has(faces, side) && there.getAxis().isHorizontal()) fronts.add(Vec3.atLowerCornerOf(there.getNormal()));
        }
        if (fronts.isEmpty()) {
            Direction across = own.wayBack(mounted.top()).getClockWise(Direction.Axis.Y);
            fronts.add(Vec3.atLowerCornerOf(across.getNormal()));
            fronts.add(Vec3.atLowerCornerOf(across.getOpposite().getNormal()));
        }
        // Then it has to be the nozzle that comes in front of the target, as the tether cannot make up for the rest.
        Vec3 plane = nozzle == null || nozzle.rail() == null ? pivot : pivot.add(own.wayBack(mounted.way(new Vec3(0, nozzle.muzzle().y, 0))));
        return new Compass(seeker, own, home, pivot, plane, List.copyOf(fronts), swivel, mounted, faces, nozzle, head.pose, around, head.clearance);
    }

    // As the seeker sees it, which believes that it is upright, from its pivot

    private Vec3 turn(Pose pose, Vec3 way) {
        Vector3d turned = this.swivel.turn(pose).transform(new Vector3d(way.x, way.y, way.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private Vec3 turnBack(Pose pose, Vec3 way) {
        Vector3d turned = this.swivel.turn(pose).conjugate().transform(new Vector3d(way.x, way.y, way.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private static Vec3 flat(Vec3 way) {
        return new Vec3(way.x, 0, way.z);
    }

    private static double yaw(Vec3 way) {
        return Math.atan2(way.x, way.z);
    }

    private static double apart(Pose one, Pose other) {
        return Math.abs(Swivel.wrap(one.yaw() - other.yaw()));
    }

    private Vec3 middle() {
        return Vec3.atCenterOf(this.tether.relative(this.own.top()));
    }

    private Vec3 inside(Vec3 real) {
        return this.own.wayBack((this.home == null ? real : this.home.logicalPose().transformPositionInverse(real)).subtract(this.middle()));
    }

    /** Whether it can lean over towards this side, or away from it. */
    private boolean leansOver(Vec3 front) {
        return !this.swivel.isFlat() && Math.abs(front.dot(this.swivel.rest())) > 0.5;
    }

    /**
     * How it has to turn so that this side is in front of something. The tether may be next to the axis, so that side points past the goal at first.
     *
     * @param lift how far this side is raised for that, in radians
     * @return null if that is closer to the axis than the tether, which would have it behind itself then
     */
    @Nullable
    private Pose facing(Vec3 goal, Vec3 front, double lift) {
        double far = flat(goal).length(), aside = this.plane.x * front.z - this.plane.z * front.x;
        double along = (this.plane.x * front.x + this.plane.z * front.z) * Math.cos(lift) - this.plane.y * Math.sin(lift);
        if (far < 1.0E-3 || Math.abs(aside) >= far || Math.sqrt(far * far - aside * aside) <= along) return null;
        return new Pose(Swivel.wrap(yaw(goal) - yaw(front) - Math.asin(aside / far)), front.dot(this.swivel.rest()) < 0 ? -lift : lift);
    }

    /** All of that for each of these sides, whichever gets there first at the beginning. */
    private List<Pose> facing(Vec3 goal, double lift, Pose now) {
        List<Pose> all = new ArrayList<>();
        for (Vec3 front : this.fronts) {
            Pose pose = lift == 0 || this.leansOver(front) ? this.facing(goal, front, lift) : null;
            if (pose != null) all.add(pose);
        }
        all.sort(Comparator.comparingDouble(pose -> apart(pose, now)));
        return all;
    }

    /** The same if the tether can not tip over, and the axes of both are the same: then there is only one way to lean so that its nozzle ends up in line with the goal. */
    private List<Pose> levelled(Vec3 goal, Pose now) {
        List<Pose> all = new ArrayList<>();
        for (Vec3 front : this.fronts) {
            double far = flat(goal).length(), aside = this.plane.x * front.z - this.plane.z * front.x;
            if (Math.abs(aside) >= far) continue;
            double along = Math.sqrt(far * far - aside * aside), whole = Math.hypot(along, goal.y);
            if (Math.abs(this.plane.y) >= whole) continue;
            double lift = this.swivel.isFlat() ? 0 : Math.atan2(goal.y, along) - Math.asin(this.plane.y / whole);
            if (Math.abs(lift) > MOST || Math.abs(lift) > 1.0E-3 && !this.leansOver(front)) continue;
            Pose pose = this.facing(goal, front, lift);
            if (pose != null) all.add(pose);
        }
        all.sort(Comparator.comparingDouble(pose -> apart(pose, now)));
        return all;
    }

    private boolean isLevelled() {
        return this.nozzle != null && this.nozzle.rail() != null && this.mounted.top().getAxis() == this.own.top().getAxis();
    }

    /** Looks for the pose in which it leans over the least. */
    private final class Search {
        private final Vec3 goal;
        private int ways = WAYS;
        /** Whether it would need another tick to be sure. */
        private boolean tired;

        Search(Vec3 goal) {
            this.goal = goal;
        }

        /** Whether the tether could do the rest from there, and nothing is in the way of either of them. */
        private boolean works(Pose pose, double spare) {
            if (Compass.this.around != null && !Compass.this.around.isClear(pose)) {
                this.tired |= Compass.this.around.isTired();
                return false;
            }
            Vec3 there = Compass.this.mounted.wayBack(Compass.this.own.way(turnBack(pose, this.goal).subtract(Compass.this.head)));
            Nozzle nozzle = Compass.this.nozzle;
            if (nozzle == null) return isInArcs(Compass.this.faces, there);
            Pose aim = nozzle.poseThere(Compass.this.faces, there, Compass.this.turned, spare);
            Clearance beyond = Compass.this.beyond;
            if (aim == null || beyond == null || !beyond.swivel.equals(nozzle.swivel())) return aim != null;
            if (!beyond.isClear(aim)) return beyond.isTired();
            if (this.ways <= 0) return false;
            if (beyond.way(Compass.this.turned, aim) != null || beyond.isTired()) return true;
            this.ways--;
            return false;
        }

        @Nullable
        private Pose first(List<Pose> all, double spare) {
            for (Pose pose : all) if (this.works(pose, spare)) return pose;
            return null;
        }

        @Nullable
        Pose go(Pose now) {
            if (isLevelled()) return this.first(levelled(this.goal, now), 0);
            boolean leans = Math.abs(now.pitch()) > 0.01;
            Pose best = this.first(facing(this.goal, 0, now), leans ? SPARE : 0);
            if (best != null || Compass.this.swivel.isFlat()) return best;
            for (double lift = STEP; lift <= MOST && best == null && !this.tired; lift += STEP) {
                List<Pose> all = facing(this.goal, lift, now);
                all.addAll(facing(this.goal, -lift, now));
                best = this.first(all, SPARE);
            }
            if (best == null || this.tired || !leans || Math.abs(now.pitch()) <= Math.abs(best.pitch()) || Math.abs(now.pitch()) > Math.abs(best.pitch()) + LAZY || now.pitch() * best.pitch() < 0) return best;
            Pose same = null;
            for (Vec3 front : Compass.this.fronts) {
                Pose pose = leansOver(front) ? facing(this.goal, front, front.dot(Compass.this.swivel.rest()) < 0 ? -now.pitch() : now.pitch()) : null;
                if (pose != null && apart(pose, best) < 0.2 && this.works(pose, 0)) same = pose;
            }
            return same == null ? best : same;
        }
    }

    @Nullable
    private Pose find(Vec3 goal, Pose now) {
        Search search = new Search(goal);
        Pose pose = search.go(now);
        return search.tired ? null : pose;
    }

    /** Null if there is no way that the tether could point there. */
    @Override
    @Nullable
    public Pose pose(Vec3 real, Pose now) {
        return this.find(this.inside(real), now);
    }

    /** The same for somebody who aims by hand. Further than it may, it follows along the edge, and at least it turns as close as it can. */
    @Nullable
    Pose follow(int sides, Vec3 real, Pose now) {
        Vec3 goal = this.inside(real), way = flat(goal);
        if (!isInArcs(sides, goal)) goal = FieldOfFire.clamp(sides, way).normalize().scale(way.length()).add(0, goal.y, 0);
        Pose pose = this.find(goal, now);
        return pose != null ? pose : this.facing(goal, 0, now).stream().findFirst().orElse(null);
    }

    /**
     * How it should be able to lean over. It can only change that while it stands straight.
     *
     * @param leans whether it may do that at all
     * @param real  what it is about, or null if there is nothing yet
     */
    Swivel wish(boolean leans, @Nullable Vec3 real, Pose now) {
        if (!leans) return Swivel.FLAT;
        List<Vec3> fronts = new ArrayList<>(this.fronts);
        if (real != null) {
            Vec3 goal = this.inside(real);
            fronts.removeIf(front -> this.facing(goal, front, 0) == null);
            fronts.sort(Comparator.comparingDouble(front -> apart(this.facing(goal, front, 0), now)));
            if (fronts.size() > 1) fronts.subList(1, fronts.size()).clear();
        }
        return fronts.isEmpty() || fronts.stream().anyMatch(this::leansOver) ? this.swivel.isFlat() ? over(this.fronts.getFirst()) : this.swivel : over(fronts.getFirst());
    }

    /** The other one of its two choices, if there is a powered side for that. */
    @Nullable
    Swivel other() {
        for (Vec3 front : this.fronts) if (!this.swivel.isFlat() && !this.leansOver(front)) return over(front);
        return null;
    }

    private static Swivel over(Vec3 front) {
        return Swivel.of(Direction.getNearest(front));
    }

    /** The arcs are around the axis of the seeker, no matter where the tether is on it. */
    @Override
    public boolean mayAim(int sides, Pose pose, Vec3 real) {
        return isInArcs(sides, this.inside(real));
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
    public Vec3 nudge(Vec3 real, AABB box) {
        return this.nozzle == null || this.nozzle.rail() != Rail.ALONE ? real : Nozzle.nudge(real, box, this.real(new Vec3(0, this.plane.y - this.inside(real).y, 0)));
    }

    @Override
    public List<Vec3> spread(int sides, double degrees) {
        return FieldOfFire.spread(FieldOfFire.finer(sides, degrees), way -> isInArcs(sides, way));
    }

    @Override
    public Ray ray(Vec3 way, Pose now) {
        Vec3 goal = way.scale(256);
        Pose pose = this.find(goal, now);
        return new Ray(pose != null ? pose : this.facing(goal, 0, now).stream().findFirst().orElse(now), this.real(way));
    }

    // As everybody sees it

    @Override
    public double length() {
        return this.head.length();
    }

    @Override
    public Vec3 mouth(Pose pose) {
        return Rig.outside(this.home, this.middle().add(this.own.way(this.turn(pose, this.head))));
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

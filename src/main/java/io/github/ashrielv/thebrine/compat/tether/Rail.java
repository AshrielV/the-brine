package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * All that a seeker leaves to a tether that must not turn by itself: its nozzle stays in one plane, together with the axis of the seeker, so as the seeker sees it, it only goes up and down.
 * If both have the same axis, the turret keeps pointing towards one side of its tether, and tips over. Otherwise it turns around the axis of its tether, and never tips over.
 * Everything in here is as the tether sees it.
 *
 * @param across what is square to that plane
 * @param front  the only side to which it points, or null if it does not tip over
 */
record Rail(Vec3 across, @Nullable Direction front) {
    /** How far next to that plane something may be so that it already points there while the seeker is on its way, in radians. */
    private static final double ASIDE = Math.toRadians(10);

    /**
     * @param sides where the tether may aim
     * @param rest  where its nozzle points if nothing has been turned
     */
    static Rail of(Mount seeker, Mount tether, int sides, Vec3 rest) {
        if (seeker.top().getAxis() != tether.top().getAxis()) return new Rail(new Vec3(0, 1, 0), null);
        // Of all sides with a signal the one to which it already points, or that is the closest one to that.
        Direction front = null;
        for (Direction side : Direction.Plane.HORIZONTAL) if (FieldOfFire.has(sides, side) && (front == null || rest.dot(way(side)) > rest.dot(way(front)) + 0.01)) front = side;
        if (front == null) front = Direction.NORTH;
        return new Rail(way(front.getClockWise()), front);
    }

    static Vec3 way(Direction side) {
        return Vec3.atLowerCornerOf(side.getNormal());
    }

    /** Those sides that still matter. */
    int only(int sides) {
        return this.front == null ? sides : FieldOfFire.only(sides, this.front);
    }

    /** What is left of a direction in that plane. */
    Vec3 flat(Vec3 way) {
        return way.subtract(this.across.scale(way.dot(this.across)));
    }

    /** The same, but never behind it. */
    Vec3 ahead(Vec3 way) {
        Vec3 flat = this.flat(way);
        return this.front == null ? flat : way(this.front).scale(Math.max(flat.dot(way(this.front)), 0.01)).add(0, flat.y, 0);
    }

    /** @param aside how far the nozzle is next to that plane, which goes through the middle of what it turns around */
    boolean isNear(Vec3 goal, double aside) {
        return Math.abs(Math.atan2(goal.dot(this.across) - aside, this.flat(goal).length())) < ASIDE;
    }

    /** Directions all over what it can reach, about this many degrees from each other. */
    List<Vec3> spread(int sides, double degrees) {
        Vec3 one = this.front == null ? way(Direction.SOUTH) : way(this.front), two = this.across.cross(one);
        List<Vec3> found = new ArrayList<>();
        int steps = (int) Math.round(360 / degrees);
        for (int step = 0; step < steps; step++) {
            double angle = 2 * Math.PI * step / steps;
            Vec3 way = one.scale(Math.cos(angle)).add(two.scale(Math.sin(angle)));
            if (FieldOfFire.contains(this.only(sides), way)) found.add(way);
        }
        return found;
    }
}

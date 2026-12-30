package io.github.ashrielv.thebrine.compat.tether;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Where a turret may aim. Each of the four sides of its tether that has a signal opens a cone in that direction, and the stronger the signal, the wider the cone: 90 degrees at 15, and 6 less for each step below that.
 * Two of them next to each other touch if both are as wide as they get, and then they grow together with all that is between them. Any others only count for themselves.
 * It never aims more than 45 degrees up or down. Whoever needs that turns the tether itself.
 * Sides come as a number with four bits for each of them, which are how strong its signal is, and directions are those that the tether itself sees.
 */
public final class FieldOfFire {
    private static final int FULL = 15;
    /** Half of the angle of the widest cone. */
    private static final double WIDEST = Math.toRadians(45.0001), SIN = Math.sin(WIDEST);
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private FieldOfFire() {
    }

    /** This side with a signal as strong as it gets. */
    public static int bit(Direction side) {
        return bits(side, FULL);
    }

    /** The two ends do not count. */
    public static int bits(Direction side, int strength) {
        return side.getAxis().isVertical() ? 0 : Math.clamp(strength, 0, FULL) << 4 * side.get2DDataValue();
    }

    private static int strength(int sides, Direction side) {
        return side.getAxis().isVertical() ? 0 : sides >> 4 * side.get2DDataValue() & FULL;
    }

    public static boolean has(int sides, Direction side) {
        return strength(sides, side) > 0;
    }

    /** Whether there is a signal at all four of them. */
    static boolean hasAll(int sides) {
        for (Direction side : SIDES) if (!has(sides, side)) return false;
        return true;
    }

    /** Without all the others. */
    static int only(int sides, Direction side) {
        return bits(side, strength(sides, side));
    }

    private static Vec3 way(Direction side) {
        return Vec3.atLowerCornerOf(side.getNormal());
    }

    /** Half of the angle of the cone at this side. */
    private static double half(int sides, Direction side) {
        return WIDEST * strength(sides, side) / FULL;
    }

    /** Whether everything between these two sides is open as well. */
    private static boolean isJoined(int sides, Direction one, Direction two) {
        return one.getAxis() != two.getAxis() && strength(sides, one) == FULL && strength(sides, two) == FULL;
    }

    public static boolean contains(int sides, Vec3 aim) {
        return almost(sides, aim, 0);
    }

    /** The same with cones that are wider by this angle, in radians. */
    static boolean almost(int sides, Vec3 aim, double more) {
        if (sides == 0 || aim.lengthSqr() < 1.0E-8) return false;
        Vec3 way = aim.normalize();
        double most = WIDEST + more, sin = Math.sin(Math.min(most, Math.PI / 2));
        Direction[] all = SIDES;
        for (int i = 0; i < all.length; i++) {
            if (!has(sides, all[i])) continue;
            Vec3 one = way(all[i]);
            if (Math.acos(Math.clamp(way.dot(one), -1, 1)) <= half(sides, all[i]) + more) return true;
            for (int j = i + 1; j < all.length; j++) if (isJoined(sides, all[i], all[j]) && (most >= Math.PI / 2 || Math.abs(way.y) <= sin && isNear(way, one, way(all[j]), sin))) return true;
        }
        return false;
    }

    /** Whether this way passes one of the places between these two closely enough. All of those cones together are one around the line from the one to the other. */
    private static boolean isNear(Vec3 way, Vec3 one, Vec3 two, double sin) {
        double first = way.dot(one), more = way.dot(two) - first, bend = 2 - more * more;
        double share = bend < 1.0E-6 ? 0.5 : Math.clamp((1 + first * more) / bend, 0, 1);
        Vec3 place = one.lerp(two, share);
        double along = place.dot(way);
        return along > 0 && place.lengthSqr() - along * along <= sin * sin;
    }

    /** The closest direction to this one where it may aim. */
    public static Vec3 clamp(int sides, Vec3 aim) {
        if (sides == 0 || contains(sides, aim)) return aim;
        Vec3 way = aim.normalize(), best = null;
        double flat = way.horizontalDistance();
        if (flat > 1.0E-4 && Math.abs(way.y) > SIN) {
            // Only too high or too low.
            double level = Math.sqrt(0.5) / flat;
            Vec3 lower = new Vec3(way.x * level, Math.copySign(Math.sqrt(0.5), way.y), way.z * level);
            if (contains(sides, lower)) return lower;
        }
        for (Vec3 middle : middles(sides)) {
            // From somewhere inside to the edge.
            double in = 1, out = 0;
            for (int i = 0; i < 12; i++) {
                double half = (in + out) / 2;
                if (contains(sides, between(way, middle, half))) in = half;
                else out = half;
            }
            Vec3 edge = between(way, middle, in);
            if (best == null || edge.dot(way) > best.dot(way)) best = edge;
        }
        return best == null ? aim : best;
    }

    /** Something in each of the cones, and between those that belong together. */
    private static List<Vec3> middles(int sides) {
        List<Vec3> found = new ArrayList<>();
        Direction[] all = SIDES;
        for (int i = 0; i < all.length; i++) {
            if (!has(sides, all[i])) continue;
            found.add(way(all[i]));
            for (int j = i + 1; j < all.length; j++) if (isJoined(sides, all[i], all[j])) for (double share : new double[]{0.25, 0.5, 0.75}) found.add(way(all[i]).lerp(way(all[j]), share).normalize());
        }
        return found;
    }

    /** Part of the way from one direction to another one, always at the same pace. */
    private static Vec3 between(Vec3 from, Vec3 to, double share) {
        double angle = Math.acos(Math.clamp(from.dot(to), -1, 1));
        if (angle < 1.0E-4) return to;
        if (angle > Math.PI - 1.0E-3) return between(from.add(0.01, 0.013, 0.017).normalize(), to, share);
        return from.scale(Math.sin((1 - share) * angle)).add(to.scale(Math.sin(share * angle))).normalize();
    }

    /** Directions all over it, about this many degrees from each other. */
    static List<Vec3> spread(int sides, double degrees) {
        return spread(finer(sides, degrees), way -> contains(sides, way));
    }

    /** The narrower all of it is, the closer it looks. */
    static double finer(int sides, double degrees) {
        int most = 0;
        for (Direction side : SIDES) most = Math.max(most, strength(sides, side));
        return Math.max(degrees * most / FULL, Math.min(degrees, 3));
    }

    static List<Vec3> spread(double degrees, Predicate<Vec3> fits) {
        List<Vec3> found = new ArrayList<>();
        int rings = (int) Math.round(180 / degrees);
        for (int ring = 0; ring <= rings; ring++) {
            double pitch = Math.PI * ring / rings - Math.PI / 2, wide = Math.cos(pitch);
            int steps = Math.max((int) Math.round(360 / degrees * wide), 1);
            for (int step = 0; step < steps; step++) {
                double yaw = 2 * Math.PI * step / steps;
                Vec3 way = new Vec3(Math.sin(yaw) * wide, Math.sin(pitch), Math.cos(yaw) * wide);
                if (fits.test(way)) found.add(way);
            }
        }
        return found;
    }
}

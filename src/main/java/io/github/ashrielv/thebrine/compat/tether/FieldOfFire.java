package io.github.ashrielv.thebrine.compat.tether;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Where a turret may aim. Each of the four sides of its tether that has a signal opens a cone of 90 degrees in that direction. The cones of sides next to each other grow together with all that is between them, and those of opposite sides do not.
 * It never aims more than 45 degrees up or down. Whoever needs that turns the tether itself.
 * Sides come as a number with a bit for each of them, and directions are those that the tether itself sees.
 */
public final class FieldOfFire {
    /** Half of the angle of a cone. */
    private static final double SIN = Math.sin(Math.toRadians(45.0001));
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private FieldOfFire() {
    }

    public static int bit(Direction side) {
        return 1 << side.ordinal();
    }

    public static boolean has(int sides, Direction side) {
        return (sides & bit(side)) != 0;
    }

    private static Vec3 way(Direction side) {
        return Vec3.atLowerCornerOf(side.getNormal());
    }

    public static boolean contains(int sides, Vec3 aim) {
        return contains(sides, aim, SIN);
    }

    /** The same with cones that are wider by this angle, in radians. */
    static boolean almost(int sides, Vec3 aim, double more) {
        double half = Math.toRadians(45) + more;
        return half >= Math.PI / 2 ? sides != 0 : contains(sides, aim, Math.sin(half));
    }

    private static boolean contains(int sides, Vec3 aim, double sin) {
        if (aim.lengthSqr() < 1.0E-8) return false;
        Vec3 way = aim.normalize();
        if (Math.abs(way.y) > sin) return false;
        Direction[] all = SIDES;
        for (int i = 0; i < all.length; i++) {
            if (!has(sides, all[i])) continue;
            Vec3 one = way(all[i]);
            if (isNear(way, one, one, sin)) return true;
            for (int j = i + 1; j < all.length; j++) {
                if (!has(sides, all[j]) || all[j].getAxis() == all[i].getAxis()) continue;
                Vec3 two = way(all[j]);
                if (isNear(way, one, two, sin)) return true;
            }
        }
        return false;
    }

    /** Whether this way passes one of the places between these two closely enough. All of those cones together are one around the line from the one to the other. */
    private static boolean isNear(Vec3 way, Vec3 one, Vec3 two, double sin) {
        double first = way.dot(one), more = way.dot(two) - first, share = 0;
        if (one != two) {
            double bend = 2 - more * more;
            share = bend < 1.0E-6 ? 0.5 : Math.clamp((1 + first * more) / bend, 0, 1);
        }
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
            for (int j = i + 1; j < all.length; j++) if (has(sides, all[j]) && all[j].getAxis() != all[i].getAxis()) for (double share : new double[]{0.25, 0.5, 0.75}) found.add(way(all[i]).lerp(way(all[j]), share).normalize());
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
        return spread(degrees, way -> contains(sides, way));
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

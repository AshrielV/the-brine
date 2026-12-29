package io.github.ashrielv.thebrine.metal;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the guards of a bronze pylon walk, round and round.
 *
 * @param points the free places above the ground that somebody has clicked on, seen from the pylon
 */
public record Route(List<BlockPos> points) {
    public static final int MOST = 64;
    /** Two points have to be closer than this to each other, and all of them that close to the pylon. */
    public static final int STEP = 16, FAR = 128;
    static final Route NONE = new Route(List.of());

    public static boolean isStep(BlockPos from, BlockPos to) {
        return from.distSqr(to) < STEP * STEP;
    }

    /** Whether one can walk from the last point back to the first one, and everywhere in between. */
    public static boolean isRound(List<BlockPos> points) {
        if (points.size() < 2 || points.size() > MOST) return false;
        for (int i = 0; i < points.size(); i++) if (!isStep(points.get(i), points.get((i + 1) % points.size()))) return false;
        return true;
    }

    public boolean isEmpty() {
        return this.points.isEmpty();
    }

    private Vec3 corner(int point) {
        return Vec3.atBottomCenterOf(this.points.get(point % this.points.size()));
    }

    /** All the way around, in blocks. */
    double length() {
        double length = 0;
        for (int i = 0; i < this.points.size(); i++) length += this.corner(i).distanceTo(this.corner(i + 1));
        return length;
    }

    /** The place after this many blocks. */
    Vec3 spot(double along) {
        along = Mth.positiveModulo(along, this.length());
        for (int i = 0; i < this.points.size(); i++) {
            Vec3 from = this.corner(i), to = this.corner(i + 1);
            double step = from.distanceTo(to);
            if (along <= step && step > 0) return from.lerp(to, along / step);
            along -= step;
        }
        return this.corner(0);
    }

    /** Which of the points comes before this place, counted from 1. */
    int point(double along) {
        along = Mth.positiveModulo(along, this.length());
        for (int i = 0; i < this.points.size(); i++) {
            along -= this.corner(i).distanceTo(this.corner(i + 1));
            if (along <= 0) return i + 1;
        }
        return 1;
    }

    /** After how many blocks it comes closest to this place. */
    double nearest(Vec3 at) {
        double best = 0, closest = Double.MAX_VALUE, before = 0;
        for (int i = 0; i < this.points.size(); i++) {
            Vec3 from = this.corner(i), way = this.corner(i + 1).subtract(from);
            double part = Mth.clamp(at.subtract(from).dot(way) / Math.max(way.lengthSqr(), 0.01), 0, 1), distance = from.add(way.scale(part)).distanceToSqr(at);
            if (distance < closest) {
                closest = distance;
                best = before + way.length() * part;
            }
            before += way.length();
        }
        return best;
    }
}

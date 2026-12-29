package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The shape of the field of force around a pylon, in the space that its blocks are in. Its walls are made of cells as large as a block. If it is joined with others,
 * it has no walls inside of those.
 *
 * @param half  from the middle to each of its walls
 * @param gone  for each side which of its cells are not there, or null if all of them are
 * @param rooms the insides of all cubes that it is joined with, and its own
 */
public record Cube(Vec3 middle, double half, @Nullable boolean[][] gone, List<AABB> rooms) {
    /** How many blocks there are from the one in the middle to the wall of a large one, and how many cells its walls have in a row. */
    static final int REACH = 8;
    public static final int CELLS = 2 * REACH + 1;
    /** How thick a wall is. */
    private static final double SHEET = 0.125;
    private static final double TINY = 1.0E-9;

    /** Where something comes in. */
    record Entry(Direction side, Vec3 at) {
    }

    static AABB room(Vec3 middle, double half) {
        return AABB.ofSize(middle, half * 2, half * 2, half * 2);
    }

    /** The two directions along a wall. */
    public static Direction.Axis across(Direction side) {
        return side.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    public static Direction.Axis along(Direction side) {
        return side.getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
    }

    /** Which cell this is, in one of these directions. */
    private int cell(Vec3 at, Direction.Axis axis) {
        return Mth.floor(at.get(axis) - this.middle.get(axis) + CELLS / 2.0);
    }

    private static boolean isCell(int across, int along) {
        return across >= 0 && along >= 0 && across < CELLS && along < CELLS;
    }

    /** Whether there is a wall in this cell. */
    public boolean isThere(Direction side, int across, int along) {
        return isCell(across, along) && (this.gone == null || !this.gone[side.ordinal()][along * CELLS + across]);
    }

    boolean isThere(Direction side, Vec3 at) {
        return this.gone == null || this.isThere(side, Mth.clamp(this.cell(at, across(side)), 0, CELLS - 1), Mth.clamp(this.cell(at, along(side)), 0, CELLS - 1));
    }

    /** Whether there is some wall next to this. */
    boolean isThere(Direction side, AABB box) {
        if (this.gone == null) return true;
        Vec3 least = box.getMinPosition(), most = box.getMaxPosition();
        for (int i = this.cell(least, across(side)); i <= this.cell(most, across(side)); i++) for (int j = this.cell(least, along(side)); j <= this.cell(most, along(side)); j++) if (this.isThere(side, i, j)) return true;
        return false;
    }

    /** The middle of a cell on this side, moved outwards by this much. */
    private Vec3 middle(Direction side, int across, int along, double out) {
        return Vec3.atLowerCornerOf(side.getNormal()).scale(this.half + out).with(across(side), across - REACH).with(along(side), along - REACH).add(this.middle);
    }

    /** Whether all of the cubes together end here on this side, no matter which of them has the wall. */
    public boolean isSurface(Direction side, int across, int along) {
        return this.holds(this.middle(side, across, along, -0.5)) && !this.holds(this.middle(side, across, along, 0.5));
    }

    /** Whether this is inside of any of the cubes. */
    boolean holds(Vec3 at) {
        for (AABB room : this.rooms) if (room.contains(at)) return true;
        return false;
    }

    boolean isOutside(Direction side, Vec3 at) {
        return at.subtract(this.middle).dot(Vec3.atLowerCornerOf(side.getNormal())) > this.half;
    }

    /** Where a way leads into it from the outside, or null. */
    @Nullable
    Entry enter(Vec3 from, Vec3 to) {
        Vec3 start = from.subtract(this.middle), way = to.subtract(from);
        if (Math.abs(start.x) < this.half && Math.abs(start.y) < this.half && Math.abs(start.z) < this.half) return null;
        double first = 0, last = 1;
        Direction side = null;
        for (Direction.Axis axis : Direction.Axis.values()) {
            double at = start.get(axis), pace = way.get(axis);
            if (Math.abs(pace) < TINY) {
                if (Math.abs(at) >= this.half) return null;
                continue;
            }
            double in = (-Math.signum(pace) * this.half - at) / pace;
            if (in >= first) {
                first = in;
                side = Direction.fromAxisAndDirection(axis, pace > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
            }
            last = Math.min(last, (Math.signum(pace) * this.half - at) / pace);
        }
        return side == null || first >= last ? null : new Entry(side, from.add(way.scale(first)));
    }

    /** One of its walls. */
    AABB wall(Direction side) {
        Vec3 out = Vec3.atLowerCornerOf(side.getNormal()).scale(this.half), in = Vec3.atLowerCornerOf(side.getNormal()).scale(this.half - SHEET);
        Vec3 wide = new Vec3(this.half, this.half, this.half).with(side.getAxis(), 0);
        return new AABB(in.subtract(wide), out.add(wide)).move(this.middle);
    }

    /** The place on this side that is the closest one to that, or null if there is nothing left of it. */
    @Nullable
    Vec3 nearest(Direction side, Vec3 to) {
        Direction.Axis across = across(side), along = along(side);
        Vec3 off = to.subtract(this.middle), out = Vec3.atLowerCornerOf(side.getNormal()).scale(this.half);
        if (this.gone == null) return out.with(across, Mth.clamp(off.get(across), -this.half, this.half)).with(along, Mth.clamp(off.get(along), -this.half, this.half)).add(this.middle);
        Vec3 best = null;
        for (int i = 0; i < CELLS; i++) for (int j = 0; j < CELLS; j++) {
            if (!this.isThere(side, i, j)) continue;
            double x = i - CELLS / 2.0, y = j - CELLS / 2.0;
            Vec3 at = out.with(across, Mth.clamp(off.get(across), x, x + 1)).with(along, Mth.clamp(off.get(along), y, y + 1));
            if (best == null || at.distanceToSqr(off) < best.distanceToSqr(off)) best = at;
        }
        return best == null ? null : best.add(this.middle);
    }
}

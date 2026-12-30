package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Knows how a turret can turn without running into the blocks around its tether, and finds a way around them. It only looks at what it needs to know, and remembers that.
 * All poses are on a grid with steps of five degrees.
 */
final class Clearance {
    private static final int YAWS = 72, PITCHES = 37, REACH = 40;
    private static final double STEP = Math.toRadians(5);
    /** How much smaller the blocks of the turret are for this, so that it does not get stuck on what it only touches. */
    private static final double HALF = 0.42;
    /** How many of its blocks it can look at in one tick. */
    private static final int EFFORT = 15000;
    private static final byte CLEAR = 1, BLOCKED = 2;

    final Swivel swivel;
    private final Vec3[] blocks;
    private final int radius;
    /** What is around the block above the tether: whole blocks, and those of any other shape. */
    private final BitSet whole = new BitSet();
    private final Map<Integer, List<AABB>> others = new HashMap<>();
    private final byte[] known = new byte[YAWS * PITCHES];
    private int left = EFFORT;
    /** Whether it has to go on with this in the next tick. */
    private boolean tired;

    /**
     * It turns all of that so that the tether is upright.
     *
     * @param own    how the tether itself is mounted
     * @param blocks where the blocks of the turret are, seen from the one right above the tether
     */
    Clearance(ServerLevel level, BlockPos tether, Mount own, Swivel swivel, List<BlockPos> blocks) {
        this.swivel = swivel;
        this.blocks = blocks.stream().map(block -> own.wayBack(Vec3.atLowerCornerOf(block))).toArray(Vec3[]::new);
        double far = 0;
        for (Vec3 block : this.blocks) far = Math.max(far, block.length());
        this.radius = Math.min((int) Math.ceil(far + 0.9), REACH);
        BlockPos middle = tether.relative(own.top());
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-this.radius, -this.radius, -this.radius), middle.offset(this.radius, this.radius, this.radius))) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            // For ships some are smaller, like the tether itself, so that there is some room for leaning right above it.
            VoxelShape shape = state.getBlock() instanceof BlockSubLevelCollisionShape block ? block.getSubLevelCollisionShape(level, state) : state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            Vec3 there = own.wayBack(Vec3.atLowerCornerOf(pos.subtract(middle)));
            int at = this.index((int) Math.round(there.x), (int) Math.round(there.y), (int) Math.round(there.z));
            if (Block.isShapeFullBlock(shape)) this.whole.set(at);
            else this.others.put(at, shape.toAabbs().stream().map(own::boxBack).toList());
        }
        this.known[cell(Pose.HOME)] = CLEAR;
    }

    /** Whether everything that it has found out by now is still true. */
    boolean isSame(@Nullable Clearance other) {
        return other != null && this.swivel.equals(other.swivel) && this.radius == other.radius && Arrays.equals(this.blocks, other.blocks) && this.whole.equals(other.whole) && this.others.equals(other.others);
    }

    /** How many blocks it has looked at. */
    int size() {
        int wide = 2 * this.radius + 1;
        return wide * wide * wide;
    }

    private int index(int x, int y, int z) {
        int wide = 2 * this.radius + 1;
        return ((x + this.radius) * wide + y + this.radius) * wide + z + this.radius;
    }

    /** Every tick. */
    void rest() {
        this.left = EFFORT;
        this.tired = false;
    }

    /** Whether the last answer was no only because it has not looked at everything yet. */
    boolean isTired() {
        return this.tired;
    }

    // The grid

    private int cell(Pose pose) {
        int yaw = Math.floorMod((int) Math.round(pose.yaw() / STEP), YAWS), pitch = (int) Math.round(pose.pitch() / STEP) + (this.swivel.isUpright() ? 0 : PITCHES / 2);
        // While it stands upright it does not matter where it would lean.
        if (this.swivel.isUpright() && pitch <= 0) yaw = 0;
        return yaw * PITCHES + Math.clamp(pitch, 0, PITCHES - 1);
    }

    private Pose pose(int cell) {
        return new Pose(Swivel.wrap(cell / PITCHES * STEP), (cell % PITCHES - (this.swivel.isUpright() ? 0 : PITCHES / 2)) * STEP);
    }

    private boolean isClear(int cell) {
        if (this.known[cell] == 0) {
            if (this.left <= 0) {
                this.tired = true;
                return false;
            }
            this.left -= this.blocks.length;
            this.known[cell] = this.hits(this.pose(cell)) ? BLOCKED : CLEAR;
        }
        return this.known[cell] == CLEAR;
    }

    boolean isClear(Pose pose) {
        return this.isClear(this.cell(pose));
    }

    private boolean hits(Pose pose) {
        Matrix3d turn = new Matrix3d().set(this.swivel.turn(pose));
        Vector3d[] corners = new Vector3d[9];
        for (int i = 0; i < 8; i++) corners[i] = turn.transform(new Vector3d((i & 1) == 0 ? -HALF : HALF, (i & 2) == 0 ? -HALF : HALF, (i & 4) == 0 ? -HALF : HALF));
        corners[8] = new Vector3d();
        Vector3d middle = new Vector3d();
        for (Vec3 block : this.blocks) {
            turn.transform(middle.set(block.x, block.y, block.z));
            // The one right above the tether has some room in that to turn.
            boolean first = block.x == 0 && block.y == 0 && block.z == 0;
            for (Vector3d corner : corners) if (this.isSolid(middle.x + corner.x + 0.5, middle.y + corner.y + 0.5, middle.z + corner.z + 0.5, first)) return true;
        }
        return false;
    }

    private boolean isSolid(double x, double y, double z, boolean first) {
        int blockX = (int) Math.floor(x), blockY = (int) Math.floor(y), blockZ = (int) Math.floor(z);
        if (first && blockX == 0 && blockY == -1 && blockZ == 0 || Math.max(Math.abs(blockX), Math.max(Math.abs(blockY), Math.abs(blockZ))) > this.radius) return false;
        int at = this.index(blockX, blockY, blockZ);
        if (this.whole.get(at)) return true;
        List<AABB> boxes = this.others.get(at);
        if (boxes == null) return false;
        for (AABB box : boxes) if (box.contains(x - blockX, y - blockY, z - blockZ)) return true;
        return false;
    }

    // The way

    /**
     * All the poses that it has to go through one after the other, the last one being where it wants to go. If there is nothing in between, that is the only one.
     *
     * @return null if it does not get there
     */
    @Nullable
    Deque<Pose> way(Pose from, Pose to) {
        int start = this.cell(from), end = this.cell(to);
        // If there is something where it is now, it may leave that, but it never goes into something.
        if (start != end && !this.isClear(end)) return null;
        Deque<Pose> way = new ArrayDeque<>();
        if (this.isFree(from, to)) {
            way.add(to);
            return way;
        }
        int[] before = this.tired ? null : this.search(start, end);
        if (before == null) return null;
        // Leaves out all the corners that it can cut.
        Pose next = to;
        int cell = end;
        way.addFirst(to);
        while (cell != start) {
            Pose best = null;
            int found = cell;
            for (int one = cell; one != start; ) {
                one = before[one];
                Pose there = one == start ? from : this.pose(one);
                if (!this.isFree(there, next)) break;
                best = there;
                found = one;
            }
            if (best == null) {
                // The next one on the grid is always free, even if the way there was not exactly on it.
                found = before[cell];
                best = found == start ? from : this.pose(found);
            }
            cell = found;
            next = best;
            if (cell != start) way.addFirst(best);
        }
        return this.tired ? null : way;
    }

    /** Whether there is nothing on the straight way from here to there. */
    private boolean isFree(Pose from, Pose to) {
        int start = this.cell(from);
        for (Pose at = from; !at.equals(to); ) {
            at = this.swivel.step(at, to, STEP / 2);
            int cell = this.cell(at);
            if (cell != start && !this.isClear(cell)) return false;
        }
        return true;
    }

    /** Which one comes before each of them on the shortest way, or null if there is none. */
    @Nullable
    private int[] search(int start, int end) {
        double[] far = new double[this.known.length];
        int[] before = new int[this.known.length];
        Arrays.fill(far, Double.MAX_VALUE);
        far[start] = 0;
        Pose goal = this.pose(end);
        PriorityQueue<double[]> next = new PriorityQueue<>((one, other) -> Double.compare(one[0], other[0]));
        next.add(new double[]{0, start, 0});
        while (!next.isEmpty()) {
            double[] entry = next.poll();
            int cell = (int) entry[1];
            if (cell == end) return before;
            if (entry[2] > far[cell]) continue;
            Pose here = this.pose(cell);
            for (int side = 0; side < 8; side++) {
                int turn = side < 3 ? -1 : side < 5 ? 0 : 1, tip = side == 0 || side == 3 || side == 5 ? -1 : side == 1 || side == 6 ? 0 : 1;
                int pitch = cell % PITCHES + tip;
                if (pitch < 0 || pitch >= PITCHES) continue;
                int there = Math.floorMod(cell / PITCHES + turn, YAWS) * PITCHES + pitch;
                if (this.swivel.isUpright() && pitch == 0) there = 0;
                if (there == cell || !this.isClear(there)) {
                    if (this.tired) return null;
                    continue;
                }
                double way = far[cell] + Math.max(this.swivel.distance(here, this.pose(there)), 1.0E-4);
                if (way >= far[there]) continue;
                far[there] = way;
                before[there] = cell;
                next.add(new double[]{way + this.swivel.distance(this.pose(there), goal) * 0.8, there, way});
            }
            // From upright it can lean to any side at once.
            if (this.swivel.isUpright() && cell == 0) for (int yaw = 1; yaw < YAWS; yaw++) {
                int there = yaw * PITCHES + 1;
                double way = far[cell] + STEP;
                if (!this.isClear(there)) {
                    if (this.tired) return null;
                    continue;
                }
                if (way >= far[there]) continue;
                far[there] = way;
                before[there] = cell;
                next.add(new double[]{way + this.swivel.distance(this.pose(there), goal) * 0.8, there, way});
            }
        }
        return null;
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Fencer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Where the end of the range of a mithril pylon meets the blocks around it: a thin line of pixels on them that shimmers. The range itself stays invisible. */
final class RangeLine {
    /** Pixels in a block, and half of how wide the line is. */
    private static final int GRID = 16;
    private static final double HALF = 0.07;
    /** So far away from the blocks, or they would flicker. */
    private static final double OFF = 0.012;
    /** Ticks after which it looks at the blocks again, and how far the middle can move before that. */
    private static final int REST = 20;
    private static final double SLACK = 0.03;
    /** Whatever has more parts than this is too small to matter. */
    private static final int PARTS = 12;
    private static final Map<Fencer, RangeLine> KNOWN = new WeakHashMap<>();

    /** One pixel, from the middle of the block of the pylon. */
    private record Dot(Vec3 at, Direction side, int seed, float around) {
    }

    /** Those on the blocks that the pylon stands with, and on a ship those out in the world. */
    private final Ring own = new Ring(), world = new Ring();

    private static final class Ring {
        private List<Dot> dots = List.of();
        private Vec3 middle = Vec3.ZERO;
        private double reach;
        private long time = Long.MIN_VALUE;

        void look(Level level, Vec3 middle, double reach) {
            long now = level.getGameTime();
            if (this.reach == reach && now >= this.time && now - this.time < REST && this.middle.distanceToSqr(middle) < SLACK * SLACK) return;
            this.middle = middle;
            this.reach = reach;
            this.time = now;
            this.dots = find(level, middle, reach);
        }
    }

    /** The origin is the corner of the block. */
    static void draw(Fencer fencer, Level level, BlockPos pos, float strength, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        RangeLine line = KNOWN.computeIfAbsent(fencer, one -> new RangeLine());
        Vec3 middle = Vec3.atCenterOf(pos), corner = Vec3.atLowerCornerOf(pos);
        line.own.look(level, middle, fencer.reach());
        for (Dot dot : line.own.dots) dot(dot, middle.add(dot.at).subtract(corner), 1, null, strength, age, poseStack, buffers);
        if (!SubLevels.isOn(level, pos)) return;
        line.world.look(level, SubLevels.outsideShown(level, pos, middle, partialTick), fencer.reach());
        Vec3 origin = SubLevels.insideShown(level, pos, Vec3.ZERO, partialTick);
        Vec3[] ways = new Vec3[3];
        for (int i = 0; i < 3; i++) ways[i] = SubLevels.insideShown(level, pos, new Vec3(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0), partialTick).subtract(origin);
        for (Dot dot : line.world.dots) {
            Vec3 at = line.world.middle.add(dot.at);
            dot(dot, turn(ways, at).add(origin).subtract(corner), 1, ways, strength, age, poseStack, buffers);
        }
    }

    private static Vec3 turn(Vec3[] ways, Vec3 way) {
        return ways[0].scale(way.x).add(ways[1].scale(way.y)).add(ways[2].scale(way.z));
    }

    private static void dot(Dot dot, Vec3 at, float size, @Nullable Vec3[] ways, float strength, float age, PoseStack poseStack, MultiBufferSource buffers) {
        // Two waves run around it, and here and there a pixel glitters for a moment.
        float wave = 0.5F + 0.3F * Mth.sin(dot.around * 5 - age * 0.09F) + 0.2F * Mth.sin(dot.around * 11 + age * 0.13F);
        int moment = Mth.murmurHash3Mixer(dot.seed + (int) (age / 4) * 7919);
        float power = (moment & 31) == 0 ? 1 : 0.16F + 0.5F * Math.round(wave * 4) / 4F;
        double half = 0.5 / GRID;
        Vec3 across = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, dot.side.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X).getNormal()).scale(half * size);
        Vec3 along = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, dot.side.getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y).getNormal()).scale(half * size);
        Light.shine(poseStack, buffers, at, ways == null ? across : turn(ways, across), ways == null ? along : turn(ways, along), 0xF4FBFF, power * strength * 0.7F);
    }

    /** Looks through all blocks that are about that far away. */
    private static List<Dot> find(Level level, Vec3 middle, double reach) {
        List<Dot> dots = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int most = Mth.ceil(reach) + 1;
        BlockPos center = BlockPos.containing(middle);
        for (int x = -most; x <= most; x++) for (int y = -most; y <= most; y++) for (int z = -most; z <= most; z++) {
            pos.setWithOffset(center, x, y, z);
            if (!meets(new AABB(pos), middle, reach)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            List<AABB> parts = shape.toAabbs();
            if (parts.size() > PARTS) continue;
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                boolean hidden = level.getBlockState(next).isFaceSturdy(level, next, side.getOpposite());
                for (AABB part : parts) {
                    double end = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? part.max(side.getAxis()) : part.min(side.getAxis());
                    if (hidden && end == (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0)) continue;
                    face(pos, side, part, end, middle, reach, dots);
                }
            }
        }
        return dots;
    }

    /** Whether it is neither all in the range nor all out of it. */
    private static boolean meets(AABB box, Vec3 middle, double reach) {
        double far = 0;
        for (int i = 0; i < 8; i++) far = Math.max(far, middle.distanceToSqr((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
        return box.distanceToSqr(middle) <= Mth.square(reach + HALF) && far >= Mth.square(reach - HALF);
    }

    private static void face(BlockPos pos, Direction side, AABB part, double end, Vec3 middle, double reach, List<Dot> dots) {
        Direction.Axis out = side.getAxis(), across = out == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, along = out == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        double away = end + side.getAxisDirection().getStep() * OFF;
        for (int i = Mth.floor(part.min(across) * GRID); i < Mth.ceil(part.max(across) * GRID); i++) for (int j = Mth.floor(part.min(along) * GRID); j < Mth.ceil(part.max(along) * GRID); j++) {
            double u = (i + 0.5) / GRID, v = (j + 0.5) / GRID;
            Vec3 at = new Vec3(pos.getX() + pick(Direction.Axis.X, out, across, away, u, v), pos.getY() + pick(Direction.Axis.Y, out, across, away, u, v), pos.getZ() + pick(Direction.Axis.Z, out, across, away, u, v)).subtract(middle);
            if (Math.abs(at.length() - reach) > HALF) continue;
            dots.add(new Dot(at, side, Mth.murmurHash3Mixer((int) pos.asLong() * 31 + i * GRID + j), (float) Mth.atan2(at.z, at.x)));
        }
    }

    private static double pick(Direction.Axis axis, Direction.Axis out, Direction.Axis across, double away, double u, double v) {
        return axis == out ? away : axis == across ? u : v;
    }
}

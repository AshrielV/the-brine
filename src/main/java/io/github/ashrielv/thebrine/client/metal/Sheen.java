package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.Plating;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The silvery shine that runs from a zinc blaze over the blocks around it, a few pixels at a time, also over those of ships nearby. */
final class Sheen {
    /** How wide it is, and how large the pieces are in which it goes on and off. */
    private static final float WIDTH = 3.2F, CELL = 0.25F;
    /** How far above the blocks it is, so that they do not cover it. */
    private static final float ABOVE = 0.006F;
    /** Of blocks with a complicated shape, only so many parts shine. */
    private static final int PARTS = 6;
    private static final int COLOR = 0xBFD0D8, CORE = 0xFFFFFF;
    private static final Map<Plating, Sheen> ALL = new WeakHashMap<>();

    /** A side of a part of a block, seen from the corner of its space, and how far its middle is away from the blaze. */
    private record Face(Direction side, float x, float y, float z, float width, float height, float distance) {
    }

    /** All that shines in the world, or on a ship, from the closest one to the furthest. */
    private record Space(BlockPos corner, Vec3 heart, List<Face> faces) {
    }

    private final int shine;
    private final List<Space> spaces = new ArrayList<>();

    private Sheen(Plating plating, Level level) {
        this.shine = plating.shines();
        BlockPos home = plating.pylon().pos();
        Vec3 heart = SubLevels.outside(level, home, Vec3.atLowerCornerOf(home).add(plating.heart()));
        for (Vec3 there : SubLevels.everywhere(level, heart, plating.range() + 1)) {
            BlockPos corner = BlockPos.containing(there);
            Space space = new Space(corner, there.subtract(Vec3.atLowerCornerOf(corner)), new ArrayList<>());
            int range = plating.range() + 1;
            for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-range, -range, -range), corner.offset(range, range, range))) {
                if (Vec3.atCenterOf(pos).closerThan(there, plating.range() + 1)) add(level, pos, space);
            }
            space.faces.sort(Comparator.comparing(Face::distance));
            if (!space.faces.isEmpty()) this.spaces.add(space);
        }
    }

    private static void add(Level level, BlockPos pos, Space space) {
        BlockState state = level.getBlockState(pos);
        if (!Breakage.isBreakable(state)) return;
        boolean full = state.isSolidRender(level, pos);
        List<AABB> parts = null;
        for (Direction side : Direction.values()) {
            if (!Breakage.isExposed(level, pos, side)) continue;
            if (parts == null) parts = full ? List.of(new AABB(BlockPos.ZERO)) : state.getShape(level, pos).toAabbs();
            for (int i = 0; i < Math.min(parts.size(), PARTS); i++) space.faces.add(face(parts.get(i), side, pos.subtract(space.corner), space.heart));
        }
    }

    /** From the corner with the lowest numbers. The width is along x, or along z if it faces that way, and the height along y, or along z. */
    private static Face face(AABB part, Direction side, BlockPos at, Vec3 heart) {
        Vec3 middle = part.getCenter().add(side.getStepX() * part.getXsize() / 2, side.getStepY() * part.getYsize() / 2, side.getStepZ() * part.getZsize() / 2);
        float x = (float) (side.getStepX() > 0 ? part.maxX : part.minX), y = (float) (side.getStepY() > 0 ? part.maxY : part.minY), z = (float) (side.getStepZ() > 0 ? part.maxZ : part.minZ);
        float width = (float) (side.getAxis() == Direction.Axis.X ? part.getZsize() : part.getXsize()), height = (float) (side.getAxis() == Direction.Axis.Y ? part.getZsize() : part.getYsize());
        return new Face(side, at.getX() + x + side.getStepX() * ABOVE, at.getY() + y + side.getStepY() * ABOVE, at.getZ() + z + side.getStepZ() * ABOVE, width, height, (float) middle.add(Vec3.atLowerCornerOf(at)).distanceTo(heart));
    }

    /**
     * Moves the origin to the corner of this block, which may be on a ship while the pylon is not, or the other way round.
     *
     * @param poseStack with the origin in the corner of the pylon
     */
    static void enter(PoseStack poseStack, Level level, BlockPos home, BlockPos there, float partialTick) {
        Vec3 corner = Vec3.atLowerCornerOf(there), origin = shown(level, home, there, corner, partialTick);
        Vec3 x = shown(level, home, there, corner.add(1, 0, 0), partialTick).subtract(origin), y = shown(level, home, there, corner.add(0, 1, 0), partialTick).subtract(origin), z = shown(level, home, there, corner.add(0, 0, 1), partialTick).subtract(origin);
        poseStack.mulPose(new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, (float) origin.x, (float) origin.y, (float) origin.z, 1));
    }

    private static Vec3 shown(Level level, BlockPos home, BlockPos there, Vec3 at, float partialTick) {
        return SubLevels.insideShown(level, home, SubLevels.outsideShown(level, there, at, partialTick), partialTick).subtract(Vec3.atLowerCornerOf(home));
    }

    static void render(Plating plating, Level level, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!plating.isShining(partialTick)) {
            ALL.remove(plating);
            return;
        }
        Sheen sheen = ALL.get(plating);
        if (sheen == null || sheen.shine != plating.shines()) ALL.put(plating, sheen = new Sheen(plating, level));
        float front = plating.sinceShine(partialTick) * Plating.PACE, power = 1 - 0.55F * Ease.smooth(front, plating.range() - 4, plating.range() + 3);
        for (Space space : sheen.spaces) {
            poseStack.pushPose();
            enter(poseStack, level, plating.pylon().pos(), space.corner, partialTick);
            VertexConsumer buffer = Light.bright(buffers);
            List<Face> faces = space.faces;
            for (int i = first(faces, front - WIDTH - 1); i < faces.size() && faces.get(i).distance < front + 1; i++) face(poseStack.last(), buffer, faces.get(i), space.heart, front, power);
            poseStack.popPose();
        }
    }

    /** The first one that is at least that far away. */
    private static int first(List<Face> faces, float distance) {
        int low = 0, high = faces.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (faces.get(middle).distance < distance) low = middle + 1;
            else high = middle;
        }
        return low;
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Face face, Vec3 heart, float front, float power) {
        boolean lies = face.side.getAxis() == Direction.Axis.Y, turned = face.side.getAxis() == Direction.Axis.X;
        for (float a = 0; a < face.width - 0.01F; a += CELL) {
            for (float b = 0; b < face.height - 0.01F; b += CELL) {
                float wide = Math.min(CELL, face.width - a), high = Math.min(CELL, face.height - b);
                float x = face.x + (turned ? 0 : a), y = face.y + (lies ? 0 : b), z = face.z + (turned ? a : lies ? b : 0);
                float dx = x - (float) heart.x, dy = y - (float) heart.y, dz = z - (float) heart.z;
                float noise = noise(x, y, z), behind = front - Mth.sqrt(dx * dx + dy * dy + dz * dz) - noise * 0.8F;
                if (behind < 0 || behind > WIDTH) continue;
                float left = 1 - behind / WIDTH, strength = behind < 0.55F ? 0.62F : left * left * (noise > 0.86F ? 0.75F : 0.34F);
                strength *= power;
                if (strength < 0.03F) continue;
                int color = Light.fadeAlpha(behind < 0.55F || noise > 0.86F ? CORE : COLOR, strength);
                float ax = turned ? 0 : wide, az = turned ? wide : 0, by = lies ? 0 : high, bz = lies ? high : 0;
                buffer.addVertex(pose, x, y, z).setColor(color);
                buffer.addVertex(pose, x + ax, y, z + az).setColor(color);
                buffer.addVertex(pose, x + ax, y + by, z + az + bz).setColor(color);
                buffer.addVertex(pose, x, y + by, z + bz).setColor(color);
            }
        }
    }

    /** Always the same for each piece, from 0 to 1. */
    private static float noise(float x, float y, float z) {
        int mixed = Mth.floor(x * 4 + 0.5F) * 73428767 ^ Mth.floor(y * 4 + 0.5F) * 9122713 ^ Mth.floor(z * 4 + 0.5F) * 43828949;
        mixed = (mixed ^ mixed >>> 13) * 1274126177;
        return (mixed >>> 16 & 1023) / 1023F;
    }
}

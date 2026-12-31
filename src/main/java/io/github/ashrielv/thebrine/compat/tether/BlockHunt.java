package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.compat.Pull;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Looks for the nearest blocks of some kind in a part of the world, or on a ship. That may take a few ticks, as it only goes through so many sections in each of them, the nearest ones first. */
final class BlockHunt {
    private record Found(Pull.Spot spot, double distance) {
    }

    private record Part(SectionPos pos, double distance) {
    }

    private final Vec3 from;
    private final double least, range;
    private final int most;
    private final boolean buried;
    private final Predicate<BlockState> kind;
    private final BiPredicate<BlockPos, BlockState> fits;
    private final List<Part> parts = new ArrayList<>();
    private final PriorityQueue<Found> found = new PriorityQueue<>(Comparator.comparingDouble(Found::distance).reversed());
    private int next;

    /**
     * @param box  where they are
     * @param from what they should be close to, as the blocks there see it
     * @param least everything that is not further away than this does not count
     * @param most how many of them it needs
     * @param buried whether it is also about those that nobody can see from anywhere
     * @param kind what they look like. It asks for that very often.
     * @param fits everything else about them
     */
    BlockHunt(BoundingBox box, Vec3 from, double least, double range, int most, boolean buried, Predicate<BlockState> kind, BiPredicate<BlockPos, BlockState> fits) {
        this.from = from;
        this.least = least;
        this.range = range;
        this.most = most;
        this.buried = buried;
        this.kind = kind;
        this.fits = fits;
        int minX = Math.max(box.minX(), Mth.floor(from.x - range)) >> 4, maxX = Math.min(box.maxX(), Mth.floor(from.x + range)) >> 4;
        int minY = Math.max(box.minY(), Mth.floor(from.y - range)) >> 4, maxY = Math.min(box.maxY(), Mth.floor(from.y + range)) >> 4;
        int minZ = Math.max(box.minZ(), Mth.floor(from.z - range)) >> 4, maxZ = Math.min(box.maxZ(), Mth.floor(from.z + range)) >> 4;
        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++) {
            double distance = Math.sqrt(Mth.square(away(from.x, x << 4)) + Mth.square(away(from.y, y << 4)) + Mth.square(away(from.z, z << 4)));
            if (distance <= range) this.parts.add(new Part(SectionPos.of(x, y, z), distance));
        }
        this.parts.sort(Comparator.comparingDouble(Part::distance));
    }

    private static double away(double at, int start) {
        return Math.max(Math.max(start - at, at - start - 16), 0);
    }

    /** Whether it is done. */
    boolean search(ServerLevel level, int sections) {
        for (int i = 0; i < sections && this.next < this.parts.size(); i++) {
            Part part = this.parts.get(this.next++);
            if (this.found.size() >= this.most && part.distance > this.found.peek().distance) {
                this.next = this.parts.size();
                break;
            }
            this.look(level, part.pos);
        }
        return this.next >= this.parts.size();
    }

    private void look(ServerLevel level, SectionPos part) {
        BlockPos corner = part.origin();
        if (level.isOutsideBuildHeight(corner) || !level.isLoaded(corner)) return;
        LevelChunk chunk = level.getChunk(part.x(), part.z());
        int index = chunk.getSectionIndexFromSectionY(part.y());
        if (index < 0 || index >= chunk.getSectionsCount()) return;
        LevelChunkSection section = chunk.getSection(index);
        if (section.hasOnlyAir() || !section.maybeHas(this.kind)) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState state = section.getBlockState(x, y, z);
            if (state.isAir() || !this.kind.test(state)) continue;
            pos.set(corner.getX() + x, corner.getY() + y, corner.getZ() + z);
            double distance = Vec3.atCenterOf(pos).distanceTo(this.from);
            if (distance <= this.least || distance > this.range || this.found.size() >= this.most && distance >= this.found.peek().distance || !this.fits.test(pos, state)) continue;
            Vec3 spot = this.spot(level, pos, state);
            if (spot == null) continue;
            this.found.add(new Found(new Pull.Spot(pos.immutable(), spot), distance));
            if (this.found.size() > this.most) this.found.poll();
        }
    }

    /**
     * Where to point at so that it hits this one, and not those next to it: the middle of the side that one sees best from there.
     *
     * @return null if there are others all around it, unless that does not matter. That also goes for everything in a lake but what is at the top.
     */
    @Nullable
    private Vec3 spot(ServerLevel level, BlockPos pos, BlockState state) {
        FluidState fluid = state.getBlock() instanceof LiquidBlock ? state.getFluidState() : null;
        VoxelShape shape = fluid != null ? Shapes.block() : state.getCollisionShape(level, pos);
        Vec3 middle = Vec3.atCenterOf(pos), best = null;
        double most = -2;
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (Direction side : Direction.values()) {
            BlockState there = level.getBlockState(near.setWithOffset(pos, side));
            if (there.isSolidRender(level, near) || fluid != null && there.getFluidState().getType().isSame(fluid.getType())) continue;
            // Things of any other shape have no such sides.
            if (!Block.isShapeFullBlock(shape)) return shape.isEmpty() ? middle : shape.bounds().getCenter().add(Vec3.atLowerCornerOf(pos));
            Vec3 way = Vec3.atLowerCornerOf(side.getNormal()), at = middle.add(way.scale(fluid != null && side == Direction.UP ? fluid.getHeight(level, pos) - 0.52 : 0.48));
            double facing = this.from.subtract(at).normalize().dot(way);
            if (facing <= most) continue;
            most = facing;
            best = at;
        }
        return best == null && this.buried ? middle : best;
    }

    /** How far away the last one is if there may be more behind that, and otherwise 0. */
    double edge() {
        return this.found.size() < this.most ? 0 : this.found.peek().distance;
    }

    List<Pull.Spot> found() {
        return this.found.stream().map(Found::spot).toList();
    }
}

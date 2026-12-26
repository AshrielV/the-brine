package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

public final class LavaPools {
    private static final int RANGE = 16, HEIGHT = 8;
    private static final Predicate<FluidState> LAVA = state -> state.is(FluidTags.LAVA);

    private LavaPools() {
    }

    /** The top of the lava at this position, if there is room for a head above it. */
    @Nullable
    public static BlockPos surface(BlockGetter level, BlockPos pos) {
        return surface(level, pos, LAVA);
    }

    @Nullable
    public static BlockPos surface(BlockGetter level, BlockPos pos, Predicate<FluidState> hot) {
        if (!hot.test(level.getFluidState(pos))) return null;
        BlockPos.MutableBlockPos top = pos.mutable();
        while (hot.test(level.getFluidState(top.above()))) top.move(0, 1, 0);
        return level.getBlockState(top.above()).isAir() ? top.immutable() : null;
    }

    /** Whether world generation made this: a source that nobody placed. What was placed before version 1.2.1 cannot be told from it. */
    public static boolean isNatural(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).isSource()
                && level.getChunk(pos).getExistingData(Content.PLACED_LAVA).filter(placed -> placed.contains(pos.asLong())).isEmpty();
    }

    public static void rememberPlaced(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.getData(Content.PLACED_LAVA).add(pos.asLong())) chunk.setUnsaved(true);
    }

    /**
     * The closest surface of lava, or whatever else counts, within 16 blocks, only looking at chunks that are loaded.
     * Every 16x16x16 section of the world keeps a list of the blocks in it, so all those without lava take no time.
     */
    @Nullable
    public static BlockPos nearest(ServerLevel level, BlockPos center, Predicate<FluidState> hot) {
        BlockPos own = surface(level, center, hot);
        if (own != null) return own;
        BlockPos from = center.offset(-RANGE, -HEIGHT, -RANGE), to = center.offset(RANGE, HEIGHT, RANGE);
        BlockPos[] nearest = {null};
        SectionPos.betweenClosedStream(
                SectionPos.blockToSectionCoord(from.getX()), SectionPos.blockToSectionCoord(from.getY()), SectionPos.blockToSectionCoord(from.getZ()),
                SectionPos.blockToSectionCoord(to.getX()), SectionPos.blockToSectionCoord(to.getY()), SectionPos.blockToSectionCoord(to.getZ())).forEach(section -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(section.x(), section.z());
            int index = level.getSectionIndexFromSectionY(section.y());
            if (chunk == null || index < 0 || index >= chunk.getSectionsCount()) return;
            LevelChunkSection blocks = chunk.getSection(index);
            if (blocks.hasOnlyAir() || !blocks.maybeHas(state -> hot.test(state.getFluidState()))) return;
            for (BlockPos pos : BlockPos.betweenClosed(
                    Math.max(from.getX(), section.minBlockX()), Math.max(from.getY(), section.minBlockY()), Math.max(from.getZ(), section.minBlockZ()),
                    Math.min(to.getX(), section.maxBlockX()), Math.min(to.getY(), section.maxBlockY()), Math.min(to.getZ(), section.maxBlockZ()))) {
                if (nearest[0] != null && pos.distSqr(center) >= nearest[0].distSqr(center)) continue;
                if (hot.test(chunk.getFluidState(pos)) && chunk.getBlockState(pos.above()).isAir()) nearest[0] = pos.immutable();
            }
        });
        return nearest[0];
    }
}

package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** All the blocks that a beam works on at the same time, and the cracks in them. */
final class Digs {
    /** The game wants a number from everybody who puts cracks into a block. Those below 0 are not mobs. */
    private static final AtomicInteger CRACKS = new AtomicInteger(-1_400_000_000);

    private static final class Dig {
        final BlockState state;
        final int crack = CRACKS.decrementAndGet();
        float done;
        int stage = -1;

        Dig(BlockState state) {
            this.state = state;
        }
    }

    private final Map<BlockPos, Dig> digs = new HashMap<>();

    /** Forgets all of the others, and those that somebody has changed. */
    void keep(ServerLevel level, Set<BlockPos> now) {
        this.digs.entrySet().removeIf(dig -> {
            if (now.contains(dig.getKey()) && level.getBlockState(dig.getKey()) == dig.getValue().state) return false;
            level.destroyBlockProgress(dig.getValue().crack, dig.getKey(), -1);
            return true;
        });
    }

    /**
     * Every tick for each of them.
     *
     * @param share how much of the work this is, where 1 is all of it
     * @return whether that was the last bit
     */
    boolean dig(ServerLevel level, BlockPos pos, float share) {
        BlockState state = level.getBlockState(pos);
        Dig dig = this.digs.computeIfAbsent(pos, one -> new Dig(state));
        dig.done += share;
        if (dig.done >= 1) {
            this.digs.remove(pos);
            level.destroyBlockProgress(dig.crack, pos, -1);
            return true;
        }
        int stage = (int) (dig.done * 10);
        // Clients forget them after a while.
        if (stage != dig.stage || level.getGameTime() % 100 == 0) level.destroyBlockProgress(dig.crack, pos, stage);
        dig.stage = stage;
        return false;
    }

    void clear(ServerLevel level) {
        this.keep(level, Set.of());
    }
}

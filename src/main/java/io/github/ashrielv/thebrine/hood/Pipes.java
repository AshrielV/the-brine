package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds out where caged pipes lead, also through tethers and seekers onto what those hold. */
public final class Pipes {
    /** They may be as long as somebody likes. This is only there so that nobody can bring down a server with them. */
    private static final int MOST = 1 << 16;
    /** One more whenever anything has changed anywhere. */
    private static int changes;

    /**
     * One step on the way.
     *
     * @param pos the next block
     * @param way which way it goes into that
     */
    public record Step(BlockPos pos, Direction way) {
    }

    private Pipes() {
    }

    public static void changed() {
        changes++;
    }

    static int changes() {
        return changes;
    }

    /** The chambers of all prisms that somebody gets to from there, and all combinerators. They always come into a prism through the back, where the pylon would be, and into the others through their sides. */
    static List<BlockPos> ends(ServerLevel level, Step start) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> pipes = new HashSet<>();
        Set<Step> passed = new HashSet<>();
        Deque<Step> open = new ArrayDeque<>(List.of(start));
        while (!open.isEmpty() && pipes.size() < MOST) {
            Step step = open.poll();
            // Whatever is not loaded is not there for now.
            if (!level.isLoaded(step.pos)) continue;
            BlockState state = level.getBlockState(step.pos);
            if (state.getBlock() instanceof CagedPipe) {
                if (!CagedPipe.isOpen(state, step.way.getOpposite()) || !pipes.add(step.pos)) continue;
                for (Direction side : Direction.values()) {
                    if (side == step.way.getOpposite() || !CagedPipe.isOpen(state, side)) continue;
                    Step down = Tethers.down(level, step.pos, side);
                    open.add(down != null ? down : new Step(step.pos.relative(side), side));
                }
            } else if (state.getBlock() instanceof BlazePrism) {
                if (state.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER && state.getValue(BlazePrism.FACING) == step.way && !found.contains(step.pos)) found.add(step.pos);
            } else if (state.getBlock() instanceof BlazeCombinerator) {
                if (BlazeCombinerator.isInput(state, step.way) && !found.contains(step.pos)) found.add(step.pos);
            } else if (passed.add(step)) {
                Step next = Tethers.through(level, step);
                if (next != null) open.add(next);
            }
        }
        return found;
    }
}

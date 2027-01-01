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
import org.jetbrains.annotations.Nullable;
import java.util.Map;
import java.util.LinkedHashMap;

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

    /**
     * All that somebody gets to from somewhere.
     *
     * @param ends    the chambers of prisms, and combinerators. One always comes into a prism through the back, where the pylon would be, and into the others through their sides
     * @param pipes   all pipes on the way, each with the one before it, or with null if it is the first one
     * @param outputs combinerators whose output goes into the same pipes, each with the last pipe before it
     */
    record Reach(List<BlockPos> ends, Map<BlockPos, BlockPos> pipes, Map<BlockPos, BlockPos> outputs) {
        static final Reach NOWHERE = new Reach(List.of(), Map.of(), Map.of());
    }

    private record Visit(Step step, @Nullable BlockPos from) {
    }

    /** Only through pipes of this kind, and nothing that one gets to without any counts. */
    static Reach reach(ServerLevel level, Step start, CagedPipe kind) {
        List<BlockPos> ends = new ArrayList<>();
        Map<BlockPos, BlockPos> pipes = new LinkedHashMap<>(), outputs = new LinkedHashMap<>();
        Set<Step> passed = new HashSet<>();
        Deque<Visit> open = new ArrayDeque<>(List.of(new Visit(start, null)));
        while (!open.isEmpty() && pipes.size() < MOST) {
            Visit visit = open.poll();
            Step step = visit.step;
            // Whatever is not loaded is not there for now.
            if (!level.isLoaded(step.pos)) continue;
            BlockState state = level.getBlockState(step.pos);
            if (state.getBlock() instanceof CagedPipe) {
                if (!state.is(kind) || !CagedPipe.isOpen(state, step.way.getOpposite()) || pipes.containsKey(step.pos)) continue;
                pipes.put(step.pos, visit.from);
                for (Direction side : Direction.values()) {
                    if (side == step.way.getOpposite() || !CagedPipe.isOpen(state, side)) continue;
                    Step down = kind.climbs() ? Tethers.down(level, step.pos, side) : null;
                    open.add(new Visit(down != null ? down : new Step(step.pos.relative(side), side), step.pos));
                }
            } else if (kind.fits(state, step.way)) {
                if (visit.from == null || state.getBlock() instanceof BlazeHood) continue;
                if (state.getBlock() instanceof BlazeCombinerator && !BlazeCombinerator.isInput(state, step.way)) outputs.putIfAbsent(step.pos, visit.from);
                else if (!ends.contains(step.pos)) ends.add(step.pos);
            } else if (kind.climbs() && passed.add(step)) {
                Step next = Tethers.through(level, step);
                if (next != null) open.add(new Visit(next, visit.from));
            }
        }
        return new Reach(ends, pipes, outputs);
    }
}

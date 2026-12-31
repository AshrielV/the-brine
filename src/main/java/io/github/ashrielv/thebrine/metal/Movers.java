package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;

/** Tells the blazes in pylons when blocks become a part of a sub-level, or of the world again. What they bring things to is somewhere else then. */
public final class Movers {
    /** All of them that there are. */
    private static final Set<Follower> ALL = Collections.newSetFromMap(new WeakHashMap<>());

    private Movers() {
    }

    /** Somebody in a pylon who remembers other blocks. */
    public interface Follower {
        Pylon pylon();

        /** Whether there are any at the moment. */
        boolean isFollowing();

        /**
         * @param moving where these blocks are now
         * @param to     where each of them is going to be
         */
        void follow(ServerLevel level, Set<BlockPos> moving, UnaryOperator<BlockPos> to);
    }

    public static void add(Follower one) {
        synchronized (ALL) {
            ALL.add(one);
        }
    }

    /**
     * Blocks are about to go to a sub-level, or away from one.
     *
     * @param blocks where they are now
     * @param to     where each of them is going to be
     */
    public static void tell(ServerLevel level, Iterable<BlockPos> blocks, UnaryOperator<BlockPos> to) {
        List<Follower> all;
        synchronized (ALL) {
            all = new ArrayList<>(ALL);
        }
        // Not before it is a list of its own: the level may make another one while somebody looks for a pylon there.
        all.removeIf(one -> one.pylon().level() != level || !one.isFollowing() || Pylon.at(level, one.pylon().pos()) != one.pylon());
        if (all.isEmpty()) return;
        Set<BlockPos> moving = new HashSet<>();
        for (BlockPos block : blocks) moving.add(block.immutable());
        for (Follower one : all) one.follow(level, moving, to);
    }
}

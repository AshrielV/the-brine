package io.github.ashrielv.thebrine.hood;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Remembers where the pipe leads that begins somewhere. */
final class Outlet {
    /** Ticks between two looks at where that is if nothing seems to have changed. */
    private static final int AGAIN = 40;

    private Pipes.Reach reach = Pipes.Reach.NOWHERE;
    private int seen = -1;
    private long looked;

    void look(ServerLevel level, Pipes.Step start, CagedPipe kind) {
        long now = level.getGameTime();
        if (this.seen == Pipes.changes() && now < this.looked + AGAIN && now >= this.looked) return;
        this.seen = Pipes.changes();
        this.looked = now;
        this.reach = Pipes.reach(level, start, kind);
    }

    boolean isEmpty() {
        return this.reach.ends().isEmpty();
    }

    Pipes.Reach reach() {
        return this.reach;
    }

    /** The one of them that this is, or null if it does not lead there. */
    @Nullable
    Port find(ServerLevel level, @Nullable UUID goal) {
        if (goal != null) for (BlockPos end : this.reach.ends()) if (at(level, end) instanceof Port port && port.id().equals(goal)) return port;
        return null;
    }

    @Nullable
    private static Port at(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof Port port ? port : null;
    }
}

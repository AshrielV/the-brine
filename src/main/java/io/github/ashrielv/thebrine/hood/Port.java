package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Where blazes may go: into the back of a prism, or into a combinerator on the way to one. */
public interface Port {
    /** How many combinerators there may be one after the other. This is only there as two of them could lead to each other. */
    int DEPTH = 16;

    /** Which one it is, for the networks of hoods. */
    UUID id();

    /** Whether it goes on from there to a prism. */
    boolean isOpen(ServerLevel level, int depth);

    /** Whether there is a reason for any blaze to come. */
    boolean wants(ServerLevel level, int depth);

    /**
     * Every tick, from all pylons that have a way there.
     *
     * @param value    what the panel for the prism says
     * @param signal   the redstone signal into the pylon
     * @param active   whether its blaze is in the pipe
     * @param combined whether it has come through a combinerator
     */
    void support(ServerLevel level, Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined, int depth);
}

package io.github.ashrielv.thebrine.compat.tether;

/** What the panel of a link says that its prism should be pointed at. */
interface Quarry {
    boolean isMobs();

    boolean isShips();

    /** Blocks that are not on any sub-level. */
    boolean isWorld();

    /** Whether that is about blocks that should break. */
    boolean isBlocks();

    /** Whether players are a part of it, so that their heads mean them, and not the blocks. */
    boolean isPlayers();
}

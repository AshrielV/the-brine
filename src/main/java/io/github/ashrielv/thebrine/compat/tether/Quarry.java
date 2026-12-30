package io.github.ashrielv.thebrine.compat.tether;

/** What the panel of a link says that its prism should be pointed at. */
interface Quarry {
    boolean isMobs();

    boolean isShips();

    /** Blocks that are not on any sub-level. */
    boolean isWorld();
}

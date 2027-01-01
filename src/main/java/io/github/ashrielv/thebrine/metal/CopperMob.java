package io.github.ashrielv.thebrine.metal;

/** What clients need to know about a Flicker or blaze of copper. */
public interface CopperMob extends MetalMob {
    /** Ticks in which the pieces fall, and in which they rise again. */
    int FALL = 50, RISE = 46;
    /** Ticks for which it still lies there when its pile has been placed, which clients take a moment to show. */
    int LINGER = 3;

    /** From 0 for bright copper to 1 for green all over. */
    float oxidation();

    /** Whether it has been waxed, and stays just as green as it is. Only the server knows. */
    boolean isWaxed();

    void wax(boolean waxed);

    /** An axe takes off the wax, or some of the green if there is none. */
    void scrape();

    /** How far its last kick went, in blocks from its middle. */
    float kickReach();

    /** Whom of bronze it works for. */
    Duty duty();

    /** What it plays on when there is one of brass. */
    Horn horn();

    /** The rods that it has lent to somebody. */
    Loans loans();

    /** Whether it is falling to pieces or coming back from that, and cannot do anything else. */
    default boolean isStiff() {
        return this.moves().is(Move.COLLAPSE) || this.moves().is(Move.AWAKEN);
    }

    /** Whether there is a pile in its place already. */
    default boolean isGone() {
        return this.moves().is(Move.COLLAPSE) && this.moves().phase() > 0 && this.moves().ticks() >= FALL;
    }
}

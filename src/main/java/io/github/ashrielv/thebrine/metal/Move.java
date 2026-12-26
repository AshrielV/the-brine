package io.github.ashrielv.thebrine.metal;

/** Everything a metal Flicker or blaze can be busy with. How long each part takes is up to the mob. */
public enum Move {
    NONE,
    /** Lead: whirls with rods held out. */
    SPIN,
    /** Lead Flicker: spits a glob. */
    LOB,
    /** Lead blaze: throws a rod. */
    HURL,
    /** Platinum. */
    BEAM,
    /** Gold Flicker: sends a mote to an ally. */
    BLESS,
    /** Iron: breathes fire. */
    BREATH,
    /** Iron Flicker: a bump with the head. */
    BASH,
    /** Dawnstone Flicker. */
    SHOOT,
    /** Dawnstone blaze: a ray from one of its rods. */
    RAY,
    /** Dawnstone blaze: calls up a huge ball of ember. */
    COMET,
    /** Silver Flicker. */
    SPIKE,
    /** Silver blaze: a fan of spikes. */
    HALO;

    private static final Move[] ALL = values();

    static Move at(int index) {
        return ALL[index];
    }
}

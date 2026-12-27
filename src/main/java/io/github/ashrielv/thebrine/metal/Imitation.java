package io.github.ashrielv.thebrine.metal;

import javax.annotation.Nullable;

/** What an invar Flicker makes of the powers of the others. It has one rod for each: the same as theirs, only with less behind it, and it takes longer until it can do it again. */
public enum Imitation {
    /** One rod instead of two whirls around it. */
    WHIRL(Metal.LEAD, 0, 2.2, 1, 72, 170),
    /** The light out of its eyes, but not as bright. */
    BEAM(Metal.PLATINUM, 4, 12, 20, 38, 140),
    /** A gift for a friend that does not last as long. */
    MOTE(Metal.GOLD, 6, 14, 18, 28, 170),
    /** A short breath of fire. */
    BREATH(Metal.IRON, 1.5, 4, 30, 66, 190),
    /** A small shot out of a single barrel. */
    SHOT(Metal.DAWNSTONE, 5, 13, 14, 24, 120),
    /** A spike that does not go as deep. */
    SPIKE(Metal.SILVER, 6, 14, 20, 30, 130),
    /** A kick that does not send anybody far. */
    KICK(Metal.COPPER, 0.8, 2.8, 11, 24, 90),
    /** Throws the only rod it has for that, and has to wait for it. */
    THROW(Metal.TIN, 2.5, 8, 9, 17, 70),
    /** Bats something away that flies at it. */
    BAT(Metal.ZINC, 0, 0, 2, 13, 110),
    /** A jab and a hop backwards. */
    JAB(Metal.ALUMINUM, 0.6, 1.8, 5, 14, 80),
    /** Lightning that does not reach far. */
    BOLT(Metal.ELECTRUM, 3, 8, 15, 25, 120),
    /** A rod on a magnetic tether. */
    STRIKE(Metal.NICKEL, 2.5, 7, 11, 28, 110),
    /** Parries a blow. */
    PARRY(Metal.BRONZE, 0, 0, 2, 15, 180),
    /** One pipe is only good for a whistle. */
    WHISTLE(Metal.BRASS, 4, 9, 9, 26, 180),
    /** A small wall that does not hold for long. */
    WALL(Metal.CONSTANTAN, 3, 9, 12, 26, 230),
    /** Beats a blow aside and stabs back with the same rod. */
    RIPOSTE(Metal.MITHRIL, 0, 2.6, 5, 15, 200),
    /** Taps its rod against another one, for a small wave of radiation. */
    CHIRP(Metal.URANIUM, 0, 3.6, 13, 27, 160);

    public final Metal metal;
    /** From how close and how far away it uses that. */
    final double near, far;
    /** Ticks until it happens, and until the rod is back. */
    public final int act, end;
    /** Ticks until it can do that again. */
    final int rest;

    Imitation(Metal metal, double near, double far, int act, int end, int rest) {
        this.metal = metal;
        this.near = near;
        this.far = far;
        this.act = act;
        this.end = end;
        this.rest = rest;
    }

    /** Whether it only does that when somebody else has begun. */
    boolean isReaction() {
        return this == BAT || this == PARRY || this == RIPOSTE;
    }

    /** Whether it has nothing to do with the one it fights. */
    boolean isForFriends() {
        return this == MOTE;
    }

    @Nullable
    public static Imitation of(@Nullable Metal metal) {
        for (Imitation imitation : values()) if (imitation.metal == metal) return imitation;
        return null;
    }
}

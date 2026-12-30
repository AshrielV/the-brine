package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.TinCry;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What it is good for to point a prism at something, which depends on who is in its pylon, and on whether there is fuel. Whatever only does something right in front of the nozzle, or to its own ship, is nothing that a tether could do by itself.
 *
 * @param attacks what one can choose if it hurts somebody, and nothing for all others
 * @param reaches the same if it takes hold of something, or brings something somewhere
 * @param range   how far away that may be from the nozzle, in blocks
 * @param filter  what else one can tell it
 * @param walls   whether they stop it
 */
record Purpose(List<AttackMode> attacks, List<ReachMode> reaches, double range, List<Filter> filter, boolean walls) {
    /** What fits into the lower slot of a link. */
    enum Filter {BLOCK, FLUID, MOB}

    static final Purpose NONE = new Purpose(List.of(), List.of(), 0, List.of(), true);
    private static final List<AttackMode> BREATHS = List.of(AttackMode.HOSTILE, AttackMode.ALL), SHOTS = List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS), SEEKS = List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.WORLD);
    /** How far a seeker looks if there is no prism. */
    private static final double BLIND = 64;

    /**
     * What a seeker looks for. It finds as much as the prism at the end of all that it turns could point at.
     *
     * @param end what that one is good for
     * @param arm how far away it is from the seeker
     */
    static Purpose seeking(Purpose end, double arm) {
        List<Filter> filter = end.filter.contains(Filter.FLUID) ? List.of(Filter.values()) : List.of(Filter.BLOCK, Filter.MOB);
        return new Purpose(SEEKS, List.of(), (end.isNothing() ? BLIND : end.range) + arm, filter, end.isNothing() || end.walls);
    }

    /** @param metal null for an ordinary blaze */
    static Purpose of(@Nullable Metal metal, boolean fueled) {
        if (metal == null) return attack(SHOTS, 48);
        return switch (metal) {
            case IRON -> attack(SHOTS, fueled ? 14 : 11);
            case LEAD -> attack(SHOTS, fueled ? 48 : 64);
            case SILVER -> attack(List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.BOSSES), 64);
            case URANIUM -> attack(SHOTS, fueled ? 128 : 64);
            case PLATINUM -> attack(List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.BLOCKS), fueled ? 32 : 16);
            // Neither of these does anything to blocks, so there is no use in ships.
            case TIN -> new Purpose(BREATHS, List.of(), fueled ? TinCry.FUELED_RANGE : TinCry.RANGE, List.of(Filter.MOB), false);
            case ALUMINUM -> new Purpose(BREATHS, List.of(), 24, List.of(Filter.MOB), true);
            case ZINC -> fueled ? reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), ZincBeam.FUELED_RANGE, Filter.BLOCK) : new Purpose(BREATHS, List.of(), ZincBeam.RANGE, List.of(Filter.MOB), true);
            case NICKEL -> reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), fueled ? NickelTether.FUELED_RANGE : NickelTether.RANGE, Filter.BLOCK);
            case COPPER -> reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), 64, Filter.FLUID);
            case DAWNSTONE -> reach(List.of(ReachMode.WORLD, ReachMode.SHIPS, ReachMode.MOBS), fueled ? 64 : 32, Filter.BLOCK, Filter.MOB);
            default -> NONE;
        };
    }

    private static Purpose attack(List<AttackMode> modes, double range) {
        return new Purpose(modes, List.of(), range, List.of(Filter.BLOCK, Filter.MOB), true);
    }

    private static Purpose reach(List<ReachMode> modes, double range, Filter... filter) {
        return new Purpose(List.of(), modes, range, List.of(filter), true);
    }

    boolean isNothing() {
        return this.attacks.isEmpty() && this.reaches.isEmpty();
    }
}

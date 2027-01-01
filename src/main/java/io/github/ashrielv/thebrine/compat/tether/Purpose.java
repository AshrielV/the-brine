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
 * @param digs    whether it breaks them, so that they only do so for a while
 */
record Purpose(List<AttackMode> attacks, List<ReachMode> reaches, double range, List<Filter> filter, boolean walls, boolean digs) {
    /** What fits into the lower slot of a link. */
    enum Filter {BLOCK, FLUID, MOB}

    static final Purpose NONE = new Purpose(List.of(), List.of(), 0, List.of(), true, false);
    private static final List<AttackMode> BREATHS = List.of(AttackMode.HOSTILE, AttackMode.ALL), SHOTS = List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS),
            BREAKS = List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.BLOCKS), SEEKS = List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.WORLD);
    /** For a foolglass, which may aim for anything, with whatever weapon there is next to it. So it goes by what it sees. */
    static final Purpose GLASS = new Purpose(BREAKS, List.of(), 128, List.of(Filter.BLOCK, Filter.MOB), true, false);
    /** How far a seeker looks if there is no prism. */
    private static final double BLIND = 64;
    /** Nobody looks any further than this, as there is not much of the world that is loaded beyond that. */
    private static final double FARTHEST = 192;

    /**
     * What a seeker looks for. It finds as much as the prism at the end of all that it turns could point at.
     *
     * @param end what that one is good for
     * @param arm how far away it is from the seeker
     */
    static Purpose seeking(Purpose end, double arm) {
        List<Filter> filter = end.filter.contains(Filter.FLUID) ? List.of(Filter.values()) : List.of(Filter.BLOCK, Filter.MOB);
        return new Purpose(SEEKS, List.of(), (end.isNothing() ? BLIND : end.range) + arm, filter, end.isNothing() || end.walls, end.digs);
    }

    /** @param might how many blazes a combinerator has made into one, see {@link PrismPower#might} */
    static Purpose of(@Nullable Metal metal, boolean fueled, int might) {
        Purpose one = of(metal, fueled);
        if (might <= 1 || one.isNothing()) return one;
        double more = switch (metal) {
            // These do not get any further, only more of it.
            case null -> 1;
            case LEAD, SILVER, COPPER -> 1;
            case URANIUM, ZINC, NICKEL -> might;
            default -> Math.sqrt(might);
        };
        return new Purpose(one.attacks, one.reaches, Math.min(one.range * more, FARTHEST), one.filter, one.walls, one.digs);
    }

    /** @param metal null for an ordinary blaze */
    private static Purpose of(@Nullable Metal metal, boolean fueled) {
        // The small charges go out at every wall, and only the large ones blow it up.
        if (metal == null) return fueled ? attack(BREAKS, 48, true) : attack(SHOTS, 48, false);
        return switch (metal) {
            case IRON -> attack(SHOTS, fueled ? 14 : 11, false);
            case LEAD -> fueled ? attack(SHOTS, 48, false) : attack(BREAKS, 64, true);
            case SILVER -> attack(List.of(AttackMode.HOSTILE, AttackMode.ALL, AttackMode.SHIPS, AttackMode.BOSSES), 64, false);
            case URANIUM -> fueled ? attack(BREAKS, 128, true) : attack(SHOTS, 64, false);
            case PLATINUM -> attack(BREAKS, fueled ? 32 : 16, true);
            // Neither of these does anything to blocks, so there is no use in ships.
            case TIN -> new Purpose(BREATHS, List.of(), fueled ? TinCry.FUELED_RANGE : TinCry.RANGE, List.of(Filter.MOB), false, false);
            case ALUMINUM -> new Purpose(BREATHS, List.of(), 24, List.of(Filter.MOB), true, false);
            case ZINC -> fueled ? reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), ZincBeam.FUELED_RANGE, Filter.BLOCK) : new Purpose(BREATHS, List.of(), ZincBeam.RANGE, List.of(Filter.MOB), true, false);
            case NICKEL -> reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), fueled ? NickelTether.FUELED_RANGE : NickelTether.RANGE, Filter.BLOCK);
            case COPPER -> reach(List.of(ReachMode.WORLD, ReachMode.SHIPS), 64, Filter.FLUID);
            case DAWNSTONE -> new Purpose(List.of(), fueled ? List.of(ReachMode.WORLD, ReachMode.SHIPS, ReachMode.MOBS, ReachMode.BLOCKS) : List.of(ReachMode.WORLD, ReachMode.SHIPS, ReachMode.MOBS), fueled ? 64 : 32,
                    List.of(Filter.BLOCK, Filter.MOB), true, fueled);
            default -> NONE;
        };
    }

    private static Purpose attack(List<AttackMode> modes, double range, boolean digs) {
        return new Purpose(modes, List.of(), range, List.of(Filter.BLOCK, Filter.MOB), true, digs);
    }

    private static Purpose reach(List<ReachMode> modes, double range, Filter... filter) {
        return new Purpose(List.of(), modes, range, List.of(filter), true, false);
    }

    boolean isNothing() {
        return this.attacks.isEmpty() && this.reaches.isEmpty();
    }
}

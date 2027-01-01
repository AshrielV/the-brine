package io.github.ashrielv.thebrine.api;

import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** A Blaze Prism. The signal into its pylon is something else: that is {@code the_brine:pylon_signal} of the pylon, see {@link Tunable}. Everything in here only works on servers. */
public interface Prism {
    /**
     * From now on this is its signal, no matter what redstone says, until somebody calls {@link #release}, another blaze gets in there, or it is loaded anew. A blaze has to be up there for that to do anything.
     *
     * @param strength from 0, which switches it off, to 15. A copper one fetches as long as it is on.
     * @param sides    from where that comes, which only matters for a nickel one: with one side the anchor keeps to a rail in that direction, and without any it slides wherever it wants
     * @return false if there is no blaze that belongs to it
     */
    boolean fire(int strength, Direction... sides);

    /** Redstone decides again. */
    void release();

    /** The signal that counts right now, from 0 to 15. */
    int strength();

    /** How many blazes a combinerator has made into the one in there, or 1. All that it does is about that much larger. */
    int magnitude();

    /** From which sides that comes, without the two ends of the prism. */
    Set<Direction> sides();

    /** Whether a signal would do something right now: the blaze is up there, and does not have to reload. One of uranium has to have gathered enough for a strike. */
    boolean isReady();

    /** Whether there is also no use in waiting any longer. With fuel, silver takes more the longer it waits, and uranium always strikes harder. */
    boolean isFullyCharged();

    /** Ticks until it has reloaded, or 0. */
    int reloading();

    /** Whether an iron one waits without building up pressure, so that its next signal starts with an ordinary jet instead of a blow. */
    boolean isHeldBack();

    /** This is saved with the prism. */
    void setHeldBack(boolean heldBack);

    /** What a copper one has fetched so far: which fluid, and how much of it in mB. */
    FluidStack fetched();

    /** How much of that fits in, in mB. */
    int fetchedCapacity();

    /** For both halves of it. */
    @Nullable
    static Prism at(BlockGetter level, BlockPos pos) {
        return PrismEntity.at(level, pos);
    }
}

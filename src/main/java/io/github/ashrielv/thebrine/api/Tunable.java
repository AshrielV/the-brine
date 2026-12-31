package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A number of one of the blocks of this mod that a redstone signal turns up and down. Other mods may use all of this: read it, set it, and decide themselves what the signal is.
 * Most of them have a setting as well, which is what players choose at the panel of the block. The signal always goes through all of that, and never beyond: no signal is {@link #least}, and 15 is the setting.
 * Nobody has to keep one of these for long. {@link #at} always has the current ones.
 */
public interface Tunable {
    /** What {@link #signal} can be at most. */
    int STRONGEST = 15;

    /** Which one it is, such as {@code the_brine:foolglass_arc}. */
    ResourceLocation id();

    /** The smallest value that there is. */
    int least();

    /** The largest value that somebody can choose. This may depend on whether there is fuel. */
    int most();

    /** What somebody has chosen, or {@link #most} if there is nothing to choose. */
    int setting();

    /** Whether {@link #set} does anything. */
    boolean canSet();

    /** As if somebody had chosen that at the panel. Too large or too small numbers count as the last ones that make sense. Only on servers. */
    void set(int setting);

    /** The signal that counts right now, from 0 to 15. */
    int signal();

    /** From now on this is the signal, no matter what redstone says, until somebody calls {@link #release} or the block is loaded anew. All values of the same block that depend on the same signal hear of it. Only on servers. */
    void force(int signal);

    /** Redstone decides again. */
    void release();

    /** Whether somebody has called {@link #force}. */
    boolean isForced();

    /** What the block really does with the setting and the signal at the moment. */
    double value();

    /** What comes after the number, such as {@code °} or {@code m}. May be empty. */
    String unit();

    /** A block entity with some of them. */
    interface Holder {
        List<Tunable> tunables();
    }

    /** All that there are at this place, on both sides. The list is empty for all blocks without any. */
    static List<Tunable> at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Holder holder ? holder.tunables() : List.of();
    }

    /** The one with this name, or null. */
    @Nullable
    static Tunable at(BlockGetter level, BlockPos pos, ResourceLocation id) {
        for (Tunable one : at(level, pos)) if (one.id().equals(id)) return one;
        return null;
    }
}

package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.compat.tether.GlassEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.hood.Pipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/** A blaze tether holds a sub-level of Sable, and the cogs of Create turn it. Without one of both there is no such block, and no link for it. All that needs those two is in the package next to this, which nobody touches without asking here first. The same goes for a blaze seeker. */
public final class Tethers {
    private static final boolean LOADED = SubLevels.isLoaded() && CreateMod.isLoaded();

    private Tethers() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        if (LOADED) TetherParts.listen(modBus, bus);
    }

    public static void addItems(Consumer<ItemLike> tab) {
        if (LOADED) TetherParts.addItems(tab);
    }

    /** Where the tether is that holds this sub-level, or null if it is free. */
    @Nullable
    public static BlockPos holder(ServerLevel level, UUID ship) {
        return LOADED ? TetherParts.holder(level, ship) : null;
    }

    // For caged pipes

    /** Whether a pipe that goes this way ends at one of the two ends of a tether or a seeker there. */
    public static boolean isEnd(BlockState state, Direction way) {
        return LOADED && TetherParts.isEnd(state, way);
    }

    /** Whether this block is the one that a tether holds, and that tether is on this side of it. */
    public static boolean isAbove(ServerLevel level, BlockPos pos, Direction side) {
        return LOADED && TetherParts.down(level, pos, side) != null;
    }

    /** From such a block down through its tether, or null if there is none on that side. */
    @Nullable
    public static Pipes.Step down(ServerLevel level, BlockPos pos, Direction side) {
        return LOADED ? TetherParts.down(level, pos, side) : null;
    }

    /** Into a tether, and out of it at the other end, or null if there is none. */
    @Nullable
    public static Pipes.Step through(ServerLevel level, Pipes.Step step) {
        return LOADED ? TetherParts.through(level, step) : null;
    }

    /** A foolglass that a tether can aim with. Only if there are any. */
    public static BlockEntity newGlass(BlockPos pos, BlockState state) {
        return Glass.make(pos, state);
    }

    /** Apart from the rest, as Java wants to know at once whether that really is a block entity, and Create may not be there. */
    private static final class Glass {
        static BlockEntity make(BlockPos pos, BlockState state) {
            return new GlassEntity(pos, state);
        }
    }
}

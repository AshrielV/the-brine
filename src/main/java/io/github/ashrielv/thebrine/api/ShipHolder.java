package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A Blaze Tether or a Blaze Seeker, and the sub-level that it holds. Tethers are {@link Turret}s as well. Everything that changes something only works on servers. */
public interface ShipHolder {
    /** As if somebody had clicked on it with an empty hand: in the next tick it makes a sub-level of what is on top of it. Returns false if there is nothing to take, if it already holds something, or if there is no Flicker in it. */
    boolean takeHold();

    /** As if somebody had sneaked and clicked on it: in the next tick it puts everything back to where it was. Returns false if it holds nothing. */
    boolean letGo();

    /** The id of the sub-level that it holds, or null. */
    @Nullable
    UUID heldShip();

    @Nullable
    static ShipHolder at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ShipHolder holder ? holder : null;
    }
}

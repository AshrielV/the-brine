package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A Tether Link, which says what its tether or seeker goes after. Everything that changes something only works on servers, and is saved with the link. */
public interface TargetLink {
    /** The ids of the sub-levels that it never goes after, and does not dig through. Its own ones never count anyway. */
    Set<UUID> sparedShips();

    /** Instead of all that it has spared before. */
    void spareShips(Collection<UUID> ships);

    /** The id of the only sub-level that it goes after, or null if it may be any. Prisms that break blocks still dig through others that are in the way, unless those are spared. */
    @Nullable
    UUID onlyShip();

    /** This is only about sub-levels. Whether it also goes after mobs is up to {@link #setTargets}. */
    void setOnlyShip(@Nullable UUID ship);

    /** The kinds of targets that there are for what is in its prism right now, such as {@code hostile}, {@code all}, {@code ships}, {@code bosses}, {@code blocks}, {@code world} and {@code mobs}. */
    List<String> targetChoices();

    /** One of {@link #targetChoices}, or an empty string if there is nothing to choose. */
    String targets();

    /** Returns false if that is not one of {@link #targetChoices}. */
    boolean setTargets(String targets);

    ItemStack targetFilter();

    /** Returns false if that is nothing it could look for. An empty stack always works. */
    boolean setTargetFilter(ItemStack filter);

    /** Whether its tether fires by itself, or only aims. */
    boolean firesByItself();

    /** The same as the panel of the tether. Returns false if it belongs to no tether. */
    boolean setFiresByItself(boolean fires);

    @Nullable
    static TargetLink at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TargetLink link ? link : null;
    }
}

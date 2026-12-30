package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.compat.tether.TetherItem;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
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

    /** Runs on both sides. Returns whether the click was for the tether. */
    public static boolean capture(Player player, Mob mob, InteractionHand hand, ItemStack stack) {
        return LOADED && TetherItem.capture(player, mob, hand, stack);
    }
}

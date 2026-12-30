package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.create.Footprint;
import io.github.ashrielv.thebrine.compat.create.InvarMason;
import io.github.ashrielv.thebrine.compat.create.LitParts;
import io.github.ashrielv.thebrine.compat.create.PrismReadings;
import io.github.ashrielv.thebrine.compat.create.PrismUnpacking;
import io.github.ashrielv.thebrine.compat.create.WorkingPylon;
import io.github.ashrielv.thebrine.metal.DiscPlayer;
import io.github.ashrielv.thebrine.metal.Dynamo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Blazes only work in their pylons if there is Create. All that needs it is in the package next to this, which nobody touches without asking here first. */
public final class CreateMod {
    private static final boolean LOADED = ModList.get().isLoaded("create");

    private CreateMod() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        if (!LOADED) return;
        modBus.addListener(WorkingPylon::registerTank);
        modBus.addListener(Dynamo::register);
        modBus.addListener(DiscPlayer::register);
        modBus.addListener(EmberLinks::register);
        modBus.addListener(LitParts::register);
        modBus.addListener(PrismUnpacking::register);
        PrismReadings.listen(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> ArmPlacement.register(event.registrar("1").optional()));
        ArmPlacement.listen(bus);
        bus.addListener(EventPriority.HIGHEST, (EntityJoinLevelEvent event) -> InvarMason.catchDrops(event));
    }

    /** Only if {@link #isLoaded()}. */
    public static BlockEntity newPylon(BlockPos pos, BlockState state) {
        // Java looks at what this class returns before anybody calls it, so nothing in here may make one of those itself.
        return WorkingPylon.create(pos, state);
    }

    /** Whether a click with this is about choosing where the nickel, copper or tin blaze in it should reach. */
    public static boolean isChoosing(ItemStack stack, Level level, BlockPos pos) {
        return LOADED && ArmPlacement.isChoosing(stack, level, pos);
    }

    /** Whether somebody has to sneak to put this one down, as a click plans the patrol of a bronze blaze. */
    public static boolean isPlacedSneaking(ItemStack stack) {
        return LOADED && ArmPlacement.isPlaced(stack);
    }

    /** On clients: a pylon does not fit there. Returns false if there is no Create to say so. */
    public static boolean showFootprint(Player player, BlockPos pos, Direction top, int color) {
        if (LOADED) Footprint.show(player, pos, top, color);
        return LOADED;
    }

    /** On servers, after somebody has put this down. */
    public static void askForPoints(ItemStack stack, Player player, BlockPos pos) {
        if (LOADED) ArmPlacement.ask(stack, player, pos);
    }
}

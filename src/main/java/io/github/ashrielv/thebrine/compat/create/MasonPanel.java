package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/** The plaque of a pylon with an invar blaze. There is more to choose than fits on it, and a slot, so a click opens a window. */
final class MasonPanel extends ScrollOptionBehaviour<ReplaceMode> {
    private final WorkingPylon pylon;

    MasonPanel(WorkingPylon pylon) {
        super(ReplaceMode.class, Component.translatable("the_brine.pylon.schematic"), pylon, new Plaque());
        this.pylon = pylon;
        this.value = ReplaceMode.ANY.ordinal();
    }

    @Override
    public boolean acceptsValueSettings() {
        return false;
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && this.pylon.pylon().job() instanceof InvarMason mason) mason.open(server);
    }
}

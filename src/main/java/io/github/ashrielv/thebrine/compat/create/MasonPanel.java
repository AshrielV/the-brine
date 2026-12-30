package io.github.ashrielv.thebrine.compat.create;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Consumer;

/** The plaque of a pylon with an invar blaze, also while there is a prism on top of it. There is more to choose than fits on it, and a slot, so a click opens a window. */
final class MasonPanel extends Options<ReplaceMode> {
    private final Consumer<ServerPlayer> window;

    MasonPanel(Component label, WorkingPylon pylon, Consumer<ServerPlayer> window) {
        super(ReplaceMode.class, label, pylon);
        this.window = window;
        this.value = ReplaceMode.ANY.ordinal();
    }

    @Override
    public boolean acceptsValueSettings() {
        return false;
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) this.window.accept(server);
    }
}

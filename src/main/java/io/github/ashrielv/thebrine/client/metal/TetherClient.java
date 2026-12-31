package io.github.ashrielv.thebrine.client.metal;

import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import io.github.ashrielv.thebrine.compat.create.PylonSummary;
import io.github.ashrielv.thebrine.compat.tether.TetherEntity;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.compat.tether.Trigger;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Everything about blaze tethers that only clients have to know. Nobody touches this class without Sable and Create. */
public final class TetherClient {
    /** The one that this player has told to fire last, and whether they have clicked since the last tick. */
    @Nullable
    private static BlockPos firing;
    private static boolean clicked;

    private TetherClient() {
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(TetherParts.TETHER_ENTITY.get(), context -> new TetherRenderer(context.getModelSet()));
            event.registerBlockEntityRenderer(TetherParts.SEEKER_ENTITY.get(), context -> new TetherRenderer(context.getModelSet()));
            event.registerBlockEntityRenderer(TetherParts.LINK_ENTITY.get(), SmartBlockEntityRenderer::new);
        });
        modBus.addListener((RegisterClientExtensionsEvent event) -> event.registerItem(new IClientItemExtensions() {
            private TetherRenderer.Carried renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) this.renderer = new TetherRenderer.Carried();
                return this.renderer;
            }
        }, TetherParts.BLAZE_TETHER_ITEM.get(), TetherParts.BLAZE_SEEKER_ITEM.get()));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            PylonSummary.describe(TetherParts.BLAZE_TETHER_ITEM.get(), "the_brine.tether.summary");
            PylonSummary.describe(TetherParts.BLAZE_SEEKER_ITEM.get(), "the_brine.seeker.summary");
            PylonSummary.describe(TetherParts.TETHER_LINK_ITEM.get(), "the_brine.link.summary");
        }));
        bus.addListener(TetherClient::click);
        bus.addListener(TetherClient::pick);
        bus.addListener(TetherClient::tick);
        ShotCamera.listen(bus);
    }

    @Nullable
    private static BlockPos steered() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        TetherEntity tether = TetherEntity.steeredBy(player);
        HelmEntity helm = tether == null ? HelmEntity.steeredBy(player) : null;
        return tether != null ? tether.getBlockPos() : helm != null ? helm.getBlockPos() : null;
    }

    /** Whoever aims with a tether does not hit anything with their own hand. */
    private static void click(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || steered() == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        clicked = true;
    }

    /** Nor do they pick any blocks. The game itself would only ask about that if there was one within reach. */
    private static void pick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || steered() == null) return;
        boolean picks = false;
        while (minecraft.options.keyPickItem.consumeClick()) picks = true;
        if (picks) ShotCamera.ask();
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos tether = steered();
        boolean down = tether != null && minecraft.screen == null && (clicked || minecraft.options.keyAttack.isDown());
        clicked = false;
        BlockPos now = down ? tether : null;
        if (now == null ? firing == null : now.equals(firing)) return;
        if (minecraft.getConnection() != null) PacketDistributor.sendToServer(now != null ? new Trigger(now, true) : new Trigger(firing, false));
        firing = now;
    }
}

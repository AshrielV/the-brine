package io.github.ashrielv.thebrine.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.client.metal.RidingBars;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The events for this are only fired for hands that hold something, or are visible at all. */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void theBrine$showRidingBars(float partialTick, PoseStack poseStack, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, CallbackInfo info) {
        RidingBars.render(player, partialTick, poseStack, buffers, light);
    }
}

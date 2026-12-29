package io.github.ashrielv.thebrine.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shows on the plaques of a pylon with a tin blaze what it is told to pick up. Only for clients with Create. */
public final class FilterSlot {
    private FilterSlot() {
    }

    public static void render(BlockEntity pylon, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (pylon instanceof SmartBlockEntity smart) FilteringRenderer.renderOnBlockEntity(smart, partialTick, poseStack, buffers, light, overlay);
    }
}

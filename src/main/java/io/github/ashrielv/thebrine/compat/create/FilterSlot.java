package io.github.ashrielv.thebrine.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** Shows on the plaques of a pylon with a tin blaze what it is told to pick up, and with an invar blaze the schematic, or what it shall make. Only for clients with Create. */
public final class FilterSlot {
    private FilterSlot() {
    }

    public static void render(BlockEntity pylon, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (pylon instanceof SmartBlockEntity smart) FilteringRenderer.renderOnBlockEntity(smart, partialTick, poseStack, buffers, light, overlay);
        if (!(pylon instanceof WorkingPylon working) || pylon.getLevel() == null) return;
        ItemStack shown = working.hasPrism() ? working.pylon().power() instanceof InvarEtcher etcher ? etcher.filter() : ItemStack.EMPTY : working.pylon().job() instanceof InvarMason mason ? mason.schematic() : ItemStack.EMPTY;
        if (shown.isEmpty()) return;
        Plaque plaque = new Plaque();
        // Create shows what it does with other blocks to those who look at it.
        Direction seen = Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(pylon.getBlockPos()) ? hit.getDirection() : null;
        for (Direction side : Direction.values()) {
            if (side == seen) continue;
            plaque.fromSide(side);
            if (!plaque.shouldRender(pylon.getLevel(), pylon.getBlockPos(), pylon.getBlockState())) continue;
            poseStack.pushPose();
            plaque.transform(pylon.getLevel(), pylon.getBlockPos(), pylon.getBlockState(), poseStack);
            ValueBoxRenderer.renderItemIntoValueBox(shown, poseStack, buffers, light, overlay);
            poseStack.popPose();
        }
    }
}

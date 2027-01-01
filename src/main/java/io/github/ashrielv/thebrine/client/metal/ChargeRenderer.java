package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ItemSupplier;

/** A fire charge that is as large as it is: the game draws all of them in the same size. */
public class ChargeRenderer<T extends Entity & ItemSupplier> extends ThrownItemRenderer<T> {
    public ChargeRenderer(EntityRendererProvider.Context context, float scale) {
        super(context, scale, true);
    }

    @Override
    public void render(T charge, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float usual = charge.getType().getHeight(), bulk = charge.getBbHeight() / usual;
        poseStack.pushPose();
        // Around the middle of what it hits with.
        poseStack.translate(0, charge.getBbHeight() / 2, 0);
        poseStack.scale(bulk, bulk, bulk);
        poseStack.translate(0, -usual / 2, 0);
        super.render(charge, yaw, partialTick, poseStack, buffers, light);
        poseStack.popPose();
    }
}

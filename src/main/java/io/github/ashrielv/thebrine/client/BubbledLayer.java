package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** The bubble around whoever is {@link io.github.ashrielv.thebrine.effect.BubbledEffect bubbled}. */
class BubbledLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    BubbledLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        // Whoever has the effect of Alex's Caves on this client already gets a bubble from that mod.
        if (!Content.IN_BUBBLE.has(entity) || !entity.isAlive() || Content.ALEXS_BUBBLED.isPresent() && entity.hasEffect(Content.ALEXS_BUBBLED.get())) return;
        float size = Mth.ceil(Math.max(entity.getBbHeight(), entity.getBbWidth())) * 1.1F;
        poseStack.pushPose();
        // Entity models are upside down, and their feet are 1.5 blocks below the origin.
        poseStack.translate(0, 1.5 - entity.getBbHeight() / 2, 0);
        poseStack.scale(1, -1, -1);
        Bubble.render(poseStack, buffers, entity, size, age, light);
        poseStack.popPose();
    }
}

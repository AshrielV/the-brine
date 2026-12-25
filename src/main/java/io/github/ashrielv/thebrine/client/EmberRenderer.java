/* Ported from EmberRenderer of Dry Twigs by AshrielV, MIT. */
package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.entity.Ember;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws an ember like a vanilla lava particle: bright, and always facing the camera. */
public class EmberRenderer extends EntityRenderer<Ember> {
    private static final ResourceLocation LAVA = ResourceLocation.withDefaultNamespace("textures/particle/lava.png");
    private static final RenderType RENDER_TYPE = RenderType.entityCutoutNoCull(LAVA);

    public EmberRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected int getBlockLightLevel(Ember ember, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(Ember ember, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // Each one has its own size, and pulses a little.
        float size = (0.2F + ember.getId() % 7 * 0.03F) * (0.9F + 0.1F * Mth.sin((ember.tickCount + partialTick) * 1.7F + ember.getId()));
        poseStack.pushPose();
        poseStack.translate(0, ember.getBbHeight() / 2, 0);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(size, size, size);
        VertexConsumer buffer = buffers.getBuffer(RENDER_TYPE);
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? 1 : 0, y = i / 2;
            buffer.addVertex(poseStack.last(), x - 0.5F, y - 0.5F, 0).setColor(-1).setUv(x, 1 - y).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(poseStack.last(), 0, 1, 0);
        }
        poseStack.popPose();
        super.render(ember, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Ember ember) {
        return LAVA;
    }
}

package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Forged;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class FlickerRenderer extends MobRenderer<Flicker, FlickerModel> {
    private static final ResourceLocation LIT = TheBrine.id("textures/entity/flicker/flicker.png");
    private static final ResourceLocation DOUSED = TheBrine.id("textures/entity/flicker/flicker_doused.png");
    /** Smaller than a blaze all over, so that its pixels stay square and even. */
    static final float SCALE = 0.875F;
    /** Its own embers light it up, at least this much. */
    private static final int OWN_LIGHT = 9;

    public FlickerRenderer(EntityRendererProvider.Context context) {
        super(context, new FlickerModel(context.bakeLayer(FlickerModel.LAYER)), 0.35F);
        this.addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Flicker flicker) {
        return flicker.isDoused() ? DOUSED : LIT;
    }

    @Override
    protected int getBlockLightLevel(Flicker flicker, BlockPos pos) {
        int light = super.getBlockLightLevel(flicker, pos);
        return flicker.isDoused() ? light : Math.max(light, OWN_LIGHT + (int) (flicker.heat(0) * (15 - OWN_LIGHT)));
    }

    @Override
    protected void scale(Flicker flicker, PoseStack poseStack, float partialTick) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected void setupRotations(Flicker flicker, PoseStack poseStack, float age, float yaw, float partialTick, float scale) {
        float shake = flicker.unwinding(partialTick) < 0 ? flicker.heat(partialTick) * 0.045F : 0;
        if (shake > 0) poseStack.translate(Math.sin(age * 2.9) * shake, Math.sin(age * 4.3) * shake * 0.5, Math.cos(age * 3.7) * shake);
        super.setupRotations(flicker, poseStack, age, yaw, partialTick, scale);
    }

    /** The embers glow unsteadily, and the whole thing turns cherry red as it heats up. */
    private static class Glow extends RenderLayer<Flicker, FlickerModel> {
        private static final RenderType EMBERS = RenderType.eyes(TheBrine.id("textures/entity/flicker/flicker_glow.png"));
        private static final RenderType HEAT = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/flicker/flicker_heat.png"));

        Glow(RenderLayerParent<Flicker, FlickerModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Flicker flicker, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (flicker.isDoused() || flicker.isInvisible()) return;
            float heat = Math.max(flicker.heat(partialTick), Forged.heat(flicker, partialTick));
            if (heat > 0) {
                int alpha = (int) (255 * Mth.clamp(heat * 1.15F, 0, 0.92F));
                this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(HEAT), LightTexture.FULL_BRIGHT,
                        LivingEntityRenderer.getOverlayCoords(flicker, 0), FastColor.ARGB32.color(alpha, 255, 255, 255));
            }
            float wobble = age + flicker.getId() * 7;
            float glow = 0.72F + 0.12F * Mth.sin(wobble * 0.13F) + 0.09F * Mth.sin(wobble * 0.41F) + 0.07F * Mth.sin(wobble * 1.07F);
            int brightness = (int) (255 * Math.min(glow + heat * 0.4F, 1));
            this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(EMBERS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(255, brightness, brightness, brightness));
        }
    }
}

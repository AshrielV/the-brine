package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.client.Tint;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;

import javax.annotation.Nullable;

/** For sheep it is called jeb_. The crust of the rods stays as it is, and so does the head. */
public final class Rainbow {
    private static final String NAME = "Ronald";
    /** Ticks until it is back where it began. */
    private static final int ROUND = 240;
    private static final RenderType RODS = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/metal/ronald.png")), BONES = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/metal/ronald_bones.png"));

    private Rainbow() {
    }

    /** @param entity the one with the name, not a rod that has left it */
    static boolean isOn(@Nullable Entity entity) {
        return entity instanceof Blaze && entity.hasCustomName() && NAME.equals(entity.getCustomName().getString());
    }

    static RenderType of(Entity entity) {
        return entity instanceof BoneBlaze ? BONES : RODS;
    }

    static int color(Entity entity, float partialTick, float strength) {
        float hue = Mth.positiveModulo(entity.tickCount + partialTick + entity.getId() * 25, ROUND) / ROUND;
        return Tint.color((int) (255 * Mth.clamp(strength, 0, 1)), Mth.hsvToRgb(Math.min(hue, 0.9999F), 0.78F, 1));
    }

    /** Over a rod that is somewhere else than on its owner. */
    static void paint(@Nullable Entity owner, float partialTick, PoseStack poseStack, MultiBufferSource buffers, ModelPart rod, float heat) {
        if (isOn(owner)) Tint.render(rod, poseStack, buffers.getBuffer(of(owner)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color(owner, partialTick, 1 - heat * 0.55F));
    }

    /** For those of the game. */
    public static class Layer<T extends Blaze> extends RenderLayer<T, BlazeModel<T>> {
        private static final int COUNT = 12;

        public Layer(RenderLayerParent<T, BlazeModel<T>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T blaze, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!isOn(blaze) || blaze.isInvisible()) return;
            VertexConsumer buffer = buffers.getBuffer(RODS);
            int overlay = LivingEntityRenderer.getOverlayCoords(blaze, 0), color = color(blaze, partialTick, 1);
            for (int i = 0; i < COUNT; i++) Tint.render(this.getParentModel().root().getChild("part" + i), poseStack, buffer, LightTexture.FULL_BRIGHT, overlay, color);
        }
    }
}

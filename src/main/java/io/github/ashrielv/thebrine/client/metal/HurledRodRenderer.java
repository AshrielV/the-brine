package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.Tint;
import io.github.ashrielv.thebrine.metal.HurledRod;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class HurledRodRenderer extends EntityRenderer<HurledRod> {
    private static final ResourceLocation COLD = TheBrine.id("textures/entity/metal/lead_blaze.png"), HOT = TheBrine.id("textures/entity/metal/lead_blaze_heat.png");
    private static final int TAIL = 18;
    private static final float GAP = 0.22F;
    private final ModelPart rod;

    public HurledRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.rod = context.bakeLayer(MetalModel.LAYER).getChild("rod1");
    }

    @Override
    public void render(HurledRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) * Mth.DEG_TO_RAD, xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) * Mth.DEG_TO_RAD;
        Vector3f way = new Vector3f(Mth.sin(yRot) * Mth.cos(xRot), Mth.sin(xRot), Mth.cos(yRot) * Mth.cos(xRot));
        // Quivers for a moment after it has hit the wall, and cools down.
        float stuck = entity.stuckTicks(partialTick), quiver = stuck < 0 ? 0 : Mth.sin(stuck * 3.1F) * 0.22F * Math.max(0, 1 - stuck / 9);
        poseStack.pushPose();
        poseStack.translate(0, entity.getBbHeight() / 2, 0);
        // The air behind it glows, as far back as it has come.
        int tail = stuck < 0 ? Math.min(TAIL, (int) ((entity.tickCount + partialTick) * entity.getDeltaMovement().length() / GAP)) : 0;
        for (int i = 0; i < tail; i++) {
            float share = i / (float) TAIL;
            Light.glow(poseStack, buffers, new Vec3(way).scale(0.3 - i * GAP), 0.95F * (1 - share * 0.7F), Light.mix(0xFFD08A, 0xD02A10, share * 1.6F), 0.75F * (1 - share));
        }
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), way));
        poseStack.mulPose(new Quaternionf().rotationXYZ(quiver, 0, quiver * 0.6F));
        poseStack.scale(1.25F, 1.25F, 1.25F);
        this.rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(COLD)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        poseStack.scale(1.01F, 1.01F, 1.01F);
        float heat = stuck < 0 ? 1 : Math.max(0, 1 - stuck / 30);
        Tint.render(this.rod, poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HOT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Tint.color((int) (heat * 255), -1));
        Rainbow.paint(entity.getOwner(), partialTick, poseStack, buffers, this.rod, heat);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(HurledRod entity) {
        return HOT;
    }
}

/*
 * Ported from WaterBoltRenderer and WaterBoltModel of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: the model no longer needs Citadel.
 */
package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.WaterBolt;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class WaterBoltRenderer extends EntityRenderer<WaterBolt> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("water_bolt"), "main");
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/water_bolt.png");
    private static final ResourceLocation OVERLAY = TheBrine.id("textures/entity/water_bolt_overlay.png");
    private static final ResourceLocation TRAIL = TheBrine.id("textures/entity/water_bolt_trail.png");
    private static final int TRAIL_LENGTH = 10;

    private final ModelPart body;

    public WaterBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.body = context.bakeLayer(LAYER).getChild("body");
    }

    static LayerDefinition createModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-3, -3, -8, 6, 6, 11)
                .texOffs(0, 0).addBox(0, -3, -5, 0, 6, 18)
                .texOffs(38, -11).addBox(0, 3, -8, 0, 6, 11), PartPose.ZERO);
        body.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(0, 0).addBox(3, -3, -9, 0, 6, 18),
                PartPose.offsetAndRotation(0, -3, 4, 0, 0, Mth.HALF_PI));
        body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(38, -11).mirror().addBox(0, 0, -5.5F, 0, 6, 11),
                PartPose.offsetAndRotation(3, 0, -2.5F, 0, 0, -Mth.HALF_PI));
        body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(38, -11).addBox(0, 0, -5.5F, 0, 6, 11),
                PartPose.offsetAndRotation(-3, 0, -2.5F, 0, 0, Mth.HALF_PI));
        body.addOrReplaceChild("top", CubeListBuilder.create().texOffs(27, -11).addBox(0, -3, -5.5F, 0, 6, 11),
                PartPose.offsetAndRotation(0, -6, -2.5F, Mth.PI, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(WaterBolt bolt, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        int color = Bubble.waterColor(bolt);
        float age = bolt.tickCount + partialTick;
        float stretch = Math.min(20, age) / 20;
        this.body.resetPose();
        this.body.zScale = 1 + stretch;
        this.body.z = stretch * 12;
        this.body.zRot = age * 0.2F;

        poseStack.pushPose();
        poseStack.translate(0, 0.25, 0);
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, bolt.yRotO, bolt.getYRot()) - 180));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, bolt.xRotO, bolt.getXRot())));
        Tint.render(this.body, poseStack, buffers.getBuffer(Bubble.wobbling(TEXTURE)), light, OverlayTexture.NO_OVERLAY, color);
        Tint.render(this.body, poseStack, buffers.getBuffer(Bubble.wobbling(OVERLAY)), light, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();

        if (bolt.hasTrail()) {
            Vec3 pos = bolt.getPosition(partialTick);
            poseStack.pushPose();
            poseStack.translate(-pos.x, -pos.y, -pos.z);
            renderTrail(bolt, partialTick, poseStack.last(), buffers.getBuffer(Bubble.wobbling(TRAIL)), color & 0xFFFFFF | 0x99000000, light);
            poseStack.popPose();
        }
        super.render(bolt, yaw, partialTick, poseStack, buffers, light);
    }

    private static void renderTrail(WaterBolt bolt, float partialTick, PoseStack.Pose pose, VertexConsumer buffer, int color, int light) {
        Vec3 from = bolt.getTrailPosition(0, partialTick);
        for (int i = 0; i < TRAIL_LENGTH; i++) {
            Vec3 to = bolt.getTrailPosition(i + 2, partialTick);
            float u = (float) i / TRAIL_LENGTH, u2 = (i + 1F) / TRAIL_LENGTH;
            vertex(pose, buffer, from, -0.5F, u, 1, color, light);
            vertex(pose, buffer, to, -0.5F, u2, 1, color, light);
            vertex(pose, buffer, to, 0.5F, u2, 0, color, light);
            vertex(pose, buffer, from, 0.5F, u, 0, color, light);
            from = to;
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float up, float u, float v, int color, int light) {
        buffer.vertex(pose.pose(), (float) at.x, (float) at.y + up, (float) at.z).color(color).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(WaterBolt bolt) {
        return TEXTURE;
    }
}

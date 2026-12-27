/*
 * Ported from WaveRenderer and WaveModel of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: the model no longer needs Citadel.
 */
package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.Wave;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class WaveRenderer extends EntityRenderer<Wave> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("wave"), "main");
    private static final ResourceLocation[] TEXTURES = frames("wave_"), OVERLAYS = frames("wave_overlay_");
    private static final float CREST_ANGLE = Mth.PI / 4;

    private final ModelPart root, base, crest;

    public WaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.root = context.bakeLayer(LAYER);
        this.base = this.root.getChild("base");
        this.crest = this.root.getChild("crest");
    }

    private static ResourceLocation[] frames(String name) {
        ResourceLocation[] frames = new ResourceLocation[4];
        for (int i = 0; i < frames.length; i++) frames[i] = TheBrine.id("textures/entity/" + name + i + ".png");
        return frames;
    }

    static LayerDefinition createModel() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 28)
                .addBox(-13, -7.2919F, 0.9497F, 26, 6, 12, new CubeDeformation(-0.01F)), PartPose.offset(0, 24, 0));
        mesh.getRoot().addOrReplaceChild("crest", CubeListBuilder.create().texOffs(0, 0).addBox(-13, -7, 3, 26, 11, 17),
                PartPose.offsetAndRotation(0, 22, -4, CREST_ANGLE, 0, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void render(Wave wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = wave.tickCount + partialTick;
        this.pose(age, wave.getBreakProgress(partialTick) * 1.4F);
        poseStack.pushPose();
        poseStack.translate(0, 1.5, 0);
        poseStack.mulPose(Axis.YN.rotationDegrees(Mth.rotLerp(partialTick, wave.yRotO, wave.getYRot()) + 180));
        poseStack.translate(0, -0.1 - (1 - age / 10), -0.5);
        poseStack.scale(1, -(0.2F + age / 10 * 0.9F), 1);
        int frame = wave.tickCount % 12 / 3;
        Tint.render(this.root, poseStack, buffers.getBuffer(RenderType.entityTranslucent(TEXTURES[frame])), light, OverlayTexture.NO_OVERLAY, Bubble.waterColor(wave));
        Tint.render(this.root, poseStack, buffers.getBuffer(RenderType.entityTranslucent(OVERLAYS[frame])), light, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();
        super.render(wave, yaw, partialTick, poseStack, buffers, light);
    }

    private void pose(float age, float collapse) {
        this.base.resetPose();
        this.crest.resetPose();
        float roll = (Mth.sin(age * 0.1F) + 1) * 0.2F;
        float stretch = Math.min(40, age) / 40;
        this.crest.xRot += collapse * (100 * Mth.DEG_TO_RAD - CREST_ANGLE) + roll;
        this.crest.y += -collapse + roll * 8 + stretch * 2;
        this.crest.z += collapse * 13 + roll * 2 + stretch * 2;
        this.base.zScale = 1 + stretch * 4;
        this.crest.zScale = 1 + stretch;
    }

    @Override
    public ResourceLocation getTextureLocation(Wave wave) {
        return TEXTURES[0];
    }
}

package io.github.ashrielv.thebrine.client.kindle;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.Tint;
import io.github.ashrielv.thebrine.client.metal.Ease;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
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

/** A lump of coal with stubs for arms and legs. */
public class ScorchlingRenderer extends MobRenderer<Scorchling, ScorchlingRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("scorchling"), "main");
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/kindle/scorchling.png");

    public ScorchlingRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.28F);
        this.addLayer(new Embers(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Scorchling scorchling) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Scorchling scorchling, BlockPos pos) {
        return Math.max(super.getBlockLightLevel(scorchling, pos), (int) (scorchling.warmth(0) * 14));
    }

    /** It is about to go up in flames, so it trembles with joy. */
    @Override
    protected void setupRotations(Scorchling scorchling, PoseStack poseStack, float age, float yaw, float partialTick) {
        float shake = Math.max(scorchling.warmth(partialTick) - 0.6F, 0) * 0.05F;
        if (shake > 0) poseStack.translate(Math.sin(age * 2.9) * shake, 0, Math.cos(age * 3.7) * shake);
        super.setupRotations(scorchling, poseStack, age, yaw, partialTick);
    }

    /** The warmer it gets, the more of its cracks glow. */
    private static class Embers extends RenderLayer<Scorchling, Model> {
        private static final RenderType EYES = RenderType.eyes(TheBrine.id("textures/entity/kindle/scorchling_eyes.png"));
        private static final RenderType CRACKS = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/kindle/scorchling_cracks.png"));
        private static final RenderType HOT = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/kindle/scorchling_hot.png"));

        private Embers(RenderLayerParent<Scorchling, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Scorchling scorchling, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (scorchling.isInvisible()) return;
            // Where they live it is dark, and the eyes are all that one sees of them.
            Tint.render(this.getParentModel(), poseStack, buffers.getBuffer(EYES), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            float warmth = scorchling.warmth(partialTick);
            if (warmth <= 0) return;
            float pulse = 0.9F + 0.1F * Mth.sin(age * 0.5F);
            this.paint(poseStack, buffers.getBuffer(CRACKS), scorchling, Math.min(warmth * 2.2F, 1) * pulse);
            if (warmth > 0.4F) this.paint(poseStack, buffers.getBuffer(HOT), scorchling, (warmth - 0.4F) / 0.6F * pulse);
        }

        private void paint(PoseStack poseStack, com.mojang.blaze3d.vertex.VertexConsumer buffer, Scorchling scorchling, float strength) {
            Tint.render(this.getParentModel(), poseStack, buffer, LightTexture.FULL_BRIGHT, LivingEntityRenderer.getOverlayCoords(scorchling, 0), FastColor.ARGB32.color((int) (255 * Mth.clamp(strength, 0, 1)), 255, 255, 255));
        }
    }

    public static class Model extends HierarchicalModel<Scorchling> {
        private final ModelPart root, body, eyes, rightArm, leftArm, rightLeg, leftLeg;

        Model(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.eyes = this.body.getChild("eyes");
            this.rightArm = this.body.getChild("right_arm");
            this.leftArm = this.body.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        public static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            // Crooked, like any lump: narrower at both ends, with a knob on its head and another one at its back.
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -6, -3, 8, 5, 6)
                    .texOffs(0, 11).addBox(-3, -7, -2, 6, 1, 5).texOffs(0, 17).addBox(-3, -1, -2, 6, 1, 4).texOffs(22, 11).addBox(-2, -8, -1, 3, 1, 3).texOffs(28, 0).addBox(-2, -5, 3, 5, 3, 1), PartPose.offset(0, 22, 0));
            CubeDeformation hair = new CubeDeformation(0.01F);
            body.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(28, 6).addBox(-3, -5, -3, 1, 2, 1, hair).texOffs(32, 6).addBox(2, -5, -3, 1, 2, 1, hair), PartPose.ZERO);
            body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(24, 17).addBox(-2, -1, -1, 2, 3, 2), PartPose.offset(-4, -3, 0));
            body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 17).addBox(0, -1, -1, 2, 3, 2), PartPose.offset(4, -3, 0));
            mesh.getRoot().addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(40, 17).addBox(-1, 0, -1, 2, 2, 2), PartPose.offset(-2, 22, 0));
            mesh.getRoot().addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(48, 17).addBox(-1, 0, -1, 2, 2, 2), PartPose.offset(2, 22, 0));
            return LayerDefinition.create(mesh, 64, 32);
        }

        @Override
        public ModelPart root() {
            return this.root;
        }

        /** From -1 to 1. The eyes jump from pixel to pixel, and the rest of it follows. */
        private static float glance(Scorchling scorchling, float age) {
            float time = Mth.positiveModulo(age + scorchling.getId() * 29, 130);
            int first = Mth.floor((age + scorchling.getId() * 29) / 130) % 2 == 0 ? 1 : -1;
            return first * (Ease.smooth(time, 40, 44) - 2 * Ease.smooth(time, 62, 67) + Ease.smooth(time, 86, 90));
        }

        @Override
        public void setupAnim(Scorchling scorchling, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            this.root().getAllParts().forEach(ModelPart::resetPose);
            float walk = Math.min(limbSwingAmount * 1.5F, 1), step = limbSwing * 1.5F, wobble = age + scorchling.getId() * 11;
            float bath = scorchling.isInLava() ? 1 : 0, breath = Mth.sin(wobble * 0.09F);
            this.eyes.visible = !Blink.isShut(scorchling, age);

            // With legs this short it has to waddle.
            this.rightLeg.xRot = Mth.cos(step) * 1.1F * walk;
            this.leftLeg.xRot = -Mth.cos(step) * 1.1F * walk;
            this.rightLeg.y -= Math.max(0, Mth.sin(step)) * walk;
            this.leftLeg.y -= Math.max(0, -Mth.sin(step)) * walk;
            this.body.zRot = Mth.cos(step) * 0.14F * walk;
            this.body.y -= Mth.abs(Mth.sin(step)) * 0.9F * walk;
            this.body.xRot = 0.1F * walk + headPitch * Mth.DEG_TO_RAD * 0.25F;
            // There is no neck either, so it turns all of itself.
            this.body.yRot = headYaw * Mth.DEG_TO_RAD * 0.6F;
            this.body.yScale = 1 + breath * 0.025F;
            this.body.xScale = this.body.zScale = 1 - breath * 0.015F;

            // While it stands about, it looks to one side, to the other, and back.
            float glance = bath > 0 || walk > 0.2F ? 0 : glance(scorchling, age);
            this.eyes.x = Math.round(glance);
            this.body.yRot += glance * -0.16F;

            float flap = 0.12F + 0.05F * breath + walk * (0.35F + 0.25F * Mth.sin(step * 2));
            this.rightArm.zRot = flap;
            this.leftArm.zRot = -flap;
            this.rightArm.xRot = -Mth.cos(step) * 0.8F * walk;
            this.leftArm.xRot = Mth.cos(step) * 0.8F * walk;

            if (bath > 0) {
                // Both arms up, and rocking from side to side.
                float splash = Mth.sin(wobble * 0.55F);
                this.rightArm.zRot = 2.2F + 0.55F * splash;
                this.leftArm.zRot = -2.2F + 0.55F * splash;
                this.rightArm.xRot = this.leftArm.xRot = 0.3F * Mth.cos(wobble * 0.55F);
                this.body.zRot = 0.2F * splash;
                this.body.y -= 0.8F * Mth.abs(Mth.cos(wobble * 0.55F));
                this.body.xRot = -0.12F;
                this.rightLeg.xRot = 0.8F * splash;
                this.leftLeg.xRot = -0.8F * splash;
            }
            if (this.attackTime > 0) {
                float punch = Mth.sin(this.attackTime * Mth.PI);
                this.rightArm.xRot = -1.7F * punch;
                this.leftArm.xRot = -1.7F * punch;
                this.body.xRot += 0.35F * punch;
                this.body.z = -1.6F * punch;
            }
        }
    }
}

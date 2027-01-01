package io.github.ashrielv.thebrine.client.kindle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.kindle.Sparkling;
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
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Three pixels in each direction, and two for the eyes. */
public class SparklingRenderer extends MobRenderer<Sparkling, SparklingRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("sparkling"), "main");
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/kindle/sparkling.png"), BLUE = TheBrine.id("textures/entity/kindle/soul_sparkling.png");

    public SparklingRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.1F);
        this.addLayer(new Glow(this));
    }

    /** Without anybody around it who would have to be in the world, with its middle at the origin. */
    public static void draw(Model model, Sparkling sparkling, float age, float yaw, float pitch, float size, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        poseStack.scale(-size, -size, size);
        poseStack.translate(0, -22.5F / 16, 0);
        model.setupAnim(sparkling, 0, 0, age, 0, pitch);
        model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(sparkling.isBlue() ? BLUE : TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        model.renderToBuffer(poseStack, buffers.getBuffer(Glow.of(sparkling)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Sparkling sparkling) {
        return sparkling.isBlue() ? BLUE : TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Sparkling sparkling, BlockPos pos) {
        return 15;
    }

    /** It shines from all sides, so nothing of it is in the shade. */
    private static class Glow extends RenderLayer<Sparkling, Model> {
        private static final RenderType SHINE = RenderType.eyes(TheBrine.id("textures/entity/kindle/sparkling_glow.png")), BLUE_SHINE = RenderType.eyes(TheBrine.id("textures/entity/kindle/soul_sparkling_glow.png"));

        private static RenderType of(Sparkling sparkling) {
            return sparkling.isBlue() ? BLUE_SHINE : SHINE;
        }

        private Glow(RenderLayerParent<Sparkling, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Sparkling sparkling, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (!sparkling.isInvisible()) this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(of(sparkling)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    public static class Model extends HierarchicalModel<Sparkling> {
        /** It flickers between these. */
        private static final int FRAMES = 4;
        private final ModelPart root, spark, eyes;
        private final ModelPart[] frames = new ModelPart[FRAMES];

        public Model(ModelPart root) {
            this.root = root;
            this.spark = root.getChild("spark");
            this.eyes = this.spark.getChild("eyes");
            for (int i = 0; i < FRAMES; i++) this.frames[i] = this.spark.getChild("frame" + i);
        }

        public static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition spark = mesh.getRoot().addOrReplaceChild("spark", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
            for (int i = 0; i < FRAMES; i++) spark.addOrReplaceChild("frame" + i, CubeListBuilder.create().texOffs(12 * i, 0).addBox(-1.5F, -3, -1.5F, 3, 3, 3), PartPose.ZERO);
            // They stick out by a hair, so that they do not flicker with it.
            CubeDeformation hair = new CubeDeformation(0.02F);
            spark.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(0, 8).addBox(-1.5F, -2, -1.5F, 1, 1, 1, hair).addBox(0.5F, -2, -1.5F, 1, 1, 1, hair), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 16);
        }

        @Override
        public ModelPart root() {
            return this.root;
        }

        @Override
        public void setupAnim(Sparkling sparkling, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            int beat = Mth.floor(age / 2.5F) + sparkling.getId();
            int frame = Math.floorMod(beat * 7 + (beat >> 2) * 3, FRAMES);
            for (int i = 0; i < FRAMES; i++) this.frames[i].visible = i == frame;
            this.eyes.visible = !Blink.isShut(sparkling, age);

            // It gets along in hops, and lands softly.
            float run = Math.min(limbSwingAmount * 1.6F, 1), hop = Mth.abs(Mth.sin(limbSwing * 1.1F)), wobble = age + sparkling.getId() * 5;
            float squash = run * (0.32F * (1 - hop) * (1 - hop) - 0.16F * hop) + (1 - run) * 0.07F * Mth.sin(wobble * 0.18F);
            this.spark.yScale = 1 - squash;
            this.spark.xScale = this.spark.zScale = 1 + squash * 0.6F;
            this.spark.y = 24 - run * hop * 3.2F;
            this.spark.yRot = headYaw * Mth.DEG_TO_RAD;
            this.spark.xRot = run * 0.3F + (1 - run) * headPitch * Mth.DEG_TO_RAD * 0.4F;
            this.spark.zRot = run * 0.18F * Mth.cos(limbSwing * 1.1F) + (1 - run) * 0.05F * Mth.sin(wobble * 0.11F);
        }
    }
}

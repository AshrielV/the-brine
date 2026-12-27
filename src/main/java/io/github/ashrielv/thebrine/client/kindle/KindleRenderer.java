package io.github.ashrielv.thebrine.client.kindle;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.metal.Ease;
import io.github.ashrielv.thebrine.kindle.Kindle;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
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
import org.joml.Quaternionf;

import javax.annotation.Nullable;

/** The head of a Flicker, black as coal, just above the ground. While it is in its bath it takes on the color of that, and grows rods. */
public class KindleRenderer extends MobRenderer<Kindle, KindleRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("kindle"), "main");
    private static final ResourceLocation COAL = TheBrine.id("textures/entity/kindle/kindle.png");
    /** As on a Flicker. */
    private static final float SCALE = 0.875F;
    private static final int OWN_LIGHT = 10;
    /** When it changes its color, at which point it glows so much that nobody can see it happen, and when the rods appear. */
    private static final float TURN = 0.55F, RODS = 0.7F;

    public KindleRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.24F);
        this.addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Kindle kindle) {
        return kindle.ripeness(0) < TURN ? COAL : texture(kindle, "");
    }

    private static ResourceLocation texture(Kindle kindle, String suffix) {
        return texture(kindle.ripeness(0) < TURN ? null : kindle.into(), suffix);
    }

    private static ResourceLocation texture(@Nullable Metal metal, String suffix) {
        return TheBrine.id("textures/entity/" + (metal == null ? "flicker/flicker" : "metal/" + metal.getSerializedName() + "_flicker") + suffix + ".png");
    }

    @Override
    protected int getBlockLightLevel(Kindle kindle, BlockPos pos) {
        return Math.max(super.getBlockLightLevel(kindle, pos), OWN_LIGHT + (int) (heat(kindle, 0) * (15 - OWN_LIGHT)));
    }

    @Override
    protected void scale(Kindle kindle, PoseStack poseStack, float partialTick) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }

    /** Cherry red when it has just caught fire, and when it is about to become something else. */
    private static float heat(Kindle kindle, float partialTick) {
        float pop = kindle.popping(partialTick), ripeness = kindle.ripeness(partialTick);
        float fresh = pop < 0 ? 0 : 1 - Ease.smooth(pop, 4, Kindle.POP);
        float ripe = ripeness < TURN ? Ease.smooth(ripeness, 0, TURN) : ripeness < RODS ? 1 - 0.55F * Ease.smooth(ripeness, TURN, RODS) : 0.45F + 0.55F * Ease.smooth(ripeness, 0.9F, 1);
        return Math.max(fresh, ripe * (0.93F + 0.07F * Mth.sin((kindle.tickCount + partialTick) * 0.35F)));
    }

    @Override
    protected void setupRotations(Kindle kindle, PoseStack poseStack, float age, float yaw, float partialTick, float scale) {
        // On its way through the air and over the ground it turns with whatever hit it, wherever it was looking.
        float loose = kindle.loose(partialTick), middle = Mth.lerp(loose, Model.HOVER, 3.5F) / 16;
        Quaternionf rolled = kindle.rolled(partialTick);
        poseStack.translate(0, middle, 0);
        poseStack.mulPose(rolled);
        poseStack.translate(0, -middle, 0);
        float trembling = Math.max(kindle.isAfraid() && !kindle.isTumbling() ? 0.012F : 0, Math.max(kindle.ripeness(partialTick) - 0.9F, 0) * 0.4F);
        if (trembling > 0) poseStack.translate(Math.sin(age * 2.9) * trembling, Math.sin(age * 4.3) * trembling * 0.5, Math.cos(age * 3.7) * trembling);
        super.setupRotations(kindle, poseStack, age, yaw, partialTick, scale);
    }

    /** The embers glow unsteadily, and all of it when it is hot. */
    private static class Glow extends RenderLayer<Kindle, Model> {
        private Glow(RenderLayerParent<Kindle, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Kindle kindle, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (kindle.isInvisible()) return;
            float heat = heat(kindle, partialTick);
            if (heat > 0) {
                this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture(kindle, "_heat"))), LightTexture.FULL_BRIGHT,
                        LivingEntityRenderer.getOverlayCoords(kindle, 0), FastColor.ARGB32.color((int) (255 * Mth.clamp(heat * 1.1F, 0, 0.95F)), 255, 255, 255));
            }
            float wobble = age + kindle.getId() * 7;
            float glow = 0.76F + 0.12F * Mth.sin(wobble * 0.17F) + 0.09F * Mth.sin(wobble * 0.47F) + 0.05F * Mth.sin(wobble * 1.07F);
            int brightness = (int) (255 * Math.min(glow + heat * 0.4F, 1));
            this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(RenderType.eyes(texture(kindle, "_glow"))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(255, brightness, brightness, brightness));
        }
    }

    public static class Model extends HierarchicalModel<Kindle> {
        /** How high the middle of it is above the ground, in pixels. */
        static final float HOVER = 6.3F;
        /** How far up and down it goes while it idles, in pixels of the model. It never touches the ground. */
        private static final float BOB = 2;
        private static final int COUNT = 8;
        private static final float GROUND = 24;
        private final ModelPart root, head;
        private final ModelPart[] rods = new ModelPart[COUNT];

        Model(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            for (int i = 0; i < COUNT; i++) this.rods[i] = root.getChild("rod" + i);
        }

        /** It has to fit the textures of the Flickers. */
        public static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.offset(0, GROUND - HOVER / SCALE, 0));
            for (int i = 0; i < COUNT; i++) mesh.getRoot().addOrReplaceChild("rod" + i, CubeListBuilder.create().texOffs(8 * (i % 4), 16).addBox(-1, 0, -1, 2, 8, 2), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 32);
        }

        @Override
        public ModelPart root() {
            return this.root;
        }

        @Override
        public void setupAnim(Kindle kindle, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            this.head.resetPose();
            float partialTick = age - kindle.tickCount, wobble = age + kindle.getId() * 13;
            float loose = kindle.loose(partialTick), calm = 1 - loose, move = Math.min(limbSwingAmount * 1.4F, 1) * calm;
            float speed = kindle.isAfraid() ? 0.34F : 0.13F, middle = Mth.lerp(loose, HOVER, 3.5F) / SCALE;

            // With nothing to do it bobs up and down above the ground. In its bath and on its way there is less of that.
            float bob = kindle.isAfraid() || kindle.isBathing() ? 0.75F : Mth.lerp(move, BOB, 0.75F);
            this.head.y = GROUND - middle - Mth.sin(wobble * speed) * bob * calm;
            this.head.yRot = headYaw * Mth.DEG_TO_RAD * calm;
            // Leans into the way it is going, and sways a little as it goes.
            this.head.xRot = headPitch * Mth.DEG_TO_RAD * calm + move * 0.24F;
            this.head.zRot = Mth.sin(wobble * speed * 0.5F + 1) * (0.05F + 0.09F * move) * calm;

            float butt = kindle.butting(partialTick);
            if (butt >= 0) {
                // Back and up, with a shiver, and then head first.
                float wind = Ease.smooth(butt, 0, Kindle.BUTT - 1) * (1 - Ease.part(butt, Kindle.BUTT - 1, Kindle.BUTT + 1.5F));
                float strike = Ease.part(butt, Kindle.BUTT - 1, Kindle.BUTT + 1.5F) * (1 - Ease.smooth(butt, Kindle.BUTT + 4, Kindle.BUTT_END));
                float back = Ease.hit(butt, Kindle.BUTT + 6, 6);
                this.head.z = wind * 3.2F - strike * 3.4F;
                this.head.y += -wind * 1.2F + strike * 0.6F;
                this.head.xRot += -wind * 0.55F + strike * 0.75F - back * 0.25F;
                this.head.zRot += wind * Mth.sin(age * 2.6F) * 0.05F;
                this.head.zScale = 1 - wind * 0.1F + strike * 0.16F;
                this.head.xScale = this.head.yScale = 1 + wind * 0.05F - strike * 0.08F;
            }
            float leap = kindle.leaping(partialTick);
            if (leap >= 0) {
                // Nose up at first, and then head first, stretched out.
                float down = Ease.smooth(leap, 3, 9), up = Ease.smooth(leap, 0, 3) * (1 - down);
                this.head.xRot += -0.6F * up + 1.35F * down;
                this.head.zScale = 1 - 0.1F * up;
                this.head.yScale = 1 + 0.12F * up;
                this.head.y -= 1.5F * up;
            }
            float pop = kindle.popping(partialTick);
            if (pop >= 0) {
                float size = Mth.lerp(Ease.over(pop, 0, 9), 0.45F, 1);
                this.head.xScale = this.head.yScale = this.head.zScale = size;
                this.head.yRot += Mth.TWO_PI * (1 - Ease.out(pop, 0, Kindle.POP));
            }

            // The rods come out from under it, one after the other, and get into their orbits.
            float ripeness = kindle.ripeness(partialTick);
            for (int i = 0; i < COUNT; i++) {
                ModelPart rod = this.rods[i];
                float grown = Ease.over(ripeness, RODS + i * 0.022F, RODS + i * 0.022F + 0.12F);
                rod.visible = ripeness > RODS + i * 0.022F;
                if (!rod.visible) continue;
                boolean outer = i < 4;
                float angle = i * Mth.HALF_PI + (outer ? 0 : Mth.HALF_PI / 2) + age * (outer ? -0.09F : 0.05F) * Mth.PI;
                float radius = Mth.lerp(grown, 2, outer ? 7.5F : 5);
                rod.setPos(Mth.cos(angle) * radius, this.head.y + Mth.lerp(grown, 0, outer ? 1.5F : 8) + Mth.cos((i * 2 + age) * 0.25F), Mth.sin(angle) * radius);
                rod.xScale = rod.yScale = rod.zScale = Math.max(grown, 0.05F);
            }
        }
    }
}

package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.entity.Brine.Move;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class BrineRenderer extends GeoEntityRenderer<Brine> {
    /** When the collapsed Brine starts to shake, and how long it takes to vanish at the end. */
    private static final int SHAKE_FROM = 42, VANISH_TICKS = 5;

    /** Ticks in which it rocks to one side and back to the other one, and when it twirls. */
    private static final float BEAT = 16, TWIRL = 24;
    /** How far its head hangs when it is sad, in degrees. */
    private static final float SAD = 58;

    /** Big enough for the rods when it raises them. */
    private static final float BUBBLE_SIZE = 2.5F;

    public BrineRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.addRenderLayer(new Eyes(this));
    }

    @Override
    public RenderType getRenderType(Brine brine, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    /** It bursts instead of falling over. */
    @Override
    protected float getDeathMaxRotation(Brine brine) {
        return 0;
    }

    @Override
    public void render(Brine brine, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        super.render(brine, yaw, partialTick, poseStack, buffers, light);
        if (brine.isAlive() && !brine.isInWaterOrBubble() && !brine.isInvisible()) {
            float size = BUBBLE_SIZE * (brine.isCollapsing() ? vanish(brine.getMoveTicks() + partialTick) : 1);
            poseStack.pushPose();
            poseStack.translate(0, brine.getBbHeight() * 0.6, 0);
            poseStack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, brine.yBodyRotO, brine.yBodyRot)));
            Bubble.render(poseStack, buffers, brine, size, brine.tickCount + partialTick, light);
            poseStack.popPose();
        }
    }

    @Override
    protected void applyRotations(Brine brine, PoseStack poseStack, float age, float yaw, float partialTick, float scale) {
        super.applyRotations(brine, poseStack, age, yaw, partialTick, scale);
        float ticks = brine.getMoveTicks() + partialTick;
        if (brine.getMove() == Move.SPIN) {
            poseStack.mulPose(Axis.YP.rotationDegrees(spin(ticks)));
        } else if (brine.getMove() == Move.DANCE) {
            // It rocks to and fro, twirls once around, and rocks again.
            float beat = ticks * Mth.TWO_PI / BEAT, fade = Mth.clamp(Math.min(ticks, Move.DANCE.ticks - ticks) / 5, 0, 1);
            poseStack.translate(0, Math.abs(Mth.sin(beat)) * 0.22F * fade, 0);
            poseStack.mulPose(Axis.YP.rotationDegrees(360 * (float) Mth.smoothstep(Mth.clamp((ticks - TWIRL) / BEAT, 0, 1))));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(beat) * 13 * fade));
        } else if (brine.getMove() == Move.COLLAPSE) {
            float shake = Mth.clamp((ticks - SHAKE_FROM) / (Move.COLLAPSE.ticks - SHAKE_FROM), 0, 1) * 0.09F;
            poseStack.translate(Math.sin(ticks * 2.9) * shake, Math.sin(ticks * 4.3) * shake * 0.4, Math.cos(ticks * 3.7) * shake);
            float size = vanish(ticks);
            poseStack.translate(0, 0.9 * (1 - size), 0);
            poseStack.scale(size, size, size);
        }
    }

    /** The keyframes of the Deep One Mage's spin: a short windup, then five turns. */
    private static float spin(float ticks) {
        if (ticks < 10) return -20 * ticks / 10;
        if (ticks < 15) return Mth.lerp((ticks - 10) / 5, -20, 70);
        if (ticks < 65) return Mth.lerp((ticks - 15) / 50, 70, 1690);
        return Mth.lerp(Math.min((ticks - 65) / 5, 1), 1690, 1800);
    }

    private static float vanish(float ticks) {
        return Mth.clamp((Move.COLLAPSE.ticks - ticks) / VANISH_TICKS, 0.01F, 1);
    }

    private static class Model extends DefaultedEntityGeoModel<Brine> {
        Model() {
            super(TheBrine.id("brine"));
        }

        @Override
        public void setCustomAnimations(Brine brine, long instanceId, AnimationState<Brine> state) {
            GeoBone head = this.getAnimationProcessor().getBone("realhead");
            EntityModelData look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (head == null || look == null) return;
            float ticks = brine.getMoveTicks() + state.getPartialTick(), hang = brine.getMove() != Move.MOPE ? 0 : (float) Mth.smoothstep(Mth.clamp(Math.min(ticks / 8, (Move.MOPE.ticks - ticks) / 8), 0, 1));
            head.setRotX(Mth.lerp(hang, look.headPitch(), SAD) * Mth.DEG_TO_RAD);
            head.setRotY(look.netHeadYaw() * (1 - hang) * Mth.DEG_TO_RAD);
            // To the beat, but against the body.
            head.setRotZ(brine.getMove() == Move.DANCE ? -0.3F * Mth.sin((ticks - 2) * Mth.TWO_PI / BEAT) : 0);
        }
    }

    private static class Eyes extends GeoRenderLayer<Brine> {
        private static final RenderType GLOW = RenderType.eyes(TheBrine.id("textures/entity/brine_eyes.png"));

        Eyes(GeoRenderer<Brine> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, Brine brine, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource buffers,
                           @Nullable VertexConsumer buffer, float partialTick, int light, int overlay) {
            this.getRenderer().reRender(model, poseStack, buffers, brine, GLOW, buffers.getBuffer(GLOW), partialTick, light, overlay, -1);
        }
    }
}

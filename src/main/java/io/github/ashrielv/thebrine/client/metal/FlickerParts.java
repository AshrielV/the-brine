package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.FlickerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** A head and some rods of a Flicker, to put wherever they are needed. */
final class FlickerParts {
    private static final RenderType FLICKER = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/flicker/flicker.png")), EMBERS = RenderType.eyes(TheBrine.id("textures/entity/flicker/flicker_glow.png"));
    /** The same in soul fire. */
    private static final RenderType BLUE = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/flicker/flicker_soul.png")), BLUE_EMBERS = RenderType.eyes(TheBrine.id("textures/entity/flicker/flicker_soul_glow.png"));
    private static final int KINDS = 4;
    /** Half of the length of a rod, in blocks. */
    private static final float HALF = 0.25F;
    /** At least as bright as a free one. */
    static final int OWN_LIGHT = 11;

    private final ModelPart head;
    private final ModelPart[] rods = new ModelPart[KINDS];

    FlickerParts(EntityModelSet models) {
        ModelPart root = models.bakeLayer(FlickerModel.LAYER);
        this.head = root.getChild("head");
        this.head.setPos(0, 0, 0);
        for (int i = 0; i < KINDS; i++) this.rods[i] = root.getChild("rod" + i);
    }

    private static int glow(float age) {
        return Light.fade(0xFFFFFF, 0.55F + 0.12F * Mth.sin(age * 0.13F) + 0.08F * Mth.sin(age * 0.37F));
    }

    /** With its middle at the origin. */
    void head(float size, float yaw, float pitch, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        poseStack.scale(-size, -size, size);
        this.head.xRot = pitch * Mth.DEG_TO_RAD;
        this.head.render(poseStack, buffers.getBuffer(FLICKER), DeckClient.atLeast(OWN_LIGHT, light), OverlayTexture.NO_OVERLAY, -1);
        this.head.render(poseStack, Overwater.of(buffers).getBuffer(EMBERS), DeckClient.atLeast(OWN_LIGHT, light), OverlayTexture.NO_OVERLAY, glow(age));
        poseStack.popPose();
    }

    /** Upright, with its middle at the origin. One that nobody is near does not glow. */
    void rod(int kind, float size, boolean lit, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        this.rod(kind, size, lit, false, age, poseStack, buffers, light);
    }

    /** @param blue whether it burns with soul fire */
    void rod(int kind, float size, boolean lit, boolean blue, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        ModelPart rod = this.rods[Math.floorMod(kind, KINDS)];
        poseStack.pushPose();
        poseStack.scale(-size, -size, size);
        poseStack.translate(0, -HALF, 0);
        rod.render(poseStack, buffers.getBuffer(blue ? BLUE : FLICKER), lit ? DeckClient.atLeast(OWN_LIGHT, light) : light, OverlayTexture.NO_OVERLAY, lit ? -1 : 0xFFB4A8A0);
        if (lit) rod.render(poseStack, Overwater.of(buffers).getBuffer(blue ? BLUE_EMBERS : EMBERS), DeckClient.atLeast(OWN_LIGHT, light), OverlayTexture.NO_OVERLAY, glow(age + 9 * kind));
        poseStack.popPose();
    }
}

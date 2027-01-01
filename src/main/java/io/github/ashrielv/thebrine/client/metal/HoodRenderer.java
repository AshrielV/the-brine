package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.Ascent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;

/** What unfolds on a hood: a flap on each side, which comes to lie above the open half of the cage next to it, with a bellows between its lip and the body, and the same sleeve as below a prism. */
public final class HoodRenderer implements BlockEntityRenderer<HoodEntity> {
    private static final ModelResourceLocation LEFT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_left")), RIGHT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_right"));
    /** From upright against its side to as steep as the lid of the cage below it, in degrees. */
    private static final float FOLDS = 90 + PylonRenderer.OPEN;
    /** How far up they hang, so that they lie right on top of those lids. */
    private static final float HINGE = 3 / 16F;
    /** The bellows between a flap and the body: flat plates that fan out around the hinge and lie on top of each other like shingles, each of them over the one below it. In pixels: how wide and how long one is, how far its lower edge stands out, how far it is from the front and the back, and how much further in the next one is. */
    private static final RenderType BELLOWS = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/hood_bellows.png"));
    private static final int PLATES = 8;
    private static final float WIDE = 4, LONG = 9, STANDS = 0.3F, IN = 0.4F, DEEPER = 0.07F;
    /** The lip of the flap is a pixel thick, and it holds on to the inner edge of that. No plate gets any closer to either end than this, so that it does not stick out there. */
    private static final float LIP = (float) Math.atan2(1, LONG), EDGE = 12 * Mth.DEG_TO_RAD;

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(LEFT);
        event.register(RIGHT);
    }

    @Override
    public void render(HoodEntity hood, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Mount mount = hood.mount();
        Pylon pylon = hood.pylon();
        float open = pylon == null || pylon.soul() == null ? 0 : Math.clamp(PylonRenderer.open(pylon, partialTick), 0, 1);
        poseStack.pushPose();
        DeckClient.turn(mount, poseStack);
        for (int side = 0; side < 2; side++) {
            poseStack.pushPose();
            // They turn around their lower edge.
            poseStack.translate(side, HINGE, 0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(side == 0 ? open * FOLDS : -open * FOLDS));
            poseStack.translate(-side, -HINGE, 0);
            DeckClient.model(side == 0 ? LEFT : RIGHT, poseStack, buffers, light);
            poseStack.popPose();
        }
        float spread = open * FOLDS * Mth.DEG_TO_RAD - LIP;
        if (spread > 0) for (int side = 0; side < 2; side++) bellows(side == 0, spread, poseStack.last(), buffers.getBuffer(BELLOWS), light, overlay);
        if (pylon != null) PrismRenderer.sleeve(Ease.smooth(pylon.ascent().ticks(partialTick), Ascent.CAGE - 2, Ascent.SLEEVE), poseStack, buffers, light, overlay);
        poseStack.popPose();
    }

    /** Each plate goes around the front, the outside and the back. */
    private static void bellows(boolean left, float spread, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay) {
        float edge = Math.min(EDGE, spread / 2);
        for (int i = 0; i < PLATES; i++) {
            float angle = Mth.lerp(i / (PLATES - 1F), edge, spread - edge), sin = Mth.sin(angle), cos = Mth.cos(angle), z = IN + i * DEEPER, half = WIDE / 2, high = LONG - STANDS, low = LONG + STANDS;
            for (int back = 0; back < 2; back++) {
                float at = back == 0 ? z : 16 - z;
                int nz = back == 0 ? -1 : 1;
                point(buffer, pose, left, sin, cos, 0, -half, at, 0, LONG, 0, 0, nz, light, overlay);
                point(buffer, pose, left, sin, cos, 0, half, at, WIDE, LONG, 0, 0, nz, light, overlay);
                point(buffer, pose, left, sin, cos, low, half, at, WIDE, 0, 0, 0, nz, light, overlay);
                point(buffer, pose, left, sin, cos, high, -half, at, 0, 0, 0, 0, nz, light, overlay);
            }
            float nx = left ? -sin : sin;
            point(buffer, pose, left, sin, cos, high, -half, z, z, 10, nx, cos, 0, light, overlay);
            point(buffer, pose, left, sin, cos, low, half, z, z, 10 + WIDE, nx, cos, 0, light, overlay);
            point(buffer, pose, left, sin, cos, low, half, 16 - z, 16 - z, 10 + WIDE, nx, cos, 0, light, overlay);
            point(buffer, pose, left, sin, cos, high, -half, 16 - z, 16 - z, 10, nx, cos, 0, light, overlay);
        }
    }

    /**
     * @param far  from the hinge, along the plate
     * @param down across it, towards the flap
     */
    private static void point(VertexConsumer buffer, PoseStack.Pose pose, boolean left, float sin, float cos, float far, float down, float z, float u, float v, float nx, float ny, float nz, int light, int overlay) {
        float x = (-sin * far - cos * down) / 16, y = (cos * far - sin * down) / 16;
        buffer.addVertex(pose, left ? x : 1 - x, HINGE + y, z / 16).setColor(-1).setUv(u / 16, v / 16).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(HoodEntity hood) {
        return new AABB(hood.getBlockPos()).inflate(1);
    }
}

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

/** What unfolds on a hood: a flap on each side, which comes to lie above the open half of the cage next to it, with a bellows between its lip and the body, and the same sleeve as below a prism. */
public final class HoodRenderer implements BlockEntityRenderer<HoodEntity> {
    private static final ModelResourceLocation LEFT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_left")), RIGHT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_right"));
    /** From upright against its side to as steep as the lid of the cage below it, in degrees. */
    private static final float FOLDS = 90 + PylonRenderer.OPEN;
    /** How far up they hang, so that they lie right on top of those lids. */
    private static final float HINGE = 3 / 16F;
    /** The bellows between a flap and the body, like the hood of a pram, in pixels: how many ribs it has, how far its folds are from the hinge, and how far from the front and the back. The lip of the flap is a pixel thick, and it holds on to the inner edge of that. */
    private static final int RIBS = 9, PARTS = 3;
    private static final float VALLEY = 8.5F, RIDGE = 9, IN = 1, OUT = 0.5F, LIP = (float) Math.atan2(1, RIDGE);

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
        if (spread > 0) for (int side = 0; side < 2; side++) bellows(side == 0, spread, poseStack.last(), buffers.getBuffer(PrismRenderer.SLEEVE), light, overlay);
        if (pylon != null) PrismRenderer.sleeve(Ease.smooth(pylon.ascent().ticks(partialTick), Ascent.CAGE - 2, Ascent.SLEEVE), poseStack, buffers, light, overlay);
        poseStack.popPose();
    }

    /** Starts at the upper edge of the opening in the body, and goes around the hinge until it gets to the lip of the flap. */
    private static void bellows(boolean left, float spread, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay) {
        for (int i = 0; i < RIBS * 2; i++) {
            float a = spread * i / (RIBS * 2), b = spread * (i + 1) / (RIBS * 2), v = i % 2 * 2 / 16F, end = v + 2 / 16F;
            boolean rises = i % 2 == 0;
            float ra = rises ? VALLEY : RIDGE, rb = rises ? RIDGE : VALLEY, za = rises ? IN : OUT, zb = rises ? OUT : IN, middle = (a + b) / 2, nx = (left ? -1 : 1) * Mth.sin(middle), ny = Mth.cos(middle);
            point(buffer, pose, left, a, ra, za, 0, v, nx, ny, 0, light, overlay);
            point(buffer, pose, left, b, rb, zb, 0, end, nx, ny, 0, light, overlay);
            point(buffer, pose, left, b, rb, 16 - zb, 14, end, nx, ny, 0, light, overlay);
            point(buffer, pose, left, a, ra, 16 - za, 14, v, nx, ny, 0, light, overlay);
            // Both ends are closed as well. In pieces, as they are much wider on the outside.
            for (int part = 0; part < PARTS; part++) for (int back = 0; back < 2; back++) {
                float near = part / (float) PARTS, far = (part + 1) / (float) PARTS, z0 = back == 0 ? za : 16 - za, z1 = back == 0 ? zb : 16 - zb;
                int nz = back == 0 ? -1 : 1;
                point(buffer, pose, left, a, ra * near, z0, 9 * near, v, 0, 0, nz, light, overlay);
                point(buffer, pose, left, b, rb * near, z1, 9 * near, end, 0, 0, nz, light, overlay);
                point(buffer, pose, left, b, rb * far, z1, 9 * far, end, 0, 0, nz, light, overlay);
                point(buffer, pose, left, a, ra * far, z0, 9 * far, v, 0, 0, nz, light, overlay);
            }
        }
    }

    /** @param angle from upright on its way down, around the hinge */
    private static void point(VertexConsumer buffer, PoseStack.Pose pose, boolean left, float angle, float far, float z, float u, float v, float nx, float ny, float nz, int light, int overlay) {
        float x = -Mth.sin(angle) * far / 16;
        buffer.addVertex(pose, left ? x : 1 - x, HINGE + Mth.cos(angle) * far / 16, z / 16).setColor(-1).setUv(u / 16, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(HoodEntity hood) {
        return new AABB(hood.getBlockPos()).inflate(1);
    }
}

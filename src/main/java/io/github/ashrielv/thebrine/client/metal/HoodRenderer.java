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

/** What unfolds on a hood: a flap on each side, which comes to lie above the open half of the cage next to it, and the same sleeve as below a prism. */
public final class HoodRenderer implements BlockEntityRenderer<HoodEntity> {
    private static final ModelResourceLocation LEFT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_left")), RIGHT = ModelResourceLocation.standalone(TheBrine.id("block/blaze_hood_flap_right"));
    /** From upright against its side to as steep as the lid of the cage below it, in degrees. */
    private static final float FOLDS = 90 + PylonRenderer.OPEN;
    /** How far up they hang, so that they lie right on top of those lids. */
    private static final float HINGE = 3 / 16F;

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
        if (pylon != null) PrismRenderer.sleeve(Ease.smooth(pylon.ascent().ticks(partialTick), Ascent.CAGE - 2, Ascent.SLEEVE), poseStack, buffers, light, overlay);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(HoodEntity hood) {
        return new AABB(hood.getBlockPos()).inflate(1);
    }
}

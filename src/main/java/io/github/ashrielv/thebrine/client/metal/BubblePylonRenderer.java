package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.deck.BubblePylonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.pet.Soul;

/** The drop in the middle of a bubble pylon, and the four brine rods around it. */
final class BubblePylonRenderer implements BlockEntityRenderer<BubblePylonEntity> {
    private static final ModelResourceLocation HEART = ModelResourceLocation.standalone(TheBrine.id("block/bubble_pylon_heart"));
    static final ModelResourceLocation ROD = ModelResourceLocation.standalone(TheBrine.id("block/brine_rod"));
    private static final int RODS = 4;
    /** How far away from the middle the rods are, loose and tight, and how far they lean over, in degrees. */
    private static final float WIDE = 7, CLOSE = 4.6F, LEAN = 24;

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(HEART);
        event.register(ROD);
    }

    @Override
    public void render(BubblePylonEntity pylon, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        draw(pylon.lean(partialTick), pylon.pinch(partialTick), PylonRenderer.age(pylon.getBlockPos(), partialTick), poseStack, buffers, light);
    }

    private static void draw(float lean, float pinch, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        light = DeckClient.atLeast(Mth.floor(4 + 9 * lean), light);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F + 0.045F * Mth.sin(age * 0.08F), 0.5F);
        poseStack.pushPose();
        // As the one in a conduit turns.
        poseStack.mulPose(new Quaternionf().rotationAxis(age * 0.05F, new Vector3f(0.5F, 1, 0.5F).normalize()));
        DeckClient.model(HEART, poseStack, buffers, light);
        poseStack.popPose();
        float far = Mth.lerp(pinch, WIDE, CLOSE), spin = age * (0.03F + 0.05F * lean + 0.04F * pinch * lean);
        for (int i = 0; i < RODS; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotation(spin + i * Mth.HALF_PI));
            poseStack.translate(far / 16, (0.8F * Mth.sin(age * 0.11F + i * 1.6F)) / 16, 0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(LEAN * Ease.smooth(lean) * (1 - 0.35F * pinch)));
            DeckClient.model(ROD, poseStack, buffers, light);
            poseStack.popPose();
        }
        if (lean > 0) Light.glow(poseStack, buffers, Vec3.ZERO, 0.75F, 0x21B5FF, 0.4F * lean);
        poseStack.popPose();
    }

    static void carry(@Nullable Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        draw(0, 0, age, poseStack, buffers, light);
    }

    @Override
    public AABB getRenderBoundingBox(BubblePylonEntity pylon) {
        return new AABB(pylon.getBlockPos()).inflate(0.2);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}

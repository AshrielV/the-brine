package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Quaternionf;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.pet.Soul;

/** The cage of a helm with the Flicker in it. Once it is up, the rods stand out like the spokes of a ship's wheel, and turn with the eyes of whoever steers. */
final class HelmRenderer implements BlockEntityRenderer<HelmEntity> {
    private static final ModelResourceLocation CAGE = ModelResourceLocation.standalone(TheBrine.id("block/flickering_helm_cage")), CHAIN = ModelResourceLocation.standalone(TheBrine.id("block/flickering_helm_chain"));
    private static final int RODS = 4;
    /** Where the middle of the cage is and how much higher it gets, in pixels. */
    private static final float MIDDLE = 9, HIGH = 15, SLAB = 4, LINK = 4;
    /** How far the middle of each rod is from that of the cage: pressed against its sides, and as a spoke. */
    private static final float CLOSE = 5.95F, SPOKE = 10.2F;
    private static final float HEAD = 0.92F, ROD = 0.95F;

    private final FlickerParts flicker;

    HelmRenderer(EntityModelSet models) {
        this.flicker = new FlickerParts(models);
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(CAGE);
        event.register(CHAIN);
        BubblePylonRenderer.registerModels(event);
        if (SubLevels.isLoaded()) BubbleCoreRenderer.registerModels(event);
    }

    @Override
    public void render(HelmEntity helm, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (helm.getLevel() == null || !(helm.getBlockState().getBlock() instanceof CageBlock)) return;
        Mount mount = CageBlock.mount(helm.getBlockState());
        // Most of it is in the other block by then.
        if (helm.rise(partialTick) > 0.5F) light = LevelRenderer.getLightColor(helm.getLevel(), helm.getBlockPos().relative(mount.top()));
        poseStack.pushPose();
        DeckClient.turn(mount, poseStack);
        this.draw(!helm.captive().isEmpty(), helm.rise(partialTick), helm.yaw(partialTick), helm.pitch(partialTick), PylonRenderer.age(helm.getBlockPos(), partialTick), poseStack, buffers, light);
        poseStack.popPose();
    }

    private void draw(boolean full, float rise, float yaw, float pitch, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float up = Ease.over(rise, 0, 1) * HIGH, out = Ease.smooth(rise, 0.35F, 1), lift = up + out * 0.35F * Mth.sin(age * 0.08F);
        for (float low = SLAB + lift - LINK; low > 0.2F && rise > 0; low -= LINK) {
            poseStack.pushPose();
            poseStack.translate(0, low / 16, 0);
            DeckClient.model(CHAIN, poseStack, buffers, light);
            poseStack.popPose();
        }
        poseStack.pushPose();
        poseStack.translate(0, lift / 16, 0);
        DeckClient.model(CAGE, poseStack, buffers, light);
        poseStack.translate(0.5F, MIDDLE / 16, 0.5F);
        if (full) this.flicker.head(HEAD, yaw, pitch, age, poseStack, buffers, light);
        // The wheel looks where they look, and rolls as they turn around.
        Quaternionf wheel = new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD).rotateZ((yaw + pitch) * Mth.DEG_TO_RAD);
        // They belong to the Flicker, so there are none without one.
        for (int i = 0; full && i < RODS; i++) {
            Quaternionf rest = new Quaternionf().rotationY(i * Mth.HALF_PI), spoke = new Quaternionf(wheel).rotateZ((i + 0.5F) * Mth.HALF_PI);
            poseStack.pushPose();
            poseStack.mulPose(rest.slerp(spoke, out));
            poseStack.translate(Mth.lerp(out, CLOSE, SPOKE) / 16, 0, 0);
            poseStack.mulPose(Axis.ZP.rotation(-out * Mth.HALF_PI));
            this.flicker.rod(i, ROD, true, age, poseStack, buffers, light);
            poseStack.popPose();
        }
        if (full) Light.glow(poseStack, buffers, Vec3.ZERO, 0.6F, 0xFF8A1F, 0.22F + 0.05F * Mth.sin(age * 0.19F));
        poseStack.popPose();
    }

    void carry(@Nullable Soul soul, float age, PoseStack poseStack, MultiBufferSource buffers, int light) {
        this.draw(soul != null, 0, 0, 0, age, poseStack, buffers, light);
    }

    @Override
    public AABB getRenderBoundingBox(HelmEntity helm) {
        return new AABB(helm.getBlockPos()).expandTowards(Vec3.atLowerCornerOf(helm.getBlockState().getValue(CageBlock.FACING).getNormal())).inflate(0.4);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}

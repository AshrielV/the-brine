package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.Ascent;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** All of a prism that moves, except for the blaze, which belongs to the pylon: the sleeve that comes down over that, the fire and the fluid in the chamber, and the light in the crystal. */
public final class PrismRenderer implements BlockEntityRenderer<PrismEntity> {
    private static final RenderType SLEEVE = RenderType.entityCutoutNoCull(TheBrine.id("textures/entity/prism_sleeve.png")), LENS = RenderType.entityTranslucent(TheBrine.id("textures/entity/prism_lens.png"));
    /** The ribs of the sleeve: how many there are, how high one is while they are folded up and while they are not, and how far out they are at the edges and in between, all in pixels. */
    private static final int RIBS = 6;
    private static final float FOLDED = 0.28F, UNFOLDED = 2.25F, OUTER = 6.95F, INNER = 6.55F, TOP = 17.6F - 16;
    /** The middle of the crystal and half its size, in pixels above the chamber. */
    private static final float LENS_HEIGHT = 16 + 13.6F, LENS_SIZE = 2.75F;
    private static final int PALE = 0xEEF6FF;

    @Override
    public void render(PrismEntity prism, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Mount mount = prism.mount();
        Pylon pylon = prism.pylon();
        Soul soul = pylon == null ? null : pylon.soul();
        float t = soul == null ? 0 : pylon.ascent().ticks(partialTick), fire = soul == null ? 0 : pylon.fire(partialTick), age = PylonRenderer.age(prism.getBlockPos(), partialTick);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        // Some of them only send their rods up here.
        boolean home = pylon != null && pylon.staysHome();
        if (!home) sleeve(Ease.smooth(t, Ascent.CAGE - 2, Ascent.SLEEVE), poseStack, buffers, light, overlay);
        float full = prism.height(partialTick);
        if (full > 0 && !prism.shown().isEmpty()) Liquid.basin(prism.shown(), prism.getBlockPos(), mount, full, age, poseStack, buffers);
        float there = home ? 0 : Ease.smooth(t, Ascent.HEAD, Ascent.IN_CHAMBER) * fire;
        if (there > 0) flames(soul, mount, there, age, poseStack, buffers);
        poseStack.popPose();
        float lit = Ease.smooth(t, Ascent.LIT, Ascent.TOP);
        PylonRenderer.later(poseStack, buffers, (turned, to) -> lens(soul, mount, lit, age, turned, to, light, overlay));
    }

    /** Folds down out of the lower ring. */
    private static void sleeve(float out, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (out <= 0) return;
        VertexConsumer buffer = buffers.getBuffer(SLEEVE);
        float high = Mth.lerp(out, FOLDED, UNFOLDED), y = TOP;
        for (int rib = 0; rib < RIBS; rib++) {
            ring(buffer, poseStack.last(), y, INNER, y - high / 2, OUTER, 0, light, overlay);
            ring(buffer, poseStack.last(), y - high / 2, OUTER, y - high, INNER, 2, light, overlay);
            y -= high;
        }
        // The last one ends in a flat edge.
        ring(buffer, poseStack.last(), y, INNER, y - 0.5F, INNER, 8, light, overlay);
        ring(buffer, poseStack.last(), y - 0.5F, INNER, y - 0.5F, INNER - 0.7F, 9, light, overlay);
    }

    /**
     * Four sides around the axis, in pixels.
     *
     * @param row the first of the two rows of the picture that go on it, from the upper to the lower edge
     */
    private static void ring(VertexConsumer buffer, PoseStack.Pose pose, float top, float topOut, float bottom, float bottomOut, int row, int light, int overlay) {
        for (int side = 0; side < 4; side++) {
            float nx = side == 0 ? 0 : side == 1 ? 1 : side == 2 ? 0 : -1, nz = side == 0 ? -1 : side == 1 ? 0 : side == 2 ? 1 : 0, rise = topOut < bottomOut ? 0.35F : topOut > bottomOut ? -0.35F : 0;
            float v = row / 16F, end = (row + (row < 8 ? 2 : 1)) / 16F, length = 1 / Mth.sqrt(1 + rise * rise);
            for (int i = 0; i < 4; i++) {
                boolean low = i == 1 || i == 2;
                float along = i < 2 ? -1 : 1, out = low ? bottomOut : topOut, x = nx * out - nz * along * out, z = nz * out + nx * along * out;
                buffer.addVertex(pose, 0.5F + x / 16, (low ? bottom : top) / 16, 0.5F + z / 16).setColor(-1).setUv((along + 1) * 7 / 16, low ? end : v).setOverlay(overlay).setLight(light).setNormal(pose, nx * length, rise * length, nz * length);
            }
        }
    }

    /** The same fire as in the brazier, all around its head. */
    private static void flames(Soul soul, Mount mount, float strength, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Vector3f up = poseStack.last().transformNormal(mount.level().transform(new Vector3f(0, 1, 0)), new Vector3f());
        int flame = Light.fadeAlpha(soul.flame(), strength), core = Light.fadeAlpha(soul.core(), strength);
        VertexConsumer buffer = PylonRenderer.flames(buffers);
        for (int side = 0; side < 4; side++) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(mount.level().rotateY(side * Mth.HALF_PI));
            PylonRenderer.sheet(buffer, poseStack.last(), up, age, side, -5.7F, -5.8F, 0.95F, flame, core);
            poseStack.popPose();
        }
    }

    /** Pale as long as nobody is there, and in the color of the blaze after that. */
    private static void lens(@Nullable Soul soul, Mount mount, float lit, float age, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(mount.turn());
        poseStack.translate(0, (LENS_HEIGHT - 8) / 16, 0);
        int color = FastColor.ARGB32.opaque(soul == null ? PALE : Light.mix(PALE, soul.flame(), lit * 0.8F)), glow = LightTexture.pack(Math.max(LightTexture.block(light), (int) (15 * lit)), LightTexture.sky(light));
        if (soul != null) Light.glow(poseStack, buffers, Vec3.ZERO, 0.95F * lit * (1 + 0.04F * Mth.sin(age * 0.21F)), soul.flame(), 0.75F * lit);
        VertexConsumer buffer = buffers.getBuffer(LENS);
        PoseStack.Pose pose = poseStack.last();
        float half = LENS_SIZE / 16, edge = 10 / 16F;
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float a = i == 1 || i == 2 ? half : -half, b = i > 1 ? half : -half, c = side * half;
                    buffer.addVertex(pose, axis == 0 ? c : a, axis == 1 ? c : b, axis == 2 ? c : axis == 0 ? a : b).setColor(color).setUv(a > 0 ? edge : 0, b > 0 ? 0 : edge).setOverlay(overlay).setLight(glow)
                            .setNormal(pose, axis == 0 ? side : 0, axis == 1 ? side : 0, axis == 2 ? side : 0);
                }
            }
        }
        poseStack.popPose();
    }

    /** It reaches down to the pylon and up to the end of the nozzle. */
    @Override
    public AABB getRenderBoundingBox(PrismEntity prism) {
        return prism.mount().box(new AABB(-0.1, -1, -0.1, 1.1, 2.1, 1.1)).move(prism.getBlockPos());
    }
}

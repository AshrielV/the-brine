package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.RadiationWave;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A flash and a cube of light that grows out of it: hardly anything in the middle of its sides, and brighter and brighter towards the edges. It is blue at first and then green. */
public class RadiationWaveRenderer extends EntityRenderer<RadiationWave> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/radiation.png");
    /** It adds to what is behind it, as light does. */
    private static final RenderType SIDES = RenderType.eyes(TEXTURE);
    /** How many blocks the texture covers. */
    private static final float TILE = 8;
    /** Into how many steps the light at the edges is divided, and how many blocks wide each of them is. */
    private static final int STEPS = 7;
    private static final float STEP = 0.25F;

    public RadiationWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RadiationWave wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = wave.tickCount + partialTick, half = Math.max(wave.extent(age), 0.05F), size = wave.size(), flash = Ease.hit(age, 0, 9);
        int color = Light.mix(UraniumMotions.BLUE, Metal.URANIUM.flame, Ease.smooth(age, 2, 9));
        float left = 1 - Ease.smooth(age, 3, RadiationWave.GONE);
        // The flash is between it and the camera, or else the ground would hide half of it.
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(wave.getPosition(partialTick));
        double far = camera.length();
        Vec3 near = far < 0.1 ? Vec3.ZERO : camera.scale(Math.min(far * 0.6, size * 0.8) / far);
        flash *= Shock.brightness();
        Light.glow(poseStack, buffers, near, size * 2.1F * (0.6F + 0.4F * Ease.out(age, 0, 3)), UraniumMotions.BLUE, flash);
        Light.glow(poseStack, buffers, near, size * 0.9F, 0xBFE0FF, flash * 0.8F);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(SIDES);
        PoseStack.Pose pose = poseStack.last();
        int tint = Light.fade(color, left * 0.2F);
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
            float a = corner == 1 || corner == 2 ? half : -half, b = corner > 1 ? half : -half, c = side * half;
            // The pattern stays where it is while the cube grows over it.
            buffer.addVertex(pose, axis == 0 ? c : a, axis == 1 ? c : axis == 0 ? a : b, axis == 2 ? c : b).setColor(tint).setUv((a + axis * 1.5F) / TILE, (b + side) / TILE)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) this.frame(poseStack, buffers, axis, side * half, half, color, left);
        int edge = Light.mix(color, 0xFFFFFF, 0.35F);
        for (int axis = 0; axis < 3; axis++) for (int i = 0; i < 4; i++) {
            double a = (i & 1) == 0 ? half : -half, b = (i & 2) == 0 ? half : -half;
            Vec3 from = axis == 0 ? new Vec3(-half, a, b) : axis == 1 ? new Vec3(a, -half, b) : new Vec3(a, b, -half), to = axis == 0 ? new Vec3(half, a, b) : axis == 1 ? new Vec3(a, half, b) : new Vec3(a, b, half);
            Light.bar(poseStack, buffers, from, to, 1 / 16F, edge, left * 0.5F, true);
        }
        super.render(wave, yaw, partialTick, poseStack, buffers, light);
    }

    /** The light along the edges of a side, which gets weaker towards its middle step by step. */
    private void frame(PoseStack poseStack, MultiBufferSource buffers, int axis, float c, float half, int color, float strength) {
        for (int step = 0; step < STEPS; step++) {
            float outer = half - step * STEP, inner = Math.max(outer - STEP, 0), share = 1 - step / (float) STEPS, middle = (outer + inner) / 2, wide = (outer - inner) / 2;
            if (outer <= 0) return;
            for (int way = -1; way <= 1; way += 2) {
                Light.shine(poseStack, buffers, at(axis, way * middle, 0, c), at(axis, wide, 0, 0), at(axis, 0, outer, 0), color, strength * share * share * 0.3F);
                Light.shine(poseStack, buffers, at(axis, 0, way * middle, c), at(axis, inner, 0, 0), at(axis, 0, wide, 0), color, strength * share * share * 0.3F);
            }
        }
    }

    private static Vec3 at(int axis, double a, double b, double c) {
        return axis == 0 ? new Vec3(c, a, b) : axis == 1 ? new Vec3(a, c, b) : new Vec3(a, b, c);
    }

    @Override
    public ResourceLocation getTextureLocation(RadiationWave wave) {
        return TEXTURE;
    }
}

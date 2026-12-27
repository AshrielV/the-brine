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
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A flash and a cube that grows out of it. It is blue at first and then green, and loses one pixel after the other. */
public class RadiationWaveRenderer extends EntityRenderer<RadiationWave> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/radiation.png");
    private static final RenderType SIDES = RenderType.entityTranslucentEmissive(TEXTURE);
    /** How many blocks the texture covers. */
    private static final float TILE = 4;

    public RadiationWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RadiationWave wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = wave.tickCount + partialTick, half = Math.max(wave.extent(age), 0.05F), size = wave.size(), flash = Ease.hit(age, 0, 9);
        int color = Light.mix(UraniumMotions.BLUE, Metal.URANIUM.flame, Ease.smooth(age, 2, 9));
        float left = 1 - Ease.smooth(age, 4, RadiationWave.GONE);
        // The flash is between it and the camera, or else the ground would hide half of it.
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(wave.getPosition(partialTick));
        double far = camera.length();
        Vec3 near = far < 0.1 ? Vec3.ZERO : camera.scale(Math.min(far * 0.6, size * 0.8) / far);
        flash *= Shock.brightness();
        Light.glow(poseStack, buffers, near, size * 2.1F * (0.6F + 0.4F * Ease.out(age, 0, 3)), UraniumMotions.BLUE, flash);
        Light.glow(poseStack, buffers, near, size * 0.9F, 0xBFE0FF, flash * 0.8F);
        VertexConsumer buffer = buffers.getBuffer(SIDES);
        PoseStack.Pose pose = poseStack.last();
        int tint = FastColor.ARGB32.color((int) (255 * Mth.clamp(left, 0, 1)), color);
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
            float a = corner == 1 || corner == 2 ? half : -half, b = corner > 1 ? half : -half, c = side * half;
            // The pattern stays where it is while the cube grows over it.
            buffer.addVertex(pose, axis == 0 ? c : a, axis == 1 ? c : axis == 0 ? a : b, axis == 2 ? c : b).setColor(tint).setUv((a + axis * 1.5F) / TILE, (b + side) / TILE)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
        int edge = Light.mix(color, 0xFFFFFF, 0.2F);
        for (int axis = 0; axis < 3; axis++) for (int i = 0; i < 4; i++) {
            double a = (i & 1) == 0 ? half : -half, b = (i & 2) == 0 ? half : -half;
            Vec3 from = axis == 0 ? new Vec3(-half, a, b) : axis == 1 ? new Vec3(a, -half, b) : new Vec3(a, b, -half), to = axis == 0 ? new Vec3(half, a, b) : axis == 1 ? new Vec3(a, half, b) : new Vec3(a, b, half);
            Light.bar(poseStack, buffers, from, to, 1 / 16F, edge, left * 0.6F, true);
        }
        super.render(wave, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(RadiationWave wave) {
        return TEXTURE;
    }
}

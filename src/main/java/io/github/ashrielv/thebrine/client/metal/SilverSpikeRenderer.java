package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A slender crystal with four sides that spins as it flies. */
public class SilverSpikeRenderer extends EntityRenderer<SilverSpike> {
    /** Half its thickness, and how far the tip and the end are from its middle. */
    private static final float WIDTH = 0.085F, TIP = 0.62F, END = 0.3F;

    private final float size, longer;

    /**
     * @param size   how large they are, compared to those of a silver Flicker
     * @param longer how much longer than those for their width
     */
    public SilverSpikeRenderer(EntityRendererProvider.Context context, float size, float longer) {
        super(context);
        this.longer = longer;
        this.size = size;
    }

    @Override
    public void render(SilverSpike spike, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float yRot = Mth.rotLerp(partialTick, spike.yRotO, spike.getYRot()) * Mth.DEG_TO_RAD, xRot = Mth.lerp(partialTick, spike.xRotO, spike.getXRot()) * Mth.DEG_TO_RAD;
        Vec3 way = new Vec3(Mth.sin(yRot) * Mth.cos(xRot), Mth.sin(xRot), Mth.cos(yRot) * Mth.cos(xRot)), at = new Vec3(0, spike.getBbHeight() / 2, 0);
        draw(poseStack, buffers.getBuffer(Extras.spikes()), at, way, this.size, this.longer, 1);
        Light.glow(poseStack, buffers, at, 0.9F * this.size, Metal.SILVER.flame, 0.6F);
        super.render(spike, yaw, partialTick, poseStack, buffers, light);
    }

    /** Draws a spike around this point that points in this direction. */
    static void draw(PoseStack poseStack, VertexConsumer buffer, Vec3 at, Vec3 way, float size, float alpha) {
        draw(poseStack, buffer, at, way, size, 1, alpha);
    }

    /** @param longer how much longer than usual it is for its width */
    static void draw(PoseStack poseStack, VertexConsumer buffer, Vec3 at, Vec3 way, float size, float longer, float alpha) {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.toVector3f()));
        poseStack.scale(size, size * longer, size);
        PoseStack.Pose pose = poseStack.last();
        int color = FastColor.ARGB32.color((int) (255 * Mth.clamp(alpha, 0, 1)), 255, 255, 255);
        for (int side = 0; side < 4; side++) {
            float a = side * Mth.HALF_PI, b = a + Mth.HALF_PI, u = side / 4F, middle = u + 0.125F;
            float ax = Mth.cos(a) * WIDTH, az = Mth.sin(a) * WIDTH, bx = Mth.cos(b) * WIDTH, bz = Mth.sin(b) * WIDTH;
            vertex(buffer, pose, ax, 0, az, u, 0.68F, color);
            vertex(buffer, pose, 0, TIP, 0, middle, 0, color);
            vertex(buffer, pose, 0, TIP, 0, middle, 0, color);
            vertex(buffer, pose, bx, 0, bz, u + 0.25F, 0.68F, color);
            vertex(buffer, pose, bx, 0, bz, u + 0.25F, 0.68F, color);
            vertex(buffer, pose, 0, -END, 0, middle, 1, color);
            vertex(buffer, pose, 0, -END, 0, middle, 1, color);
            vertex(buffer, pose, ax, 0, az, u, 0.68F, color);
        }
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(SilverSpike spike) {
        return TheBrine.id("textures/entity/metal/silver_spike.png");
    }
}

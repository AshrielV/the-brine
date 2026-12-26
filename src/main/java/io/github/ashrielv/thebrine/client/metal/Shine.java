package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.NickelMob;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A band of light that slides over all of a nickel mob, pixel by pixel, from one lower corner to the opposite upper one as seen by the player. */
final class Shine<T extends Mob & MetalMob> extends RenderLayer<T, MetalModel<T>> {
    /** Half of the way that it slides, half its width, how far behind it the thin one follows, and half the width of that, in blocks. */
    private static final float WAY = 1.45F, BAND = 0.17F, BEHIND = 0.4F, THIN = 0.045F;
    /** How far above the surface it is, in pixels. */
    private static final float ABOVE = 0.12F;

    Shine(RenderLayerParent<T, MetalModel<T>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        float progress = mob instanceof NickelMob nickel ? nickel.gleam().progress(partialTick) : -1;
        if (progress < 0 || mob.isInvisible()) return;
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        // A slanted line, that goes to the right and up.
        Vector3f way = right.mul(0.62F).add(up.mul(0.78F));
        Vector3f middle = poseStack.last().pose().transformPosition(new Vector3f(0, 0.5F, 0));
        float front = middle.dot(way) + (progress * 2 - 1) * WAY;
        VertexConsumer buffer = Light.solid(buffers);
        Pose pose = this.getParentModel().pose;
        for (int i = 0; i < pose.parts.length; i++) {
            Pose.Part part = pose.parts[i];
            if (part.size < 0.05F) continue;
            boolean head = i == pose.rods;
            poseStack.pushPose();
            poseStack.translate(part.at.x / 16, part.at.y / 16, part.at.z / 16);
            poseStack.mulPose(part.turn);
            poseStack.scale(part.size / 16, part.size * part.stretch / 16, part.size / 16);
            box(buffer, poseStack.last().pose(), way, front, head ? 4 : 1, 4, head ? 4 : 1);
            poseStack.popPose();
        }
    }

    /** All pixels of a box that the light is on. The box reaches this far from its middle in each direction. */
    private static void box(VertexConsumer buffer, Matrix4f pose, Vector3f way, float front, int width, int height, int depth) {
        Vector3f at = new Vector3f();
        int[] size = {width, height, depth};
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            for (int side = -1; side <= 1; side += 2) {
                for (int a = -size[u]; a < size[u]; a++) {
                    for (int b = -size[v]; b < size[v]; b++) {
                        point(at, axis, side * (size[axis] + ABOVE), a + 0.5F, b + 0.5F);
                        float light = light(pose.transformPosition(at).dot(way) - front);
                        if (light <= 0) continue;
                        int color = Light.fadeAlpha(Light.mix(Metal.NICKEL.light, 0xFFFFFF, light), light);
                        for (int corner = 0; corner < 4; corner++) {
                            point(at, axis, side * (size[axis] + ABOVE), a + (corner == 1 || corner == 2 ? 1 : 0), b + corner / 2);
                            pose.transformPosition(at);
                            buffer.addVertex(at.x, at.y, at.z).setColor(color);
                        }
                    }
                }
            }
        }
    }

    private static void point(Vector3f at, int axis, float out, float a, float b) {
        at.setComponent(axis, out);
        at.setComponent((axis + 1) % 3, a);
        at.setComponent((axis + 2) % 3, b);
    }

    /** How bright it is this far ahead of the middle of the band. Only in a few steps, like everything that is made of pixels. */
    private static float light(float ahead) {
        float off = Math.abs(ahead) / BAND;
        if (off < 1) return off < 0.5F ? 0.95F : 0.6F;
        return Math.abs(ahead + BEHIND) < THIN ? 0.55F : 0;
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Things of moonlit silver, made of square pieces like everything else around here. They get thinner towards the tip step by step, and never spin. The texture comes from art/silver_spike.py. */
enum SilverShape {
    /** What silver Flickers and blazes shoot. */
    SPIKE(0, 5, new int[][]{{1, 1, 2}, {2, 2, 2}, {3, 3, 4}, {2, 2, 4}, {1, 1, 3}}, new int[][]{}),
    /** What the one in a prism shoots: a long spear with a crescent below its blade. */
    SPEAR(16, 18, new int[][]{{1, 1, 1}, {3, 3, 2}, {2, 2, 21}, {3, 3, 1}, {2, 2, 3}, {4, 4, 3}, {3, 3, 2}, {5, 3, 9}, {4, 2, 4}, {3, 2, 4}, {2, 1, 3}, {1, 1, 3}},
            new int[][]{{2, 28, 4, 30}, {4, 29, 6, 32}, {6, 31, 7, 37}, {5, 36, 6, 39}, {4, 38, 5, 41}}),
    /** What comes out of the ground. */
    SPIRE(73, 18, new int[][]{{7, 7, 12}, {6, 6, 11}, {5, 5, 10}, {4, 4, 8}, {3, 3, 6}, {2, 2, 4}, {1, 1, 3}}, new int[][]{});

    private static final float PIXEL = 1 / 16F, WIDTH = 32, HEIGHT = 128;

    /** One piece, in pixels. The numbers of its texture are for the sides that look along z, and for those that look along x. */
    private record Piece(float x0, float y0, float z0, float x1, float y1, float z1, int u, int sideU, int v) {
    }

    private final List<Piece> pieces = new ArrayList<>();

    /**
     * @param row    where it begins in the texture
     * @param behind how much of it is behind its middle
     * @param steps  how wide, how deep and how long each piece is, from the end to the tip
     * @param fins   flat pieces on both sides of it, from the middle outwards, each with two corners
     */
    SilverShape(int row, int behind, int[][] steps, int[][] fins) {
        int y = 0;
        for (int[] step : steps) {
            float wide = step[0] / 2F, deep = step[1] / 2F;
            this.pieces.add(new Piece(-wide, y - behind, -deep, wide, y + step[2] - behind, deep, (8 - step[0]) / 2, 8 + (8 - step[1]) / 2, row + y));
            y += step[2];
        }
        for (int[] fin : fins) for (int side = -1; side <= 1; side += 2)
            this.pieces.add(new Piece(Math.min(fin[0] * side, fin[2] * side), fin[1] - behind, -0.5F, Math.max(fin[0] * side, fin[2] * side), fin[3] - behind, 0.5F, 16 + fin[0], 16 + fin[0], row + fin[1]));
    }

    /** Draws it around this point, with its tip in this direction. */
    void draw(PoseStack poseStack, VertexConsumer buffer, Vec3 at, Vec3 way, float size, float alpha) {
        if (size <= 0 || alpha <= 0) return;
        Vector3f ahead = way.toVector3f().normalize(), side = Math.abs(ahead.y) > 0.99F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(ahead).normalize(), out = new Vector3f(side).cross(ahead);
        if (this == SPEAR) {
            // Its crescent stands upright, so that one can see it from the side.
            Vector3f flat = side;
            side = out;
            out = flat.negate();
        }
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(side, ahead, out)));
        poseStack.scale(size * PIXEL, size * PIXEL, size * PIXEL);
        int opacity = (int) (255 * Mth.clamp(alpha, 0, 1));
        // The upper sides are the lightest, whichever way it points.
        int right = shade(side.y, 0.88F, opacity), left = shade(-side.y, 0.88F, opacity), front = shade(out.y, 1, opacity), back = shade(-out.y, 1, opacity), tip = shade(ahead.y, 1, opacity), end = shade(-ahead.y, 0.8F, opacity);
        PoseStack.Pose pose = poseStack.last();
        for (Piece one : this.pieces) {
            float wide = one.x1 - one.x0, deep = one.z1 - one.z0, high = one.y1 - one.y0;
            face(buffer, pose, front, one.x0, one.y0, one.z1, wide, 0, 0, 0, high, 0, one.u, one.v, wide, high);
            face(buffer, pose, back, one.x1, one.y0, one.z0, -wide, 0, 0, 0, high, 0, one.u, one.v, wide, high);
            face(buffer, pose, right, one.x1, one.y0, one.z1, 0, 0, -deep, 0, high, 0, one.sideU, one.v, deep, high);
            face(buffer, pose, left, one.x0, one.y0, one.z0, 0, 0, deep, 0, high, 0, one.sideU, one.v, deep, high);
            face(buffer, pose, tip, one.x0, one.y1, one.z1, wide, 0, 0, 0, 0, -deep, one.u, one.v + high - 1, wide, 1);
            face(buffer, pose, end, one.x0, one.y0, one.z0, wide, 0, 0, 0, 0, deep, one.u, one.v, wide, 1);
        }
        poseStack.popPose();
    }

    private static int shade(float up, float base, int opacity) {
        int light = (int) (255 * base * (0.86F + 0.14F * up));
        return FastColor.ARGB32.color(opacity, light, light, Math.min(255, light + 8));
    }

    /** From this corner along two of its edges. As far as the game knows, all of them look up, or it would be darker the flatter it flies. */
    private static void face(VertexConsumer buffer, PoseStack.Pose pose, int color, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float u, float v, float wide, float high) {
        vertex(buffer, pose, color, x, y, z, u, v);
        vertex(buffer, pose, color, x + ax, y + ay, z + az, u + wide, v);
        vertex(buffer, pose, color, x + ax + bx, y + ay + by, z + az + bz, u + wide, v + high);
        vertex(buffer, pose, color, x + bx, y + by, z + bz, u, v + high);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int color, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u / WIDTH, v / HEIGHT).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

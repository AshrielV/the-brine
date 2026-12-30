package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Things of moonlit silver, each of them painted on two flat pieces that cross, like a flower or an arrow. A small slice across them is there for whoever looks at them from behind. They never spin. The texture comes from art/silver_spike.py. */
enum SilverShape {
    /** What silver Flickers and blazes shoot. */
    SPIKE(32, 0, 3, 15, 5, new Slice(32, 24, 3, 5.5F)),
    /** What the one in a prism shoots: a long spear with a crescent below its blade. */
    SPEAR(0, 0, 16, 56, 18, new Slice(32, 32, 14, 29)),
    /** What comes out of the ground. Nobody sees that from below. */
    SPIRE(16, 0, 7, 54, 18, null);

    private static final float PIXEL = 1 / 16F, TEXTURE = 64;

    /** Where it is in the texture, how wide it is, and how far from the end it sits. */
    private record Slice(int u, int v, int size, float high) {
    }

    private final int u, v, wide, high, behind;
    private final Slice slice;

    /** @param behind how much of it is behind its middle, in pixels like everything else */
    SilverShape(int u, int v, int wide, int high, int behind, Slice slice) {
        this.u = u;
        this.v = v;
        this.wide = wide;
        this.high = high;
        this.behind = behind;
        this.slice = slice;
    }

    /** Draws it around this point, with its tip in this direction. */
    void draw(PoseStack poseStack, VertexConsumer buffer, Vec3 at, Vec3 way, float size, float alpha) {
        if (size <= 0 || alpha <= 0) return;
        // One of them stands upright, so that one can see all of what is painted there from the side.
        Vector3f ahead = way.toVector3f().normalize(), other = Math.abs(ahead.y) > 0.99F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(ahead).normalize(), one = new Vector3f(other).cross(ahead);
        Vector3f end = new Vector3f(ahead).mul(-this.behind * size * PIXEL).add((float) at.x, (float) at.y, (float) at.z), length = new Vector3f(ahead).mul(this.high * size * PIXEL);
        int opacity = (int) (255 * Mth.clamp(alpha, 0, 1)), light = FastColor.ARGB32.color(opacity, 255, 255, 255), shade = FastColor.ARGB32.color(opacity, 222, 226, 238);
        PoseStack.Pose pose = poseStack.last();
        float half = this.wide * size * PIXEL / 2;
        piece(buffer, pose, new Vector3f(one).mul(-half).add(end), new Vector3f(one).mul(2 * half), length, this.u, this.v, this.wide, this.high, light);
        piece(buffer, pose, new Vector3f(other).mul(-half).add(end), new Vector3f(other).mul(2 * half), length, this.u, this.v, this.wide, this.high, shade);
        if (this.slice == null) return;
        float part = this.slice.size * size * PIXEL / 2;
        Vector3f corner = new Vector3f(ahead).mul(this.slice.high * size * PIXEL).add(end).sub(new Vector3f(one).mul(part)).sub(new Vector3f(other).mul(part));
        piece(buffer, pose, corner, one.mul(2 * part), other.mul(2 * part), this.slice.u, this.slice.v, this.slice.size, this.slice.size, light);
    }

    /** From this corner along two of its edges. As far as the game knows, all of them look up, or it would be darker the flatter it flies. */
    private static void piece(VertexConsumer buffer, PoseStack.Pose pose, Vector3f corner, Vector3f across, Vector3f along, float u, float v, float wide, float high, int color) {
        vertex(buffer, pose, color, corner.x, corner.y, corner.z, u, v);
        vertex(buffer, pose, color, corner.x + across.x, corner.y + across.y, corner.z + across.z, u + wide, v);
        vertex(buffer, pose, color, corner.x + across.x + along.x, corner.y + across.y + along.y, corner.z + across.z + along.z, u + wide, v + high);
        vertex(buffer, pose, color, corner.x + along.x, corner.y + along.y, corner.z + along.z, u, v + high);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int color, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u / TEXTURE, v / TEXTURE).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}

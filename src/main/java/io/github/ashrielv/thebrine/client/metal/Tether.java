package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Arms;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * What ties the nickel ones to the things that they move, after the galena gauntlet of Alex's Caves: a thin line that crackles, more so when
 * it is short, blue as long as it pushes and red when it pulls. Little squares run along it, away from the mob or back to it.
 */
final class Tether {
    private static final int PUSH_CORE = 0xB9C6FF, PULL_CORE = 0xFFC3B4;
    private static final float WIDTH = 0.045F, STEPS_PER_BLOCK = 2.2F, BEADS = 1.25F, PIXELS = 32;

    private Tether() {
    }

    static int color(float pull) {
        return Light.mix(Arms.PUSH, Arms.PULL, pull);
    }

    static int core(float pull) {
        return Light.mix(PUSH_CORE, PULL_CORE, pull);
    }

    /**
     * @param from where the mob holds it
     * @param pull from 0 if it pushes to 1 if it pulls
     */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, int id, float age, float pull, float strength) {
        Vec3 way = to.subtract(from);
        float length = Light.length(way);
        if (length < 0.1F || strength <= 0.02F) return;
        to = from.add(way = way.normalize().scale(length));
        Vec3 ahead = way.scale(1 / length), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        int color = color(pull), core = core(pull);
        strand(poseStack, buffers, from, ahead, side, up, length, id * 31L, age, color, core, strength, 1);
        strand(poseStack, buffers, from, ahead, side, up, length, id * 31L + 17, age + 1, color, core, strength * 0.55F, 0.6F);
        // From blue to red they slow down, stop, and run the other way.
        float run = Mth.positiveModulo(age * 0.32F * (1 - 2 * pull), BEADS);
        for (float at = run; at < length - 0.15F; at += BEADS) {
            float near = Math.min(Math.min(at, length - at) / 0.6F, 1), half = (float) Math.rint((0.07F + 0.035F * near) * PIXELS) / PIXELS;
            if (near < 0.25F) continue;
            Vec3 middle = from.add(ahead.scale(at)), last = middle.add(side.scale(-half)).add(up.scale(-half));
            for (int corner = 0; corner < 4; corner++) {
                Vec3 next = middle.add(side.scale(corner < 2 ? half : -half)).add(up.scale(corner == 0 || corner == 3 ? -half : half));
                Light.bar(poseStack, buffers, last, next, 0.03F, Light.mix(color, core, 0.3F), strength * near * 0.9F, false);
                last = next;
            }
        }
        Light.glow(poseStack, buffers, from, 0.45F, color, strength * 0.7F);
        Light.glow(poseStack, buffers, to, 0.6F, color, strength * 0.8F);
    }

    private static void strand(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 ahead, Vec3 side, Vec3 up, float length, long seed, float age, int color, int core, float strength, float thick) {
        RandomSource random = RandomSource.create((seed * 7919 + (long) (age / 2)) * 0x9E3779B97F4A7C15L);
        int steps = Mth.clamp((int) (length * STEPS_PER_BLOCK) + 1, 3, 60);
        float spread = Mth.clamp((10 - length) / 10 * 0.2F, 0.05F, 0.17F) * (0.6F + 0.4F * thick);
        Vec3[] corners = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float at = i / (float) steps, loose = i == 0 || i == steps ? 0 : spread;
            Vec3 corner = from.add(ahead.scale(at * length)).add(side.scale((random.nextFloat() * 2 - 1) * loose)).add(up.scale((random.nextFloat() * 2 - 1) * loose));
            corners[i] = i == 0 || i == steps ? corner : new Vec3(Math.rint(corner.x * PIXELS) / PIXELS, Math.rint(corner.y * PIXELS) / PIXELS, Math.rint(corner.z * PIXELS) / PIXELS);
        }
        for (int i = 0; i < steps; i++) Light.bar(poseStack, buffers, corners[i], corners[i + 1], WIDTH * thick * 2.6F, color, 0.45F * strength, true);
        for (int i = 0; i < steps; i++) Light.bar(poseStack, buffers, corners[i], corners[i + 1], WIDTH * thick, Light.mix(color, core, random.nextFloat() * 0.45F), strength, false);
    }
}

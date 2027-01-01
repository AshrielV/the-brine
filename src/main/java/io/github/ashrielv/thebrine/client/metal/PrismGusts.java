package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Gale;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The fan of an aluminum blaze in a prism, and the wind that this makes: streaks that get slower the further away they are, in the color of whatever they blow through. */
final class PrismGusts {
    private static final int RODS = 4;
    private static final float NOZZLE = 48;
    /** How many streaks a stream has for each block of its length, and at least. */
    private static final float DENSITY = 0.3F;
    private static final int LEAST = 3, MOST = 600;

    private PrismGusts() {
    }

    /** The rods are the blades of the fan, right in front of the nozzle. They spread out if there is more than one stream. */
    static void gale(Gale gale, PylonActs.Scene now) {
        float shown = Ease.smooth(gale.shown(now.partialTick())), warm = gale.warmth(now.partialTick()), turned = gale.fan().angle(now.partialTick()), age = now.age(), out = gale.isStrong() ? 15 : 8.5F;
        if (shown <= 0) return;
        float shake = gale.fan().pace() * 0.12F;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + turned, x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part rod = now.pose().rod(i), blade = PylonActs.part().at(x * out, -NOZZLE - 3.5F + Mth.sin(age * 2.9F + i * 2) * shake * 2, z * out).point(x, -0.18F, z);
            rod.move(0, -shown * (1 - shown) * 50, 0).mix(blade, shown);
            rod.heat = Math.max(0.15F, warm * 0.9F) * shown;
        }
        now.pose().head().move(Mth.sin(age * 4.3F) * shake, 0, Mth.cos(age * 3.7F) * shake).heat = warm * 0.7F * shown;
    }

    static void gale(Gale gale, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = gale.shown(partialTick), warm = gale.warmth(partialTick) * shown;
        float[] lengths = gale.wind().lengths();
        if (shown <= 0) return;
        PrismActs.fill(poseStack, buffers, 0xFF7A20, 0xFFD890, warm * (0.8F + 0.1F * Mth.sin(age * 0.6F)), age);
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 1.6F * shown, warm > 0.1F ? Metal.IRON.flame : Metal.ALUMINUM.core, 0.35F * shown + 0.4F * warm);
        int width = (int) Math.round(Math.sqrt(lengths.length));
        for (int i = 0; i < lengths.length; i++) {
            float length = lengths[i];
            if (length < 0.2F) continue;
            Vec3 foot = new Vec3(1 - width / 2.0 + i % width, 3.02, 1 - width / 2.0 + i / width);
            int streaks = Math.max(LEAST, Math.min(Math.round(length * DENSITY), MOST / lengths.length));
            for (int streak = 0; streak < streaks; streak++) {
                float life = age * (0.03F + 0.02F * gale.force()) * (32 / (length + 8)) + streak * 0.618F + i * 0.377F, t = Mth.frac(life);
                RandomSource random = RandomSource.create((long) Math.floor(life) * 131L + i * 7919L + streak * 104729L);
                // It starts out fast.
                float head = length * (1 - (1 - t) * (1 - t)), tail = Math.max(head - (0.5F + 1.6F * (1 - t)), 0), strength = Math.min(1, Math.min(t * 6, (1 - t) * 3)) * shown;
                Vec3 at = foot.add(pixels(random), 0, pixels(random));
                int color = gale.wind().color(i, head), solid = color & 0xFFFFFF;
                strength *= Math.min(1, (color >>> 24) / 255F * 2.4F);
                float middle = (head + tail) / 2;
                double step = (random.nextBoolean() ? 1 : -1) / 16.0;
                // Bent by a pixel somewhere in the middle.
                Light.bar(poseStack, buffers, at.add(0, tail, 0), at.add(0, middle, 0), Light.PIXEL, solid, strength * 0.45F, false);
                Light.bar(poseStack, buffers, at.add(step, middle, 0), at.add(step, head, 0), Light.PIXEL * 1.5F, solid, strength * 0.8F, false);
            }
        }
    }

    /** Somewhere in a block, on its grid. */
    private static double pixels(RandomSource random) {
        return (random.nextInt(13) - 6) / 16.0;
    }
}

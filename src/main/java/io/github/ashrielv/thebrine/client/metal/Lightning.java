package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * The lightning of the electrum ones: what they shoot, what ties their rods together, and what is left of them for a moment when they are
 * suddenly somewhere else. All of it looks the same. How it wanders and where it branches comes from the robots of Kismet by Scouter456 and
 * Crydigo, see licenses/kismet.txt.
 */
public final class Lightning {
    /** How thick it is where it starts, in blocks. */
    static final float WIDTH = 0.055F;
    private static final float STEPS_PER_BLOCK = 2.6F, UNEVEN = 0.15F, SPREAD = 0.1F, WILD = 0.45F, BRANCHES = 0.16F, GOES_ON = 0.7F;
    private static final int PIXELS = 32;

    /** A straight bit of it, and how far along the way that begins, from 0 to 1. */
    private record Bit(Vec3 from, Vec3 to, float at, float width) {
    }

    private record Tip(Vec3 at, Vec3 off, float along, boolean branch) {
    }

    /** What is left of the glow while nobody can tell yet whether there is water behind it. */
    private static final float DIM = 0.35F;
    private static final Later LATER = new Later();

    /**
     * Water would paint over whatever is in front of it. So all of this comes once before it, for what is below the surface, or behind something else that one can
     * see through, and once more after it. What is hidden then stays as it is.
     */
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) LATER.open(true);
        else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) LATER.paint();
    }

    private Lightning() {
    }

    /** A seed that changes every few ticks, so that it crackles. */
    static long flicker(int id, float age) {
        return id * 7919L + (long) (age / 2.5F);
    }

    /** The whole of it. */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, long seed, float width, float strength) {
        draw(poseStack, buffers, from, to, seed, width, strength, 0, 1, Vec3.ZERO);
    }

    /** One that never strays into this direction, since there is something that would hide it. */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, long seed, float width, float strength, Vec3 away) {
        draw(poseStack, buffers, from, to, seed, width, strength, 0, 1, away);
    }

    /**
     * @param start how much of its beginning is already gone, from 0 to 1
     * @param end   how far it has got
     */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, long seed, float width, float strength, float start, float end, Vec3 away) {
        draw(poseStack, buffers, from, to, seed, width, strength, start, end, away, Metal.ELECTRUM.flame, Metal.ELECTRUM.core);
    }

    /** The same in other colors. */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, long seed, float width, float strength, float start, float end, Vec3 away, int color, int core) {
        if (strength <= 0.01F || end <= start) return;
        List<Bit> bits = wander(RandomSource.create(seed * 0x9E3779B97F4A7C15L), to.subtract(from), width, away);
        if (LATER.isOpen()) {
            draw(poseStack, buffers, from, bits, strength, DIM, start, end, color, core);
            LATER.add(poseStack, buffers, (pose, late) -> draw(pose, late, from, bits, strength, 1, start, end, color, core));
        } else draw(poseStack, buffers, from, bits, strength, 1, start, end, color, core);
    }

    private static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, List<Bit> bits, float strength, float glow, float start, float end, int color, int core) {
        for (int layer = 0; layer < 2; layer++) {
            for (Bit bit : bits) {
                if (bit.at < start || bit.at >= end) continue;
                if (layer == 0) Light.bar(poseStack, buffers, from.add(bit.from), from.add(bit.to), bit.width * 2.4F, color, 0.34F * strength * glow, true);
                else Light.bar(poseStack, buffers, from.add(bit.from), from.add(bit.to), bit.width, Light.mix(color, core, 0.55F + 0.45F * strength), Math.min(1, strength * 1.2F), false);
            }
        }
    }

    private static List<Bit> wander(RandomSource random, Vec3 end, float width, Vec3 away) {
        List<Bit> bits = new ArrayList<>();
        float length = Light.length(end);
        if (length < 0.02F) return bits;
        int steps = Math.max(3, Math.round(length * STEPS_PER_BLOCK));
        Queue<Tip> tips = new ArrayDeque<>();
        tips.add(new Tip(Vec3.ZERO, Vec3.ZERO, 0, false));
        while (!tips.isEmpty()) {
            Tip tip = tips.poll();
            float along = tip.along + (1 - UNEVEN + random.nextFloat() * UNEVEN * 2) / steps;
            boolean last = along >= 1;
            Vec3 off = tip.off, next = end;
            if (!last) {
                float bulge = Mth.sin(Mth.PI * along);
                Vec3 aside = end.cross(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5)).normalize();
                // Short ones are as jagged as long ones, and those do not wander off too far.
                Vec3 drift = aside.scale(SPREAD * bulge * Math.min(0.6F + length * 0.35F, 3) * random.nextGaussian() * WILD);
                if (along > 0.5F) drift = drift.add(off.scale(bulge - 1));
                off = off.add(drift);
                off = off.subtract(away.scale(2 * Math.max(0, off.dot(away))));
                next = pixel(end.scale(along).add(off));
            }
            bits.add(new Bit(tip.at, next, tip.along, width * (1 - along * 0.35F) * (tip.branch ? 0.6F : 1)));
            // Those that branch off end somewhere in the air.
            if (last) {
                if (tip.branch) continue;
                break;
            }
            if (!tip.branch || random.nextFloat() < GOES_ON) tips.add(new Tip(next, tip.branch ? off.scale(1.25) : off, along, tip.branch));
            if (!tip.branch && random.nextFloat() < BRANCHES * (1.2F - along)) {
                Vec3 aside = end.cross(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5)).normalize().scale(Math.min(0.12 + length * 0.05, 0.45));
                tips.add(new Tip(next, off.add(aside), along, true));
            }
        }
        return bits;
    }

    /** Its corners sit on a grid, like everything else in this world. */
    private static Vec3 pixel(Vec3 at) {
        return new Vec3(Math.rint(at.x * PIXELS) / PIXELS, Math.rint(at.y * PIXELS) / PIXELS, Math.rint(at.z * PIXELS) / PIXELS);
    }
}

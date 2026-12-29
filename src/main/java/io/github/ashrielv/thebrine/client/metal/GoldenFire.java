package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.GoldTender;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** The tethers and the arms of the gold blaze: waves of small golden flames that run along a line. */
final class GoldenFire {
    private static final float PER_BLOCK = 9;

    private GoldenFire() {
    }

    /** One of the flames. */
    private record Lick(Vec3 at, float size, int color, float strength, int frame) {
    }

    static void render(GoldBlaze gold, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Entity other = gold.other();
        List<Lick> licks = new ArrayList<>();
        float tied = Ease.smooth(gold.tether(partialTick));
        if (tied > 0 && other != null) {
            tie(licks, poseStack, buffers, new Vec3(0, 0.42, 0), Extras.towards(gold, other, partialTick), tied, age);
        }
        for (int arm = 0; arm < GoldBlaze.MAX_ARMS; arm++) {
            float grown = Ease.smooth(gold.arm(arm, partialTick));
            if (grown > 0) arm(gold, other, arm, grown, partialTick, age, poseStack, buffers, licks);
        }
        burn(licks, poseStack, buffers);
    }

    /** The tethers of one in a pylon. The origin is the corner of the block. */
    static void render(GoldTender tender, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        List<Lick> licks = new ArrayList<>();
        for (int i = 0; i < GoldTender.TETHERS; i++) {
            float tied = Ease.smooth(tender.tied(i, partialTick));
            Vec3 end = tied <= 0 ? null : tender.end(i, partialTick);
            if (end == null) continue;
            Vec3 hand = PylonActs.hand(tender, i), way = end.subtract(hand).normalize();
            tie(licks, poseStack, buffers, hand.add(way.scale(0.2)), end, tied, age + i * 31);
        }
        burn(licks, poseStack, buffers);
    }

    /** @param tied how much of the way there is, from 0 to 1 */
    private static void tie(List<Lick> licks, PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float tied, float age) {
        Vec3 way = to.subtract(from);
        Vec3 side = way.cross(new Vec3(0, 1, 0)), across = side.lengthSqr() < 0.001 ? new Vec3(1, 0, 0) : side.normalize(), over = across.cross(way.normalize());
        float length = (float) way.length();
        // Two waves in opposite phase whose plane slowly turns, the second one only a shimmer.
        for (int strand = 0; strand < 2; strand++) {
            float phase = strand * Mth.PI, plane = age * 0.045F;
            Vec3 swing = across.scale(Mth.cos(plane)).add(over.scale(Mth.sin(plane)));
            stream(licks, share -> from.add(way.scale(share)).add(swing.scale(Mth.sin(share * length * 2.1F - age * 0.32F + phase) * 0.34 * Mth.sin(share * Mth.PI))),
                    length, tied, age, strand == 0 ? 1 : 0.45F);
        }
        // Beads of light run down to the friend.
        for (int i = 0; i < 3; i++) {
            float share = (age * 0.035F + i / 3F) % 1;
            if (share > tied) continue;
            Vec3 swing = across.scale(Mth.cos(age * 0.045F)).add(over.scale(Mth.sin(age * 0.045F)));
            Vec3 at = from.add(way.scale(share)).add(swing.scale(Mth.sin(share * length * 2.1F - age * 0.32F) * 0.34 * Mth.sin(share * Mth.PI)));
            Light.flare(poseStack, buffers, at, 0.32F * Mth.sin(share * Mth.PI), Metal.GOLD.flame, 0xFFFFE8, age + i * 9);
        }
        Light.glow(poseStack, buffers, to, 1.3F * tied, Metal.GOLD.flame, 0.35F + 0.1F * Mth.sin(age * 0.4F));
    }

    private static void burn(List<Lick> licks, PoseStack poseStack, MultiBufferSource buffers) {
        // First all the glows and then the flames by their pictures, so that the graphics card gets them in a few large helpings.
        for (Lick lick : licks) Light.glow(poseStack, buffers, lick.at, lick.size * 1.7F, Metal.GOLD.flame, 0.4F * lick.strength);
        licks.sort(Comparator.comparingInt(Lick::frame));
        for (Lick lick : licks) Light.flame(poseStack, buffers, lick.at.add(0, lick.size * 0.15, 0), lick.size, lick.color, lick.frame, lick.strength);
    }

    private static void arm(GoldBlaze gold, @Nullable Entity other, int arm, float grown, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers,
                            List<Lick> licks) {
        float reach = other == null ? 0 : gold.reach(arm, partialTick), body = Mth.rotLerp(partialTick, gold.yBodyRotO, gold.yBodyRot) * Mth.DEG_TO_RAD, angle = BlazeMotions.shoulder(arm);
        // Out of the model into the world.
        float x = Mth.cos(angle), z = Mth.sin(angle), sin = Mth.sin(body), cos = Mth.cos(body);
        Vec3 outwards = new Vec3(x * cos + z * sin, 0, x * sin - z * cos), along = new Vec3(-outwards.z, 0, outwards.x);
        Vec3 from = outwards.scale(0.62 - reach * 0.15).add(0, 0.6 - reach * 0.2, 0);
        Vec3 target = other == null ? from : Extras.towards(gold, other, partialTick);
        float beat = age * 0.17F + arm * 1.7F;
        // While it waits it hangs in a loose curve and curls up at the end, like a tentacle.
        Function<Float, Vec3> loose = share -> from.add(outwards.scale(Mth.sin(share * 2.6F) * 0.75 + Mth.sin(beat) * 0.12 * share)).add(0, -share * 1.35 + share * share * 0.35, 0)
                .add(along.scale(Mth.sin(share * 5 - beat * 1.4F) * 0.24 * share));
        // It strikes in an arch from the outside, straight at the end.
        Vec3 way = target.subtract(from), bow = outwards.scale(0.9 * (1 - reach) + 0.15);
        Function<Float, Vec3> taut = share -> from.add(way.scale(share)).add(bow.scale(Mth.sin(share * Mth.PI)))
                .add(along.scale(Mth.sin(share * 9 - age * 0.9F) * 0.16 * Mth.sin(share * Mth.PI)));
        float length = Mth.lerp(reach, 1.9F, (float) way.length());
        stream(licks, share -> loose.apply(share).lerp(taut.apply(share), reach), length, grown, age + arm * 7, 1);
        Vec3 tip = loose.apply(grown).lerp(taut.apply(grown), reach);
        Light.glow(poseStack, buffers, tip, 0.45F + reach * 0.9F, Metal.GOLD.core, 0.5F + reach * 0.5F);
        if (reach > 0.85F) Light.flare(poseStack, buffers, tip, (reach - 0.85F) * 5, Metal.GOLD.flame, 0xFFFFE8, age);
    }

    /** Flames along a path, thick at its beginning and thin at its end, that flow towards that end. */
    private static void stream(List<Lick> licks, Function<Float, Vec3> path, float length, float shown, float age, float strength) {
        int count = Math.max(6, (int) (length * PER_BLOCK));
        float flow = age * 0.22F % 1;
        for (int i = 0; i < count; i++) {
            float share = (i + flow) / count;
            if (share > shown) continue;
            Vec3 at = path.apply(share);
            // Each flame keeps its looks while it flows.
            int seed = i - (int) (age * 0.22F);
            float wild = Mth.positiveModulo(Mth.sin(seed * 12.9898F) * 43.758F, 1);
            float size = (0.3F - share * 0.1F) * (0.75F + wild * 0.5F) * strength;
            licks.add(new Lick(at, size, Light.mix(Metal.GOLD.flame, Metal.GOLD.core, wild), strength, Light.flameFrame(age * 0.09F + wild)));
        }
    }
}

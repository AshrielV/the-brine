package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Aura;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.ChimeAura;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.SoulAura;
import io.github.ashrielv.thebrine.metal.TinCry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What fills the air in front of a prism: glows that one can step into, and shrieks. */
final class PrismFields {
    private static final int RODS = 4;
    private static final int SOUL = 0x2FC6D8, SOUL_CORE = 0xC4FBFF;

    private PrismFields() {
    }

    // Glows

    /** The rods open like a crown. */
    static void aura(Aura aura, PylonActs.Scene now) {
        float shown = Ease.smooth(aura.shown(now.partialTick()));
        if (shown <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i), age = now.age();
            Pose.Part rod = now.pose().rod(i);
            rod.move(Mth.cos(around) * shown, -shown * (13 + Mth.sin(age * 0.13F + i * Mth.HALF_PI) * 0.8F), Mth.sin(around) * shown).lean(around, shown * 0.42F);
            // Those of brass tremble like the prongs of a tuning fork.
            if (aura instanceof ChimeAura) rod.move(Mth.sin(age * 4.7F + i * 2) * 0.22F * shown, 0, Mth.cos(age * 4.7F + i * 2) * 0.22F * shown);
            rod.heat = shown * 0.35F;
        }
        now.pose().head().heat = shown * 0.3F;
    }

    static void aura(Aura aura, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(aura.shown(partialTick)), wide = Ease.smooth(aura.wide(partialTick));
        if (shown <= 0) return;
        float swell = aura.swell(partialTick);
        AABB small = Aura.box(Aura.SMALL, swell), large = Aura.box(Aura.LARGE, swell);
        double half = Mth.lerp(wide, small.getXsize(), large.getXsize()) / 2, low = small.minY + 0.04, high = low + Mth.lerp(wide, small.getYsize(), large.getYsize()) * shown;
        boolean soul = aura instanceof SoulAura, chime = aura instanceof ChimeAura;
        Metal metal = chime ? Metal.BRASS : Metal.GOLD;
        int color = soul ? SOUL : metal.flame, core = soul ? SOUL_CORE : metal.core;
        // It covers what is behind it, as adding to a bright sky would only turn it white.
        box(poseStack, buffers, new AABB(0.5 - half, low, 0.5 - half, 0.5 + half, high, 0.5 + half), Light.fadeAlpha(color, 0.4F * shown), Light.fadeAlpha(core, 0.1F * shown));
        if (soul) fire(poseStack, buffers, half, low, high, age, shown);
        else {
            int rings = 3 + (int) (wide * 2);
            for (int i = 0; i < rings; i++) {
                float rise = Mth.frac(age * (chime ? 0.009F : 0.014F) + i / (float) rings), strength = shown * Math.min(Math.min(rise * 6, (1 - rise) * 3), 1);
                // By whole pixels, like everything else.
                square(poseStack, buffers, Math.round(Mth.lerp(rise, low, high) * 16) / 16.0, half, color, core, strength * 0.75F);
            }
        }
        if (chime) shimmer(poseStack, buffers, half, low, high, age, shown);
        square(poseStack, buffers, low, half, color, core, shown);
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 1.6F * shown, color, 0.6F);
    }

    private static void box(PoseStack poseStack, MultiBufferSource buffers, AABB box, int low, int high) {
        PrismActs.box(poseStack, Light.solid(buffers), box, low, high);
    }

    static void square(PoseStack poseStack, MultiBufferSource buffers, double y, double half, int color, int core, float strength) {
        Vec3[] corners = {new Vec3(0.5 - half, y, 0.5 - half), new Vec3(0.5 + half, y, 0.5 - half), new Vec3(0.5 + half, y, 0.5 + half), new Vec3(0.5 - half, y, 0.5 + half)};
        for (int i = 0; i < 4; i++) {
            Light.bar(poseStack, buffers, corners[i], corners[(i + 1) % 4], 2 * Light.PIXEL, color, strength * 0.5F, false);
            Light.bar(poseStack, buffers, corners[i], corners[(i + 1) % 4], Light.PIXEL * 0.75F, core, strength * 0.9F, false);
        }
    }

    /** Tongues of soul fire along its sides, each as many pixels high as it likes, which change in steps. */
    private static void fire(PoseStack poseStack, MultiBufferSource buffers, double half, double low, double high, float age, float shown) {
        int columns = (int) Math.round(half * 2 * 8);
        double step = half * 2 / columns, tall = (high - low) * 0.75;
        for (int side = 0; side < 4; side++) for (int i = 0; i < columns; i++) {
            // A new height every other tick, not far from the last one.
            float wave = 0.5F + 0.25F * Mth.sin((int) (age * 0.5F) * 0.9F + i * 1.7F + side * 2.3F) + 0.25F * Mth.sin((int) (age * 0.5F) * 0.53F + i * 0.8F - side);
            double top = Math.round(tall * (0.25 + 0.75 * wave) * 16) / 16.0, along = -half + (i + 0.5) * step;
            Vec3 across = side % 2 == 0 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1), out = side % 2 == 0 ? new Vec3(0, 0, side == 0 ? half : -half) : new Vec3(side == 1 ? half : -half, 0, 0);
            Vec3 foot = new Vec3(0.5, low, 0.5).add(out).add(across.scale(along));
            for (int hot = 0; hot < 2; hot++) {
                double height = hot == 0 ? top : Math.round(top * 0.45 * 16) / 16.0;
                Vec3 middle = foot.add(0, height / 2, 0).subtract(out.scale(hot * 0.01));
                Light.tile(poseStack, buffers, middle, across.scale(step / 2), new Vec3(0, height / 2, 0), hot == 0 ? SOUL : SOUL_CORE, shown * (hot == 0 ? 0.55F : 0.6F));
            }
        }
    }

    /** Little stars that come and go. */
    private static void shimmer(PoseStack poseStack, MultiBufferSource buffers, double half, double low, double high, float age, float shown) {
        int count = (int) (6 + half * 8);
        for (int i = 0; i < count; i++) {
            float life = age / 22 + i * 0.37F, t = Mth.frac(life);
            RandomSource random = RandomSource.create((long) Math.floor(life) * 31L + i * 7919L);
            Vec3 at = new Vec3(0.5 + (random.nextDouble() * 2 - 1) * half, Mth.lerp(random.nextDouble(), low, high), 0.5 + (random.nextDouble() * 2 - 1) * half);
            float bright = Mth.sin(t * Mth.PI);
            Light.star(poseStack, buffers, at, 1 + Math.round(bright * 2), Metal.BRASS.flame, Metal.BRASS.core, bright * shown);
        }
    }

    // Constantan

    /** The rods lie in a square around the end of the nozzle, as if they held the wall by its edges, and get pushed back whenever something hits it. */
    static void bulwark(Bulwark bulwark, PylonActs.Scene now) {
        float shown = Ease.smooth(bulwark.shown(now.partialTick())), jolt = bulwark.shield().jolt(now.partialTick()), age = now.age();
        if (shown <= 0) return;
        jolt *= jolt;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI, x = Mth.cos(around), z = Mth.sin(around), out = 9.5F + Mth.sin(age * 0.1F) * 0.5F + jolt * 3;
            Pose.Part there = PylonActs.part().at(x * out, -46 + jolt * 4 + Mth.sin(age * 0.13F + i) * 0.4F, z * out).point(-z, 0, x), rod = now.pose().rod(i);
            rod.move(x * shown * (1 - shown) * 18, 0, z * shown * (1 - shown) * 18).mix(there, shown);
            rod.heat = Math.max(0.3F * shown, jolt);
        }
        now.pose().head().move(0, jolt * 1.5F, 0).heat = Math.max(0.25F * shown, jolt * 0.6F);
    }

    /** Four thin threads to the corners of the wall. */
    static void bulwark(Bulwark bulwark, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(bulwark.shown(partialTick));
        if (shown <= 0) return;
        int color = Metal.CONSTANTAN.flame, core = Metal.CONSTANTAN.core;
        PrismActs.fill(poseStack, buffers, color, core, shown * 0.45F, age);
        square(poseStack, buffers, 3.02, 0.62, color, core, shown);
        double half = bulwark.shield().half(partialTick), far = bulwark.shield().offset(partialTick).length() + half + 0.5;
        if (!bulwark.shield().stands(bulwark.pylon().mount().top())) return;
        for (int i = 0; i < 4; i++) {
            double x = i == 0 || i == 3 ? 1 : -1, z = i < 2 ? 1 : -1;
            Vec3 from = new Vec3(0.5 + x * 0.62, 3.02, 0.5 + z * 0.62), way = new Vec3(0.5 + x * half, far, 0.5 + z * half).subtract(from);
            // Bits of light that run up to it.
            for (int bit = 0; bit < 4; bit++) {
                float t = Mth.frac(age * 0.02F + bit / 4F + i * 0.13F), strength = shown * Mth.sin(t * Mth.PI) * 0.8F;
                Light.bar(poseStack, buffers, from.add(way.scale(t)), from.add(way.scale(Math.min(t + 0.06, 1))), Light.PIXEL, Light.mix(color, core, t), strength, false);
            }
        }
    }

    // Tin

    /** Everything about it trembles. */
    static void cry(TinCry cry, PylonActs.Scene now) {
        float shake = cry.shake(now.partialTick()), age = now.age();
        if (shake <= 0) return;
        now.pose().head().move(Mth.sin(age * 6.1F) * 0.5F * shake, -1.5F * shake, Mth.cos(age * 5.3F) * 0.5F * shake).heat = shake * 0.5F;
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i), out = shake * (2.2F + Mth.sin(age * 5.7F + i * 2) * 0.6F);
            now.pose().rod(i).move(Mth.cos(around) * out, -shake * 6, Mth.sin(around) * out).lean(around, shake * 0.75F);
        }
    }

    /** Rings that fly off and grow, each of them made of flat pieces that get larger with it. */
    static void cry(TinCry cry, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = cry.shown(partialTick);
        if (t < 0) return;
        double range = cry.range(), pace = range / 14;
        int color = Metal.TIN.flame, core = Metal.TIN.core, waves = 9;
        for (int wave = 0; wave < waves; wave++) {
            double far = (t - wave * 2.6F) * pace;
            if (far <= 0 || far >= range) continue;
            float strength = (float) (1 - far / range), radius = (float) (0.3 + far * TinCry.SPREAD), thick = (float) Math.min(0.06 + far * 0.012, 0.7);
            Vec3 middle = PrismPower.MUZZLE.add(0, far, 0);
            int pieces = 16 + (int) Math.min(radius * 2, 32);
            for (int i = 0; i < pieces; i++) {
                // Every other piece is a little further ahead, so that the ring looks torn.
                float a = Mth.TWO_PI * (i + (wave % 2) * 0.5F) / pieces, jag = (i % 2 == 0 ? 1 : -1) * thick * 0.6F;
                Vec3 out = new Vec3(Mth.cos(a), 0, Mth.sin(a)), along = new Vec3(-out.z, 0, out.x), at = middle.add(out.scale(radius)).add(0, jag, 0);
                double wide = Math.PI * radius / pieces * 0.92;
                Light.tile(poseStack, buffers, at, along.scale(wide), out.scale(thick * 0.5).add(0, thick * 0.8, 0), Light.mix(color, core, strength), strength * 0.75F);
            }
        }
        float mouth = cry.shake(partialTick);
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.2, 0), (1.6F + 0.2F * Mth.sin(age * 3)) * mouth, core, 0.6F * mouth);
    }
}

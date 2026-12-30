package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.EmberBeam;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.PlatinumDrill;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.UraniumCannon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What leaves a prism in a straight line: the light that digs, the shot of uranium, and the lightning and the dashes that take somebody along. */
final class PrismBeams {
    private static final int RODS = 4;
    /** In pixels from the ground of the pylon. */
    private static final float NOZZLE = 48;

    private PrismBeams() {
    }

    // Platinum

    /** The rods stand at the corners of the beam. */
    static void drill(PlatinumDrill drill, PylonActs.Scene now) {
        float shown = Ease.smooth(drill.shown(now.partialTick())), age = now.age();
        if (shown <= 0) return;
        float half = (float) (Math.sqrt(drill.lengths().length) * 8 + 2.5F);
        for (int i = 0; i < RODS; i++) {
            float x = i == 0 || i == 3 ? half : -half, z = i < 2 ? half : -half;
            Pose.Part there = PylonActs.part().at(x, -NOZZLE - 5 + Mth.sin(age * 0.2F + i * Mth.HALF_PI) * 0.8F, z);
            // Up over the prism first, and then out.
            Pose.Part rod = now.pose().rod(i);
            rod.move(0, -shown * (1 - shown) * 60, 0).mix(there, shown);
            rod.heat = 0.4F * shown;
        }
        Pose.Part head = now.pose().head();
        head.move(Mth.sin(age * 4.1F) * 0.15F * shown, 0, Mth.cos(age * 3.7F) * 0.15F * shown).heat = shown * 0.4F;
    }

    static void drill(PlatinumDrill drill, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(drill.shown(partialTick));
        float[] lengths = drill.lengths();
        int width = (int) Math.round(Math.sqrt(lengths.length));
        if (shown <= 0 || width == 0) return;
        int color = Metal.PLATINUM.flame, core = Metal.PLATINUM.core;
        double half = width / 2.0, ground = 3.02, open = Ease.part(shown, 0.5F, 1);
        Vec3 mouth = PrismPower.MUZZLE;
        // Out of the nozzle to the corners, where the rods are.
        for (int i = 0; i < 4; i++) {
            Vec3 corner = new Vec3(0.5 + (i == 0 || i == 3 ? half : -half) * shown, ground, 0.5 + (i < 2 ? half : -half) * shown);
            Light.bar(poseStack, buffers, mouth, corner, Light.PIXEL * 1.5F, color, 0.5F * shown, false);
            Light.bar(poseStack, buffers, mouth, corner, Light.PIXEL * 0.6F, core, shown, false);
        }
        PrismFields.square(poseStack, buffers, ground, half * shown, color, core, shown);
        Light.glow(poseStack, buffers, mouth.add(0, 0.1, 0), 1.4F * shown, core, 0.8F);
        if (open <= 0) return;
        VertexConsumer solid = Light.solid(buffers);
        PoseStack.Pose pose = poseStack.last();
        int low = Light.fadeAlpha(color, 0.3F * shown), high = Light.fadeAlpha(color, 0.16F * shown);
        for (int i = 0; i < lengths.length; i++) {
            int column = i % width, row = i / width;
            float length = (float) (lengths[i] * open);
            double x = 0.5 - half + column, z = 0.5 - half + row;
            // Only those sides of it that stand out from the parts next to it.
            wall(pose, solid, x, z, x + 1, z, at(lengths, width, column, row - 1) * open, length, ground, low, high);
            wall(pose, solid, x, z + 1, x + 1, z + 1, at(lengths, width, column, row + 1) * open, length, ground, low, high);
            wall(pose, solid, x, z, x, z + 1, at(lengths, width, column - 1, row) * open, length, ground, low, high);
            wall(pose, solid, x + 1, z, x + 1, z + 1, at(lengths, width, column + 1, row) * open, length, ground, low, high);
        }
        for (int i = 0; i < lengths.length; i++) {
            float length = (float) (lengths[i] * open), pulse = 0.55F + 0.45F * Mth.sin((int) (age * 0.7F) * 1.9F + i * 2.4F);
            Vec3 foot = new Vec3(1 - half + i % width, ground, 1 - half + i / width);
            // Where it digs, a patch that gets smaller and larger by whole pixels.
            double patch = Math.round((3 + 5 * pulse)) / 16.0;
            if (lengths[i] > 0.05F) Light.tile(poseStack, buffers, foot.add(0, length - 0.03, 0), new Vec3(patch, 0, 0), new Vec3(0, 0, patch), Light.mix(color, core, pulse), (0.35F + 0.5F * pulse) * shown);
            // Bright needles that run through it.
            float life = age / 9 + i * 0.618F, t = Mth.frac(life);
            RandomSource random = RandomSource.create((long) Math.floor(life) * 131L + i * 7919L);
            if (random.nextInt(3) != 0) continue;
            Vec3 at = foot.add(random.nextDouble() * 0.8 - 0.4, 0, random.nextDouble() * 0.8 - 0.4);
            float head = Math.min(t * 1.4F, 1) * length, tail = Math.max(t * 1.4F - 0.4F, 0) * length;
            if (head - tail > 0.05F) Light.bar(poseStack, buffers, at.add(0, tail, 0), at.add(0, head, 0), Light.PIXEL * (1 + random.nextInt(2)), core, 0.8F * shown, false);
        }
        // Squares that run ahead of it.
        double far = 0;
        for (float length : lengths) far = Math.max(far, length * open);
        for (double at = Mth.frac(age * 0.09F) * 4; at < far; at += 4) {
            float near = (float) Math.min(1, at / 2);
            PrismFields.square(poseStack, buffers, ground + Math.round(at * 16) / 16.0, half, color, core, shown * near * 0.55F);
        }
    }

    private static float at(float[] lengths, int width, int column, int row) {
        return column < 0 || row < 0 || column >= width || row >= width ? 0 : lengths[row * width + column];
    }

    private static void wall(PoseStack.Pose pose, VertexConsumer buffer, double x0, double z0, double x1, double z1, double from, double to, double ground, int low, int high) {
        if (to - from < 0.01) return;
        float a = (float) (ground + from), b = (float) (ground + to);
        int bottom = from > 0 ? high : low;
        buffer.addVertex(pose, (float) x0, a, (float) z0).setColor(bottom);
        buffer.addVertex(pose, (float) x1, a, (float) z1).setColor(bottom);
        buffer.addVertex(pose, (float) x1, b, (float) z1).setColor(high);
        buffer.addVertex(pose, (float) x0, b, (float) z0).setColor(high);
    }

    // Dawnstone

    /** The rods go round in front of the nozzle, two and two against each other, and glow. */
    static void ember(EmberBeam beam, PylonActs.Scene now) {
        float shown = Ease.smooth(beam.shown(now.partialTick())), flow = beam.flow(now.partialTick()), age = now.age(), out = beam.lengths().length > 1 ? 29 : 11;
        if (shown <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.HALF_PI + age * (0.06F + 0.05F * flow), x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part there = PylonActs.part().at(x * out, -NOZZLE - 6 + Mth.sin(age * 0.15F + i * Mth.PI) * 1.5F, z * out).lean(around, -0.35F), rod = now.pose().rod(i);
            rod.move(0, -shown * (1 - shown) * 50, 0).mix(there, shown);
            rod.heat = (0.45F + 0.4F * flow + 0.1F * Mth.sin(age * 0.7F + i)) * shown;
        }
        Pose.Part head = now.pose().head();
        head.move(Mth.sin(age * 4.7F) * 0.2F * shown, 0, Mth.cos(age * 4.1F) * 0.2F * shown).heat = (0.4F + 0.3F * flow) * shown;
    }

    /** From 0 to 1, always the same for the same number. */
    private static float dice(int number) {
        return Mth.frac(Mth.sin(number * 12.9898F) * 43758.547F);
    }

    /** Light on light, like the shot of a beam cannon that never ends. */
    static void ember(EmberBeam beam, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(beam.shown(partialTick)), flow = beam.flow(partialTick);
        float[] lengths = beam.lengths();
        if (shown <= 0 || lengths.length == 0) return;
        int width = (int) Math.round(Math.sqrt(lengths.length));
        boolean wide = width > 1;
        int color = Metal.DAWNSTONE.flame, core = Metal.DAWNSTONE.core;
        double ground = 3.02, half = width / 2.0;
        PrismActs.fill(poseStack, buffers, color, core, shown * (0.6F + 0.3F * flow), age);
        float longest = lengths[lengths.length / 2] * shown;
        Vec3 mouth = PrismPower.MUZZLE;
        Light.glow(poseStack, buffers, mouth.add(0, 0.1, 0), (wide ? 4.5F : 2) * shown, color, 0.9F);
        if (wide) {
            VertexConsumer solid = Light.solid(buffers);
            PoseStack.Pose pose = poseStack.last();
            int low = Light.fadeAlpha(core, 0.42F * shown), high = Light.fadeAlpha(color, 0.3F * shown);
            for (int i = 0; i < lengths.length; i++) {
                int column = i % width, row = i / width;
                float length = lengths[i] * shown;
                double x = 0.5 - half + column, z = 0.5 - half + row;
                wall(pose, solid, x, z, x + 1, z, at(lengths, width, column, row - 1) * shown, length, ground, low, high);
                wall(pose, solid, x, z + 1, x + 1, z + 1, at(lengths, width, column, row + 1) * shown, length, ground, low, high);
                wall(pose, solid, x, z, x, z + 1, at(lengths, width, column - 1, row) * shown, length, ground, low, high);
                wall(pose, solid, x + 1, z, x + 1, z + 1, at(lengths, width, column + 1, row) * shown, length, ground, low, high);
                float pulse = 0.6F + 0.4F * Mth.sin((int) (age * 0.8F) * 2.3F + i * 1.9F);
                double patch = Math.round(4 + 4 * pulse) / 16.0;
                Light.tile(poseStack, buffers, new Vec3(x + 0.5, ground + length - 0.03, z + 0.5), new Vec3(patch, 0, 0), new Vec3(0, 0, patch), Light.mix(color, core, pulse), 0.75F * shown);
            }
            PrismFields.square(poseStack, buffers, ground, half * shown, color, core, shown);
        }
        // A bright core with ragged edges, in pieces that run along it.
        float thick = wide ? 1.1F : 0.34F, step = wide ? 1 : 0.5F;
        Light.bar(poseStack, buffers, mouth, mouth.add(0, longest, 0), thick, color, 0.55F * shown, false);
        Light.bar(poseStack, buffers, mouth, mouth.add(0, longest, 0), thick * 0.5F, core, 0.95F * shown, false);
        for (float at = Mth.frac(age * 0.35F) * step; at < longest; at += step) {
            float shake = dice(Math.round(at / step - age * 0.35F)) - 0.5F, size = (wide ? 3.4F : 1.15F) * (0.8F + 0.4F * Math.abs(shake) + 0.25F * flow);
            Light.glow(poseStack, buffers, mouth.add(shake * thick * 0.6, at, -shake * thick * 0.4), size, color, 0.34F * shown);
        }
        // What it carries: rings of ember on their way out.
        if (flow > 0.05F) for (float at = Mth.frac(age * 0.06F) * 3; at < longest; at += 3) {
            float near = Math.min(1, Math.min(at, longest - at));
            PrismFields.square(poseStack, buffers, ground + Math.round(at * 16) / 16.0, wide ? half + 0.12 : 0.36, core, 0xFFFFFF, near * flow * shown * 0.9F);
        }
        Light.glow(poseStack, buffers, mouth.add(0, longest, 0), (wide ? 5.5F : 2.4F) * shown * (0.9F + 0.1F * Mth.sin(age * 1.9F)), color, 0.9F);
        Light.glow(poseStack, buffers, mouth.add(0, longest, 0), (wide ? 2.6F : 1.1F) * shown, core, 0.9F);
    }

    // Uranium

    /** The rods come closer and tremble the more it has gathered, and get thrown out by the shot. */
    static void cannon(UraniumCannon cannon, PylonActs.Scene now) {
        float glow = cannon.glow(now.partialTick()), leak = cannon.leak(now.partialTick()), since = cannon.sinceShot(now.partialTick()), kick = since > 30 ? 0 : Ease.hit(since, 0, 18), age = now.age(), shake = glow * glow * 0.45F + leak * 0.2F;
        Pose.Part head = now.pose().head();
        head.move(Mth.sin(age * 5.3F) * shake, Mth.sin(age * 6.1F) * shake * 0.5F + kick * 3, Mth.cos(age * 4.7F) * shake);
        head.heat = Math.max(glow * 0.9F, Math.max(leak * 0.5F, kick));
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i), x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part rod = now.pose().rod(i);
            // The glass is in between, so they can only get that close.
            rod.move(x * (kick * 7 - glow * 1.6F) + Mth.sin(age * 4.3F + i * 2) * shake, kick * 3 - glow * 2, z * (kick * 7 - glow * 1.6F) + Mth.cos(age * 3.9F + i * 3) * shake);
            rod.lean(around, kick * 0.8F - glow * 0.12F);
            rod.heat = Math.max(glow * 0.8F, Math.max(leak * 0.5F, kick));
        }
    }

    static void cannon(UraniumCannon cannon, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float glow = cannon.glow(partialTick), leak = cannon.leak(partialTick), since = cannon.sinceShot(partialTick), flash = since > 14 ? 0 : 1 - since / 14;
        int color = Metal.URANIUM.flame, core = Metal.URANIUM.core;
        PrismActs.fill(poseStack, buffers, color, core, Math.max(glow, leak * (0.45F + 0.1F * Mth.sin(age * 0.8F))), age);
        if (glow > 0.02F) {
            Light.glow(poseStack, buffers, PrismPower.CHAMBER, (1.5F + 3.5F * glow) * (1 + 0.06F * Mth.sin(age * 0.9F)), color, glow * 0.75F);
            Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 0.4F + 1.2F * glow, core, glow * 0.8F);
            // Rings that run up to the nozzle, more and more of them.
            for (int i = 0; i < 3; i++) {
                float t = Mth.frac(age * (0.02F + 0.03F * glow) + i / 3F);
                Light.pixelRing(poseStack, buffers, new Vec3(0.5, 1.2 + t * 1.8, 0.5), 0.72F - t * 0.35F, 0.8F, color, core, glow * Mth.sin(t * Mth.PI));
            }
        }
        // It gets out everywhere.
        for (int i = 0; leak > 0.02F && i < 3; i++) {
            float t = Mth.frac(age * 0.035F + i / 3F), size = 0.8F + t * 4;
            Light.glow(poseStack, buffers, PrismPower.CHAMBER, size * 2, color, leak * (1 - t) * 0.5F);
            Light.pixelRing(poseStack, buffers, PrismPower.CHAMBER, size * 0.8F, 1, color, core, leak * (1 - t) * 0.8F);
        }
        if (flash > 0) Light.flare(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.15, 0), 2.6F * flash, color, core, age);
    }

    // Electrum

    /** The rods hold the place in front of the nozzle at its lower corners. */
    static void gate(ElectrumGate gate, PylonActs.Scene now) {
        float shown = Ease.smooth(gate.shown(now.partialTick())), since = gate.sinceShot(now.partialTick()), jolt = since > 30 ? 0 : Ease.hit(since, 0, 20), age = now.age();
        if (shown <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float x = i == 0 || i == 3 ? 24 : -24, z = i < 2 ? 24 : -24, around = (float) Mth.atan2(z, x);
            Pose.Part there = PylonActs.part().at(x, -NOZZLE - 3 - jolt * 6 + Mth.sin(age * 0.17F + i * 1.7F) * 0.7F, z).lean(around, 0.3F + jolt * 0.6F);
            Pose.Part rod = now.pose().rod(i);
            rod.move(0, -shown * (1 - shown) * 60, 0).mix(there, shown);
            rod.heat = Math.max(0.25F * shown, jolt);
        }
        now.pose().head().move(0, jolt * 2, 0).heat = Math.max(0.2F, jolt);
    }

    static void gate(ElectrumGate gate, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(gate.shown(partialTick)), ready = gate.ready(partialTick), since = gate.sinceShot(partialTick), flash = since > 10 ? 0 : 1 - since / 10;
        if (shown <= 0) return;
        int color = Metal.ELECTRUM.flame, core = Metal.ELECTRUM.core;
        AABB box = ElectrumGate.GATE;
        PrismActs.fill(poseStack, buffers, color, core, shown * ready * 0.55F, age);
        // Sparks from one corner to another, or right through it. While it recovers there are only a few.
        for (int i = 0; i < 5; i++) {
            float life = age / 7 + i * 0.41F, t = Mth.frac(life);
            RandomSource random = RandomSource.create((long) Math.floor(life) * 7919L + i * 104729L);
            if (random.nextFloat() > 0.12F + 0.4F * ready * ready || t > 0.7F) continue;
            Vec3 from = edge(box, random), to = edge(box, random);
            if (from.distanceToSqr(to) < 1) continue;
            Lightning.draw(poseStack, buffers, from, to, random.nextLong() >> 8 ^ (long) (t * 3), Lightning.WIDTH * 0.7F, shown * (1 - t));
        }
        // How much of its base is lit up tells how far it is.
        double half = box.getXsize() / 2;
        PrismFields.square(poseStack, buffers, box.minY + 0.03, half * (0.25 + 0.75 * ready), color, core, shown * (0.35F + 0.4F * ready));
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 0.5F + 0.7F * ready, color, shown * 0.8F);
        if (flash <= 0) return;
        Light.glow(poseStack, buffers, box.getCenter(), 6 * flash, core, flash);
        PrismActs.box(poseStack, Light.bright(buffers), box, Light.fadeAlpha(color, 0.5F * flash), Light.fadeAlpha(core, 0.3F * flash));
    }

    private static Vec3 edge(AABB box, RandomSource random) {
        double[] at = {random.nextDouble(), random.nextDouble(), random.nextDouble()};
        int free = random.nextInt(3);
        for (int i = 0; i < 3; i++) if (i != free) at[i] = random.nextBoolean() ? 1 : 0;
        return new Vec3(Mth.lerp(at[0], box.minX, box.maxX), Mth.lerp(at[1], box.minY, box.maxY), Mth.lerp(at[2], box.minZ, box.maxZ));
    }

    // Mithril

    /** They rise until they all point the way that it will go. */
    static void dash(MithrilDash dash, PylonActs.Scene now) {
        float ready = dash.ready(now.partialTick()), since = dash.sinceDash(now.partialTick()), jolt = since > 30 ? 0 : Ease.hit(since, 0, 16), up = Ease.smooth(ready), age = now.age();
        for (int i = 0; i < RODS; i++) {
            float around = now.around(i), x = Mth.cos(around), z = Mth.sin(around);
            now.pose().rod(i).move(-x * up * 1.5F + x * jolt * 5, -up * 19 + jolt * 10 + Mth.sin(age * 0.15F + i * 1.6F) * 0.5F, -z * up * 1.5F + z * jolt * 5).lean(around, jolt * 0.9F).heat = Math.max(up * 0.3F, jolt);
        }
        now.pose().head().move(0, jolt * 2.5F, 0).heat = Math.max(up * 0.2F, jolt);
    }

    static void dash(MithrilDash dash, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float ready = dash.ready(partialTick), since = dash.sinceDash(partialTick), flash = since > 12 ? 0 : 1 - since / 12;
        int color = Metal.MITHRIL.flame, core = Metal.MITHRIL.core;
        PrismActs.fill(poseStack, buffers, color, core, 0.15F + ready * 0.4F, age);
        // Arrows of light in front of it, as soon as it can go.
        float go = Ease.part(ready, 0.92F, 1);
        for (int i = 0; go > 0 && i < 3; i++) {
            float t = Mth.frac(age * 0.045F + i / 3F), strength = go * Mth.sin(t * Mth.PI);
            double y = 3.1 + Math.round(t * 16) / 16.0;
            for (int side = 0; side < 4; side++) {
                Vec3 out = side == 0 ? new Vec3(1, 0, 0) : side == 1 ? new Vec3(0, 0, 1) : side == 2 ? new Vec3(-1, 0, 0) : new Vec3(0, 0, -1), tip = new Vec3(0.5, y + 0.3, 0.5);
                Light.bar(poseStack, buffers, tip, tip.add(out.scale(0.3)).add(0, -0.3, 0), Light.PIXEL, Light.mix(color, core, strength), strength, false);
            }
        }
        Light.glow(poseStack, buffers, PrismPower.MUZZLE.add(0, 0.1, 0), 0.4F + 0.8F * ready + 2 * flash, color, 0.6F + 0.4F * flash);
    }
}

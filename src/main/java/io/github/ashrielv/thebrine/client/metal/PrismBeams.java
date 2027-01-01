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
import io.github.ashrielv.thebrine.metal.Aura;

/** What leaves a prism in a straight line: the light that digs, the shot of uranium, and the lightning and the dashes that take somebody along. */
final class PrismBeams {
    private static final int RODS = 4;
    /** In pixels from the ground of the pylon. */
    private static final float NOZZLE = 48;

    private PrismBeams() {
    }

    // Platinum

    /** The rods stand close around the beam, and jump back whenever a shock leaves. */
    static void drill(PlatinumDrill drill, PylonActs.Scene now) {
        float shown = Ease.smooth(drill.shown(now.partialTick())), age = now.age(), kick = Ease.hit(drill.charged(now.partialTick()) * PlatinumDrill.SHOCK, 0, 6) * shown, half = isWide(drill) ? 8.5F : 5.5F;
        if (shown <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float x = i == 0 || i == 3 ? half : -half, z = i < 2 ? half : -half;
            Pose.Part there = PylonActs.part().at(x * (1 + 0.15F * kick), -NOZZLE - 4 + kick * 3, z * (1 + 0.15F * kick));
            // Up over the prism first, and then down around the nozzle.
            Pose.Part rod = now.pose().rod(i);
            rod.move(0, -shown * (1 - shown) * 60, 0).mix(there, shown);
            rod.heat = (0.3F + 0.5F * kick) * shown;
        }
        Pose.Part head = now.pose().head();
        head.move(Mth.sin(age * 4.1F) * 0.15F * shown, kick, Mth.cos(age * 3.7F) * 0.15F * shown).heat = (0.3F + 0.4F * kick) * shown;
    }

    private static boolean isWide(PlatinumDrill drill) {
        return drill.isWide();
    }

    static void drill(PlatinumDrill drill, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float shown = Ease.smooth(drill.shown(partialTick));
        int color = Metal.PLATINUM.flame, core = Metal.PLATINUM.core;
        boolean wide = isWide(drill);
        double half = Math.round(Math.sqrt(drill.lengths().length)) / 2.0;
        float swell = drill.swell(partialTick);
        for (PlatinumDrill.Shock shock : drill.shocks()) shock(poseStack, buffers, drill, shock, drill.age(shock, partialTick), half, color, core);
        if (shown <= 0) return;
        Vec3 mouth = PrismPower.MUZZLE;
        float thick = Light.PIXEL * (wide ? 6 : 3) * swell * shown * (1 + 0.12F * Mth.sin(age * 2.3F)), reach = drill.reach() * Ease.part(shown, 0.4F, 1);
        if (reach > 0.05F) {
            Vec3 end = mouth.add(0, reach, 0);
            Light.bar(poseStack, buffers, mouth, end, thick, color, 0.45F * shown, false);
            Light.bar(poseStack, buffers, mouth, end, thick * 0.5F, core, shown, false);
            // What becomes the next shock runs down the beam, and is there when that begins.
            float charged = drill.charged(partialTick);
            double far = mouth.y + charged * reach;
            PrismFields.square(poseStack, buffers, far, thick * 0.5 + (wide ? 5 : 3) * Light.PIXEL, color, core, shown * Math.min(charged * 4, 1));
            Light.glow(poseStack, buffers, end, (wide ? 2.6F : 1.4F) * swell * shown * (0.4F + 0.6F * drill.share()), core, 0.55F);
        }
        Light.glow(poseStack, buffers, mouth.add(0, 0.1, 0), (wide ? 1.6F : 1.1F) * shown, core, 0.7F);
    }

    /** A cube of light that grows until it is as wide as the tunnel. Wherever it gets to the rock, that lights up. */
    private static void shock(PoseStack poseStack, MultiBufferSource buffers, PlatinumDrill drill, PlatinumDrill.Shock shock, float t, double half, int color, int core) {
        float grown = Ease.out(t, 0, 11), strength = 1 - Ease.smooth(t, 9, PlatinumDrill.LASTS);
        if (strength <= 0) return;
        // A bit smaller than the tunnel, so that it can be told apart from its walls.
        double size = Mth.lerp(grown, 0.1, half - 0.03), ground = PrismPower.MUZZLE.y, low = Math.max(ground + shock.depth() - size, ground + 0.02), high = ground + shock.depth() + size;
        cube(poseStack, buffers, new AABB(0.5 - size, low, 0.5 - size, 0.5 + size, high, 0.5 + size), color, core, strength);
        float[] lengths = drill.lengths();
        int width = (int) Math.round(Math.sqrt(lengths.length));
        for (int i = 0; i < lengths.length; i++) {
            if (lengths[i] < 0.05F) continue;
            double x = i % width - (width - 1) / 2.0, z = i / width - (width - 1) / 2.0, away = Math.max(Math.max(Math.abs(x), Math.abs(z)), Math.min(Math.abs(lengths[i] - shock.depth()), half));
            // Brightest right when the front comes by.
            float lit = (float) Math.clamp((size - away + 0.5) * 2, 0, 1) * (float) Math.clamp(1.25 - (size - away) * 0.45, 0.25, 1) * strength;
            if (lit > 0.02F) Light.tile(poseStack, buffers, new Vec3(0.5 + x, ground + lengths[i] - 0.025, 0.5 + z), new Vec3(0.5, 0, 0), new Vec3(0, 0, 0.5), Light.mix(color, core, lit), 0.5F * lit);
        }
    }

    /** Six panes with bright edges. */
    private static void cube(PoseStack poseStack, MultiBufferSource buffers, AABB box, int color, int core, float strength) {
        Vec3 middle = box.getCenter();
        double[] sizes = {box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2};
        Vec3[] axes = {new Vec3(sizes[0], 0, 0), new Vec3(0, sizes[1], 0), new Vec3(0, 0, sizes[2])};
        for (int i = 0; i < 3; i++) {
            Vec3 out = axes[i], across = axes[(i + 1) % 3], along = axes[(i + 2) % 3];
            for (int side = -1; side <= 1; side += 2) {
                Light.tile(poseStack, buffers, middle.add(out.scale(side)), across, along, color, 0.17F * strength);
                for (int other = -1; other <= 1; other += 2) {
                    Vec3 edge = middle.add(across.scale(side)).add(along.scale(other));
                    Light.bar(poseStack, buffers, edge.subtract(out), edge.add(out), Light.PIXEL * 2, color, 0.5F * strength, false);
                    Light.bar(poseStack, buffers, edge.subtract(out), edge.add(out), Light.PIXEL * 0.8F, core, 0.95F * strength, false);
                }
            }
        }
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
        float swell = beam.swell(partialTick), thick = (wide ? 1.1F : 0.34F) * swell, step = (wide ? 1 : 0.5F) * swell;
        Light.bar(poseStack, buffers, mouth, mouth.add(0, longest, 0), thick, color, 0.55F * shown, false);
        Light.bar(poseStack, buffers, mouth, mouth.add(0, longest, 0), thick * 0.5F, core, 0.95F * shown, false);
        for (float at = Mth.frac(age * 0.35F) * step; at < longest; at += step) {
            float shake = dice(Math.round(at / step - age * 0.35F)) - 0.5F, size = (wide ? 3.4F : 1.15F) * swell * (0.8F + 0.4F * Math.abs(shake) + 0.25F * flow);
            Light.glow(poseStack, buffers, mouth.add(shake * thick * 0.6, at, -shake * thick * 0.4), size, color, 0.34F * shown);
        }
        // What it carries: rings of ember on their way out.
        if (flow > 0.05F) for (float at = Mth.frac(age * 0.06F) * 3; at < longest; at += 3) {
            float near = Math.min(1, Math.min(at, longest - at));
            PrismFields.square(poseStack, buffers, ground + Math.round(at * 16) / 16.0, wide ? half + 0.12 : 0.36 * swell, core, 0xFFFFFF, near * flow * shown * 0.9F);
        }
        Light.glow(poseStack, buffers, mouth.add(0, longest, 0), (wide ? 5.5F : 2.4F) * swell * shown * (0.9F + 0.1F * Mth.sin(age * 1.9F)), color, 0.9F);
        Light.glow(poseStack, buffers, mouth.add(0, longest, 0), (wide ? 2.6F : 1.1F) * swell * shown, core, 0.9F);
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
        AABB box = Aura.box(ElectrumGate.GATE, gate.swell(partialTick));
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
        float fueled = dash.fueled(partialTick), done = Ease.hit(dash.sinceReady(partialTick), 0, 14);
        dial(ready, 1 - fueled, done, age, poseStack, buffers);
        coil(ready, fueled, done, age, poseStack, buffers);
        if (done > 0) Light.pixelRing(poseStack, buffers, new Vec3(0.5, DIAL_HEIGHT, 0.5), DIAL + (1 - done) * (0.6F + 0.8F * fueled), 1.3F, color, core, done);
    }

    /** How many marks there are around the nozzle, how far away from its axis, and how high. */
    private static final int MARKS = 16;
    private static final float DIAL = 0.74F;
    private static final double DIAL_HEIGHT = 2.84;

    /** Without fuel: marks around the nozzle like those of a clock, which light up one after the other. */
    private static void dial(float ready, float strength, float done, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (strength <= 0.02F) return;
        int color = Metal.MITHRIL.flame, core = Metal.MITHRIL.core;
        for (int i = 0; i < MARKS; i++) {
            float around = Mth.TWO_PI * i / MARKS, lit = Mth.clamp(ready * MARKS - i, 0, 1), jump = lit >= 1 ? 0 : Mth.sin(lit * Mth.PI), wave = ready < 1 ? 0 : Math.max(Mth.sin(age * 0.12F - around), 0);
            Vec3 out = new Vec3(Mth.cos(around), 0, Mth.sin(around)), across = new Vec3(-out.z, 0, out.x);
            Vec3 at = new Vec3(0.5, DIAL_HEIGHT + (jump * 1.5 + wave) * Light.PIXEL, 0.5).add(out.scale(DIAL + done * 0.12));
            // Every fourth one is longer.
            double high = (i % 4 == 0 ? 2 : 1.25) * Light.PIXEL * (0.8 + 0.2 * lit);
            Light.tile(poseStack, buffers, at, across.scale(Light.PIXEL), new Vec3(0, high, 0), Light.mix(Light.mix(0x2A3A44, color, lit), core, Math.max(jump, done)), strength * (0.35F + 0.6F * lit));
            if (lit > 0) Light.shine(poseStack, buffers, at.add(out.scale(0.01)), across.scale(Light.PIXEL * 1.7), new Vec3(0, high + Light.PIXEL * 0.7, 0), color, strength * lit * (0.22F + 0.3F * done + 0.2F * wave));
        }
    }

    /** How far apart the bits of the coil are, how often it goes round, and where it begins and ends. */
    private static final int BITS = 40;
    /** What the light of mithril fades to where it is weak, so that one can tell its waves apart. */
    private static final int DEEP = 0x4FA37A;
    private static final float TURNS = 1.75F;
    private static final double COIL_LOW = 1.05, COIL_HIGH = 3.05;

    /** With fuel: two strands that wind up along the whole prism, between two rings that turn against each other. As soon as they are at the top, they stream on and on. */
    private static void coil(float ready, float strength, float done, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (strength <= 0.02F) return;
        int color = Metal.MITHRIL.flame, core = Metal.MITHRIL.core, deep = DEEP;
        float turn = age * (0.05F + 0.13F * ready), stream = ready < 1 ? 0 : Mth.frac(age * 0.35F);
        for (int strand = 0; strand < 2; strand++) {
            for (int i = 0; i < BITS; i++) {
                float t = (i + stream) / BITS, tip = Mth.clamp(1 - (ready - t) * 6, 0, 1);
                if (t > ready) break;
                float around = strand * Mth.PI + t * TURNS * Mth.TWO_PI - turn, wide = DIAL + 0.05F * done;
                Vec3 at = new Vec3(0.5 + Mth.cos(around) * wide, Mth.lerp(t, COIL_LOW, COIL_HIGH), 0.5 + Mth.sin(around) * wide), across = new Vec3(-Mth.sin(around), 0, Mth.cos(around));
                // Waves of light run up along them.
                float bright = Math.max(ready < 1 ? tip : 0, 0.5F + 0.5F * Mth.sin((t * 5 - age * 0.09F) * Mth.TWO_PI));
                double half = Light.PIXEL * (0.6 + 0.35 * bright);
                Light.tile(poseStack, buffers, at, across.scale(half), new Vec3(0, half, 0), bright < 0.5F ? Light.mix(deep, color, bright * 2) : Light.mix(color, core, bright * 2 - 1), strength * 0.95F);
                Light.shine(poseStack, buffers, at, across.scale(half * 1.9), new Vec3(0, half * 1.9, 0), deep, strength * (0.12F + 0.2F * bright));
            }
            if (ready < 1) {
                float around = strand * Mth.PI + ready * TURNS * Mth.TWO_PI - turn;
                Light.star(poseStack, buffers, new Vec3(0.5 + Mth.cos(around) * DIAL, Mth.lerp(ready, COIL_LOW, COIL_HIGH), 0.5 + Mth.sin(around) * DIAL), 2, color, core, strength);
            }
            hoop(strand == 0 ? COIL_LOW : COIL_HIGH, strand == 0 ? turn : -turn, strand == 0 ? 1 : Ease.smooth(ready, 0.85F, 1), strength, done, poseStack, buffers);
        }
    }

    /** A ring with gaps, so that one can see it turn. */
    private static void hoop(double y, float turn, float there, float strength, float done, PoseStack poseStack, MultiBufferSource buffers) {
        if (there <= 0) return;
        for (int i = 0; i < MARKS * 2; i++) {
            if (i % 8 > 4) continue;
            float around = Mth.TWO_PI * i / (MARKS * 2) + turn * 1.6F, wide = DIAL + 0.08F + done * 0.12F;
            Vec3 at = new Vec3(0.5 + Mth.cos(around) * wide, y, 0.5 + Mth.sin(around) * wide), across = new Vec3(-Mth.sin(around), 0, Mth.cos(around));
            Light.tile(poseStack, buffers, at, across.scale(Light.PIXEL * 1.3), new Vec3(0, Light.PIXEL * 0.6, 0), i % 8 == 4 ? Metal.MITHRIL.core : Light.mix(Light.mix(DEEP, Metal.MITHRIL.flame, i % 8 / 4F), Metal.MITHRIL.core, done), strength * there * 0.95F);
            Light.shine(poseStack, buffers, at, across.scale(Light.PIXEL * 1.6), new Vec3(0, Light.PIXEL * 1.5, 0), DEEP, strength * there * 0.2F);
        }
    }
}

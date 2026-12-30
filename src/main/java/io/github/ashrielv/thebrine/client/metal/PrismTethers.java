package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.NickelTether;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.prism.Ascent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What a blaze in a prism holds from far away. Places are seen from the corner of the pylon, as nobody turns them here. */
final class PrismTethers {
    private static final int RODS = 4;
    /** How large each rod of the anchor is, and half of how long and of how thick that makes it, in blocks. */
    private static final float SIZE = 1.45F, LENGTH = SIZE * 4 / 16, THICK = SIZE * 0.98F / 16;

    /** For zinc: how far out its rods go round the end of the nozzle, in pixels, how much they lean out there, and how large they are on their way. */
    private static final float FLARED = 8.5F, LEAN = 0.62F, SMALL = 0.42F;

    private PrismTethers() {
    }

    // Nickel

    /** The middle of the anchor. It does not begin its flight inside of the nozzle. */
    private static Vec3 middle(NickelTether tether, ClientLevel level, Vec3 up, float partialTick) {
        Vec3 nozzle = tether.place(PrismPower.MUZZLE), at = tether.tip(level, partialTick).add(up.scale(LENGTH));
        if (tether.phase() == NickelTether.Phase.HELD) return at;
        Vec3 way = tether.place(PrismPower.MUZZLE.add(0, 1, 0)).subtract(nozzle);
        double ahead = at.subtract(nozzle).dot(way);
        return ahead < 0.55 ? at.add(way.scale(0.55 - ahead)) : at;
    }

    /** All four of them side by side are one that is as thick as it is heavy. */
    static void tether(NickelTether tether, PylonActs.Scene now) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || tether.phase() == NickelTether.Phase.REST) return;
        float since = tether.since(now.partialTick()), one = switch (tether.phase()) {
            case OUT -> Ease.smooth(since, 0, NickelTether.GATHER - 1);
            case BACK -> 1 - Ease.smooth(since, NickelTether.BACK * 0.6F, NickelTether.BACK);
            default -> 1;
        };
        Vec3 up = tether.up(level, now.partialTick()), middle = middle(tether, level, up, now.partialTick());
        // It lands hard, and trembles as long as it holds something.
        boolean held = tether.phase() == NickelTether.Phase.HELD;
        float hit = held ? Ease.hit(since, 0, 8) : 0, shake = held ? 0.25F * tether.link(now.partialTick()) : 0;
        Vector3f at = now.place(middle), way = now.way(up);
        Quaternionf turn = PylonActs.part().point(way.x, way.y, way.z).turn;
        for (int i = 0; i < RODS; i++) {
            float x = ((i + 1 & 2) == 0 ? 1 : -1) * THICK * 16, z = ((i & 2) == 0 ? 1 : -1) * THICK * 16, spread = 1 + hit * 0.8F;
            Vector3f off = turn.transform(new Vector3f(x * spread, 0, z * spread));
            Pose.Part part = PylonActs.part().at(at.x + off.x + Mth.sin(now.age() * 4.7F + i) * shake, at.y + off.y, at.z + off.z + Mth.cos(now.age() * 5.3F + i) * shake);
            part.turn.set(turn);
            part.size = SIZE;
            now.pose().rod(i).mix(part, one);
            now.pose().rod(i).heat = one * (0.35F + 0.25F * tether.link(now.partialTick()) + hit * 0.4F);
        }
        now.pose().head().heat = 0.35F * tether.link(now.partialTick());
    }

    /** The link: more of them if it is fueled. */
    static void tether(NickelTether tether, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ClientLevel level = Minecraft.getInstance().level;
        float link = tether.link(partialTick), pull = tether.pull(partialTick);
        if (level == null || tether.phase() == NickelTether.Phase.REST || tether.phase() == NickelTether.Phase.OUT && tether.since(partialTick) < NickelTether.GATHER) return;
        Vec3 up = tether.up(level, partialTick), to = middle(tether, level, up, partialTick), from = tether.place(PrismPower.MUZZLE.add(0, 0.05, 0)), way = to.subtract(from);
        // All of it fails for a moment now and then, and each strand of it does so by itself in between.
        float whole = flicker(0, age, tether.strain(partialTick) * 0.7F);
        link *= 0.4F + 0.6F * whole;
        if (way.length() > 0.5) {
            Vec3 ahead = way.normalize(), side = (Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0))).normalize(), high = side.cross(ahead);
            int strands = tether.pylon().isFueled() ? 4 : 2;
            float strain = tether.strain(partialTick);
            for (int i = 0; i < strands; i++) {
                float around = i * Mth.TWO_PI / strands + age * 0.05F, out = strands > 2 ? 0.17F : 0.08F;
                Vec3 off = side.scale(Mth.cos(around) * out).add(high.scale(Mth.sin(around) * out));
                Tether.draw(poseStack, buffers, from.add(off.scale(0.5)), to.add(off), i, age, pull, link * (0.8F + 0.2F * Mth.sin(age * 0.9F + i * 2)) * Math.min(whole, flicker(i + 1, age, strain)));
            }
        }
        Light.glow(poseStack, buffers, from, 1.3F * link, Tether.color(pull), 0.8F * link);
        Light.glow(poseStack, buffers, to, 1.8F * link, Tether.color(pull), 0.7F * link);
        if (tether.phase() != NickelTether.Phase.HELD || tether.since(partialTick) > 10) return;
        float since = tether.since(partialTick), flash = Ease.hit(since, 0, 9);
        Light.glow(poseStack, buffers, to, 3.5F * flash, Tether.core(pull), flash);
    }

    /** From 1 to almost nothing. The closer it is to giving way, the more often it goes dark, and the darker it gets. */
    private static float flicker(int strand, float age, float strain) {
        if (strain <= 0.01F) return 1;
        RandomSource random = RandomSource.create(((long) (age / 2) * 31 + strand) * 0x9E3779B97F4A7C15L);
        return random.nextFloat() < 0.12F + 0.43F * strain ? 1 - (0.45F + 0.5F * strain) : 1;
    }

    // Zinc

    /** Between the bars of the cage, which stays shut, and up around the glass. Its head stays where it is. */
    static void climb(Pose pose, Ascent ascent, float spin, float age, float partialTick) {
        float t = ascent.ticks(partialTick);
        if (t <= 0) return;
        for (int i = 0; i < RODS; i++) {
            float since = t - Ascent.FIRST_ROD - i * Ascent.NEXT_ROD, around = i * Mth.HALF_PI + spin, x = Mth.cos(around), z = Mth.sin(around);
            if (since <= 0) continue;
            Pose.Part beside = PylonActs.part().at(x * 11, -9, z * 11), above = PylonActs.part().at(x * 11, -46, z * 11);
            beside.size = above.size = SMALL;
            pose.rod(i).mix(beside, Ease.smooth(since, 0, 6)).mix(above, Ease.smooth(since, 5, 16)).mix(flared(i, RODS, spin, age, 0), Ease.smooth(since, 13, Ascent.ROD));
        }
    }

    /** @param wide from 0 to 1, how much further they open up */
    static Pose.Part flared(int rod, int rods, float spin, float age, float wide) {
        float around = rod * Mth.TWO_PI / rods + spin, out = FLARED + wide * 2.5F;
        return PylonActs.part().at(Mth.cos(around) * out, -50.5F + Mth.sin(rod * 1.7F + age * 0.11F) * 0.4F, Mth.sin(around) * out).lean(around, LEAN + wide * 0.25F);
    }

    /** Around whatever it holds. Every second one goes a little higher. */
    private static Pose.Part ring(ZincBeam beam, PylonActs.Scene now, ClientLevel level, int rod, float shift) {
        Vector3f middle = now.place(beam.held(level, now.partialTick()));
        float around = rod * Mth.HALF_PI + shift + now.age() * 0.17F, out = beam.size() * 16;
        return PylonActs.part().at(middle.x + Mth.cos(around) * out, middle.y + Mth.sin(now.age() * 0.13F + rod * Mth.PI) * 3, middle.z + Mth.sin(around) * out).lean(around, 0.25F * Mth.sin(now.age() * 0.09F + rod));
    }

    static void beam(ZincBeam beam, PylonActs.Scene now) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float open = Ease.smooth(beam.beam(now.partialTick())), out = beam.holdsShip() ? 0 : Ease.smooth(beam.out(now.partialTick()));
        for (int i = 0; i < RODS; i++) {
            Pose.Part rod = now.pose().rod(i);
            rod.mix(flared(i, RODS, now.spin(), now.age(), open), open);
            if (out > 0) rod.mix(ring(beam, now, level, i, 0), Ease.smooth(Mth.clamp(out * 1.3F - i * 0.1F, 0, 1)));
            rod.heat = 0.12F + open * 0.3F + out * 0.2F;
        }
        now.pose().head().heat = open * 0.25F;
    }

    /** The other four come out between the usual ones, and those are the ones that go to a ship. */
    static void more(ZincBeam beam, PylonActs.Scene now, Pose more) {
        more.reset();
        more.head().size = 0;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float grown = Ease.smooth(beam.more(now.partialTick())), open = Ease.smooth(beam.beam(now.partialTick())), out = beam.holdsShip() ? Ease.smooth(beam.out(now.partialTick())) : 0;
        for (int i = 0; i < RODS; i++) {
            Pose.Part inside = PylonActs.part().at(0, -45, 0), rod = more.rod(i);
            inside.size = 0.02F;
            rod.set(inside.mix(flared(i, RODS, now.spin() + Mth.HALF_PI / 2, now.age(), open), grown));
            if (out > 0) rod.mix(ring(beam, now, level, i, Mth.HALF_PI / 2), Ease.smooth(Mth.clamp(out * 1.3F - i * 0.1F, 0, 1)));
            rod.heat = 0.2F + open * 0.35F + out * 0.2F;
        }
    }

    /** Hardly anything, as the force itself cannot be seen: faint rings that run back to the nozzle. */
    static void beam(ZincBeam beam, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ClientLevel level = Minecraft.getInstance().level;
        float open = Ease.smooth(beam.beam(partialTick)), out = Ease.smooth(beam.out(partialTick));
        if (level == null || open <= 0) return;
        Vec3 from = beam.place(PrismPower.MUZZLE), up = beam.place(PrismPower.MUZZLE.add(0, 1, 0)).subtract(from), to = beam.held(level, partialTick);
        int color = Metal.ZINC.flame, core = Metal.ZINC.core;
        Light.glow(poseStack, buffers, from.add(up.scale(0.1)), 1.5F * open, color, 0.45F * open);
        if (out <= 0) return;
        Vec3 way = to.subtract(from);
        double length = way.length();
        for (double at = 1 - Mth.frac(age * 0.05F); at < length; at += 1) {
            float near = (float) Math.min(1, Math.min(at, length - at)), size = 0.12F + 0.05F * near;
            Light.glow(poseStack, buffers, from.add(way.scale(at / length)), size * 2, Light.mix(color, core, 0.5F), 0.5F * near * out);
        }
        Light.glow(poseStack, buffers, to, beam.size() * 2.4F, color, 0.3F * out * (0.9F + 0.1F * Mth.sin(age * 0.3F)));
    }
}

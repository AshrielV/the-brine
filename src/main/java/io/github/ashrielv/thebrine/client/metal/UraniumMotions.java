package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the uranium ones move. The Flicker strikes rods against each other, two by two. Those of the blaze get thrown away, and in the end they all point at its head. */
final class UraniumMotions {
    private static final float HEAD = 4, FLICKER = 0.875F, HALF = 4;
    /** What comes out of uranium first. */
    static final int BLUE = 0x3F9CFF;
    /** Where the motion keeps how far each pair has got to its place, where that is, which way it points, and whether all of them tap. */
    private static final int SHARE = 8, TIER = 12, TURN = 16, ALL = 20;
    /** Which rods belong together, and how high they are when that many pairs tap: one below the other, down to its feet. */
    private static final int[][] PAIRS = {{4, 6}, {5, 7}, {0, 2}, {1, 3}};
    private static final float[][] TIERS = {{17}, {20, 15.6F}, {22, 18.4F, 14.8F}, {22.2F, 18.6F, 15, 11.4F}};
    private static final float APART = 2.4F, WIDE = 6.2F;
    /** The corners of an icosahedron: twelve ways to look at something from all sides. */
    private static final Vector3f[] SIDES = new Vector3f[MetalBlaze.RODS];

    static {
        float golden = 1.618F;
        for (int i = 0; i < SIDES.length; i++) {
            float a = (i & 1) == 0 ? 1 : -1, b = (i & 2) == 0 ? golden : -golden;
            SIDES[i] = (i / 4 == 0 ? new Vector3f(0, a, b) : i / 4 == 1 ? new Vector3f(a, b, 0) : new Vector3f(b, 0, a)).normalize();
        }
    }

    private UraniumMotions() {
    }

    private static Pose.Part part(int hot) {
        return new Pose(1, hot).rod(0);
    }

    // The Flicker

    static void flicker(UraniumFlicker flicker, Moment now) {
        boolean on = now.move == Move.TAP;
        int count = on ? flicker.tapping() : 0;
        float all = Ease.smooth(now.motion.approach(ALL, count == UraniumFlicker.PAIRS ? 1 : 0, 0.06F)), nod = 0;
        for (int pair = 0; pair < UraniumFlicker.PAIRS; pair++) {
            float share = Ease.smooth(now.motion.approach(SHARE + pair, pair < count ? 1 : 0, 0.09F));
            float y = now.motion.follow(TIER + pair, TIERS[Math.max(count - 1, pair)][pair], 0.22F);
            // They go around together with the others, until there are no others any more.
            float around = Mth.PI / 4 + PAIRS[pair][0] % 4 * Mth.HALF_PI + now.spin * 0.05F * Mth.PI;
            around = now.motion.turn(TURN + pair, count == UraniumFlicker.PAIRS ? (pair - 1.5F) * 0.22F : around, 0.3F);
            if (share <= 0) continue;
            float low = (y - 8) / 14, swayX = now.lagX * low * 1.1F + Mth.sin(now.age * 0.09F + pair * 0.8F) * 0.35F * all, swayZ = now.lagZ * low * 1.1F + Mth.cos(now.age * 0.07F + pair * 0.8F) * 0.3F * all;
            nod = Math.max(nod, tap(now, PAIRS[pair], new Vector3f(swayX, y, swayZ), around, on ? flicker.until(pair, now.ticks) : 100, on ? flicker.since(pair, now.ticks) : 100, share));
        }
        float busy = Ease.smooth(now.motion.approach(SHARE + 13, on ? 1 : 0, 0.08F));
        for (int i = 0; i < 4; i++) {
            // What still goes around makes room, and jumps with every tap.
            boolean taps = i % 2 == 0 ? count > 2 : count > 3;
            if (taps) continue;
            Pose.Part rod = now.pose.rod(i);
            float x = rod.at.x / 7.5F, z = rod.at.z / 7.5F;
            rod.move(x * nod * 1.6F, -busy * 1.4F, z * nod * 1.6F);
        }
        now.pose.head().move(0, nod * 1.3F - busy * 0.8F, 0).turn.mul(new Quaternionf().rotationX(nod * 0.13F)).mul(new Quaternionf().rotationZ(Mth.sin(now.age * 2.9F) * 0.035F * all));
        now.blend = 5;
    }

    /**
     * Two rods that lie flat, draw apart, and strike each other with their hot ends.
     *
     * @param until ticks until they do that the next time, and since they last did
     * @return how much of the blow can still be felt
     */
    static float tap(Moment now, int[] rods, Vector3f middle, float around, float until, float since, float share) {
        float hit = Ease.hit(since, 0, 9), ring = Mth.sin(since * 2.5F) * hit * 0.16F, cos = Mth.cos(around), sin = Mth.sin(around);
        float gap = until < 8 ? Mth.lerp(Ease.smooth(8 - until, 0, 5.4F), APART, WIDE) * (1 - Ease.in(2.6F - until, 0, 2.6F)) : APART * Ease.out(since, 0, 8) + Mth.sin(Ease.part(since, 0, 9) * Mth.PI) * 1.5F;
        for (int side = 0; side < 2; side++) {
            float way = side == 0 ? 1 : -1, out = way * (HALF + gap);
            Pose.Part rod = now.pose.rod(rods[side]).mix(part(1).at(middle.x + cos * out, middle.y + ring * way * 2, middle.z + sin * out).point(-cos * way, ring, -sin * way), share);
            rod.heat = Math.max(rod.heat, share * Math.max(hit, Ease.part(8 - until, 0, 8) * 0.35F));
        }
        return hit * share;
    }

    /** Where the rods of a pair meet, seen from its feet. */
    static Vec3 meeting(float y) {
        return new Vec3(0, (Moment.FEET - y) * FLICKER / 16, 0);
    }

    static void extras(UraniumFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!flicker.moves().is(Move.TAP)) return;
        float t = flicker.moves().ticks(partialTick);
        int count = flicker.tapping();
        for (int pair = 0; pair < count; pair++) {
            light(poseStack, buffers, meeting(TIERS[count - 1][pair]), flicker.until(pair, t), flicker.since(pair, t));
        }
    }

    /** Green between two rods that are about to meet, and blue when they do. */
    static void light(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float until, float since) {
        float hit = Ease.hit(since, 0, 7), soon = Ease.part(8 - until, 0, 8);
        Light.glow(poseStack, buffers, at, 0.3F + soon * 0.5F, Metal.URANIUM.flame, soon * 0.7F);
        Light.star(poseStack, buffers, at, 2 + (int) (hit * 9), BLUE, 0xFFFFFF, hit);
    }

    // The blaze

    static void blaze(UraniumBlaze blaze, Moment now) {
        switch (now.move) {
            case LOOM -> loom(blaze, now);
            case NOVA -> nova(now);
            case MELTDOWN -> meltDown(now);
            default -> {
            }
        }
    }

    /** There is less and less room for its rods while it gets brighter inside. */
    private static void loom(UraniumBlaze blaze, Moment now) {
        float charge = blaze.charge(now.partialTick), swell = charge * charge;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x), push = swell * (i < 4 ? 2 : i < 8 ? 4 : 3);
            rod.move(Mth.cos(around) * push, i < 4 ? -swell : i < 8 ? 0 : swell * 1.5F, Mth.sin(around) * push).lean(around, (i < 4 ? 0.4F : i < 8 ? 0 : -0.45F) * swell);
            rod.heat = charge * 0.7F;
        }
        now.pose.head().move(0, -swell * 1.5F, 0);
        now.pose.head().heat = charge * 0.6F;
        now.shake(swell * 0.45F);
        now.blend = 8;
    }

    private static float random(int rod, int salt) {
        return Math.floorMod((rod * 73 + salt * 179) * 0x9E3779B1 >>> 8, 1000) / 1000F;
    }

    /** All rods fly off at once and stay in the air. Then each of them has to be dragged back, and it does not come willingly. */
    private static void nova(Moment now) {
        float t = now.ticks, thrown = Ease.out(t, 0, 3.5F), wince = UraniumBlaze.wince(t), tired = Ease.smooth(t, 6, 22) * (1 - Ease.smooth(t, UraniumBlaze.DRAWN - 14, UraniumBlaze.DRAWN));
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            float back = UraniumBlaze.drawn(i, t), out = thrown * (1 - back), around = now.inWorld(i * 2.4F + random(i, 1) * 0.5F), radius = 27 + random(i, 2) * 17, y = -7 + (i * 5 % 12) * 2.3F;
            float x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part rod = now.pose.rod(i), far = part(-1).at(x * radius, y + Mth.sin(now.age * 0.08F + i) * 0.7F, z * radius);
            // It tumbles as it flies off, and lines up with whoever pulls at it.
            Quaternionf tumbled = new Quaternionf().rotationXYZ(random(i, 3) * 5 + t * 0.012F, random(i, 4) * 5, random(i, 5) * 5 - t * 0.009F);
            far.turn.set(tumbled).slerp(part(-1).point(-x, (6 - y) / radius, -z).turn, Ease.smooth(t, 8, 34));
            float strain = out * Ease.smooth(t, 10, 20) * 0.3F;
            rod.at.lerp(far.at, out).add(Mth.sin(now.age * 5.1F + i) * strain, Mth.sin(now.age * 6.3F + i * 2) * strain, Mth.cos(now.age * 4.7F + i) * strain);
            rod.turn.slerp(far.turn, Math.min(out * 2.5F, 1));
            float loose = 0;
            for (int jerk = 0; jerk < 4; jerk++) loose = Math.max(loose, Ease.hit(t, UraniumBlaze.jerk(i, jerk), 6));
            rod.heat = Math.max(Ease.hit(t, 0, 16), loose * 0.8F);
        }
        float kick = Ease.hit(t, 0, 10), side = Mth.sin((int) (t / 5) * 2.4F);
        Vector3f back = now.aimed(0, 0, kick * 4);
        now.pose.head().move(back.x + side * wince * 1.5F, back.y + tired * 1.8F + wince * 1.2F, back.z).turn.mul(new Quaternionf().rotationX(tired * 0.3F - kick * 0.4F - wince * 0.22F)).mul(new Quaternionf().rotationZ(side * wince * 0.3F));
        now.pose.head().heat = kick;
        now.blend = 1;
    }

    /** The rods come closer to its head from all sides, until there is no way out for what is in there. */
    private static void meltDown(Moment now) {
        float share = now.phase == 0 ? Ease.smooth(now.ticks, 4, UraniumBlaze.RISEN - 6) : 1, end = now.phase == 0 ? 0 : Ease.part(now.ticks, 0, UraniumBlaze.FUSE);
        float radius = Mth.lerp(Ease.smooth(end) * 0.6F + end * 0.4F, 23, 10.4F) + (1 - share) * 4;
        Quaternionf spin = new Quaternionf().rotationY(now.age * 0.013F + end * end * 1.4F).rotateX(0.35F);
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Vector3f way = spin.transform(new Vector3f(SIDES[i]));
            // Not all at the same pace.
            float at = radius + Mth.sin(now.age * 0.11F + i * 2.1F) * (1 - end) * 0.9F;
            Pose.Part rod = now.pose.rod(i).mix(part(-1).at(way.x * at, way.y * at, way.z * at).point(-way.x, -way.y, -way.z), share);
            rod.heat = share * (0.15F + 0.85F * end);
        }
        now.pose.head().heat = end;
        now.shake(0.12F * share + end * end * 1.3F);
        now.blend = 6;
    }

    /** How white its head is, from 0 to 1: it flashes faster and faster, and then stays that way. */
    static float whiteness(UraniumBlaze blaze, float partialTick) {
        if (!blaze.moves().is(Move.MELTDOWN) || blaze.moves().phase() == 0) return 0;
        float t = blaze.moves().ticks(partialTick), end = t / UraniumBlaze.FUSE, wave = 0.5F - 0.5F * Mth.cos((0.055F + 0.00085F * t) * t * Mth.TWO_PI);
        return Math.max(wave * Mth.sqrt(wave) * (0.55F + 0.45F * end), Ease.smooth(end, 0.7F, 0.8F));
    }

    static void extras(UraniumBlaze blaze, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float t = blaze.moves().ticks(partialTick);
        Vec3 core = new Vec3(0, UraniumBlaze.CORE, 0);
        switch (blaze.moves().current()) {
            case LOOM -> {
                float charge = blaze.charge(partialTick), beat = charge < 1 ? 0 : 0.12F * Mth.sin(age * 1.1F);
                Light.glow(poseStack, buffers, core, 0.4F + charge * 2.7F + beat, Metal.URANIUM.flame, 0.35F + 0.6F * charge);
                Light.glow(poseStack, buffers, core, charge * charge * (1.1F + beat), Metal.URANIUM.core, charge);
                Light.star(poseStack, buffers, core, (int) (charge * charge * 7 + beat * 10), Metal.URANIUM.flame, 0xFFFFFF, charge);
            }
            case NOVA -> {
                float flash = Ease.hit(t, 0, UraniumBlaze.BEAM), after = 1 - Ease.smooth(t, 0, 30);
                Light.glow(poseStack, buffers, core, 1 + after * 1.6F, Metal.URANIUM.flame, after * 0.8F);
                if (t >= UraniumBlaze.BEAM) return;
                // Next to nothing at its core, and nearly as wide as whoever it hits.
                Light.beam(poseStack, buffers, core, blaze.end(), 0.055F, blaze.wide() / 2.3F, 0xDDFFD0, 0xFFFFFF, 1 - Ease.part(t, 2, UraniumBlaze.BEAM), age);
                Light.glow(poseStack, buffers, core, 5.5F, 0xFFFFFF, flash * 0.9F);
                Light.star(poseStack, buffers, blaze.end(), 4 + (int) (flash * 16), Metal.URANIUM.flame, 0xFFFFFF, flash);
                Light.pixelRing(poseStack, buffers, core, 0.4F + t * 0.42F, 0.8F, 0xFFFFFF, 0xFFFFFF, flash);
            }
            case MELTDOWN -> {
                boolean rising = blaze.moves().phase() == 0;
                float end = rising ? 0 : Ease.part(t, 0, UraniumBlaze.FUSE), white = whiteness(blaze, partialTick);
                Vec3 head = new Vec3(0, Moment.FEET / 16, 0);
                Light.glow(poseStack, buffers, head, (rising ? Ease.part(t, 6, UraniumBlaze.RISEN) : 1) * (1.6F + end * end * 10) * (1 + white * 0.18F), Metal.URANIUM.flame, 0.5F + 0.45F * end);
                Light.glow(poseStack, buffers, head, end * end * 4.5F, Metal.URANIUM.core, 0.35F + 0.6F * end);
            }
            default -> {
            }
        }
    }
}

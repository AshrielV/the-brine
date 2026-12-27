package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Flint;
import io.github.ashrielv.thebrine.metal.Forged;
import io.github.ashrielv.thebrine.metal.ForgedArms;
import io.github.ashrielv.thebrine.metal.Imitation;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Rods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of invar carve, stare, do as others do, and work at their trade. Called after they have been put in their usual circles. */
final class InvarMotions {
    private static final float SMALL = 0.875F, HEAD = 4;
    /** The rods of a Flicker in the order in which its bars are raised: from the inside out. */
    static final int[] ORDER = {4, 6, 5, 7, 0, 2, 1, 3};
    /** Ticks until a bar has got from under the surface to its place. */
    static final float RAISE = 13;

    private InvarMotions() {
    }

    private static Pose.Part part(int hot) {
        return new Pose(1, hot).rod(0);
    }

    static void flicker(InvarFlicker flicker, Moment now) {
        switch (now.move) {
            case ETCH -> etch(flicker, now);
            case EXAMINE -> examine(flicker, now);
            case MIMIC -> mimic(flicker, now);
            case SPARK -> strike(now, 0, 2, 1);
            default -> {
            }
        }
    }

    // Carving

    private static void etch(InvarFlicker flicker, Moment now) {
        float t = now.ticks, joined = now.phase == 0 ? Ease.over(t, 1, InvarFlicker.JOIN - 3) : now.phase == 1 ? 1 : 1 - Ease.over(t, 2, InvarFlicker.PART - 2);
        float works = now.phase == 1 ? 1 : now.phase == 0 ? Ease.part(t, InvarFlicker.JOIN - 5, InvarFlicker.JOIN) : 1 - Ease.part(t, 0, 5), flash = now.phase == 2 ? Ease.hit(t, 0, 8) : 0;
        boolean floor = flicker.face() == Direction.UP;
        // From its middle to the sign.
        Vec3 sign = Vec3.atLowerCornerOf(flicker.place()).add(InvarRune.middle(flicker.face()));
        Vector3f base = new Vector3f(0, floor ? 12.5F : 11, 0), way = now.local(sign.subtract(flicker.getPosition(now.partialTick)), SMALL).add(0, Moment.FEET, 0).sub(base);
        if (way.lengthSquared() < 1) way.set(0, 1, 0);
        way.normalize();
        Vector3f across = Math.abs(way.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(way).normalize(), over = new Vector3f(way).cross(across);
        float jitter = works * 0.18F, reach = 8.5F - flash * 3;
        Vector3f tip = new Vector3f(way).mul(reach).add(base).add(Mth.sin(now.age * 4.7F) * jitter, Mth.sin(now.age * 5.9F) * jitter, Mth.cos(now.age * 5.3F) * jitter);
        for (int i = 0; i < 4; i++) {
            float around = i * Mth.HALF_PI + now.age * (0.05F + 0.1F * works), x = Mth.cos(around), y = Mth.sin(around), open = 0.55F - 0.12F * works;
            Vector3f out = new Vector3f(across).mul(x).add(new Vector3f(over).mul(y));
            // The hot ends meet, and the other ones stand apart like the legs of a tripod.
            Vector3f along = new Vector3f(way).mul(Mth.cos(open)).sub(new Vector3f(out).mul(Mth.sin(open)));
            Pose.Part leg = part(1).at(tip.x + out.x * 0.9F - along.x * 4, tip.y + out.y * 0.9F - along.y * 4, tip.z + out.z * 0.9F - along.z * 4).point(along.x, along.y, along.z);
            Pose.Part rod = now.pose.rod(4 + i).mix(leg, joined);
            rod.heat = Math.max(works * (0.55F + 0.2F * Mth.sin(now.age * 1.7F + i)), flash);
        }
        // The others keep out of the way.
        for (int i = 0; i < 4; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(Mth.cos(around) * joined * 1.5F, -joined * 2.5F, Mth.sin(around) * joined * 1.5F).lean(around, joined * 0.3F);
        }
        Vector3f ahead = new Vector3f(way.x, 0, way.z);
        if (floor) ahead = new Quaternionf().rotationY(now.headYaw).transform(new Vector3f(0, 0, -1));
        // It cranes its neck to see what it is doing.
        now.pose.head().move(ahead.x * joined * (floor ? 3.5F : 0), joined * (floor ? 0.5F : 0) - flash * 2, ahead.z * joined * (floor ? 3.5F : 0));
        now.blend = now.phase == 0 ? 5 : 3;
    }

    /** The ray, and what it has carved so far. */
    private static void carving(InvarFlicker flicker, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        int phase = flicker.moves().phase();
        if (phase == 0) return;
        float t = flicker.moves().ticks(partialTick);
        BlockPos place = flicker.place();
        Direction face = flicker.face();
        int sign = flicker.sign(), all = InvarRune.dots(sign), done = phase == 1 ? flicker.dots(t) : all;
        Vec3 here = flicker.getPosition(partialTick), corner = Vec3.atLowerCornerOf(place).subtract(here);
        float fade = phase == 1 ? 1 : 1 - Ease.part(t, 2, 14);
        if (fade <= 0) return;
        for (int dot = 0; dot < done; dot++) {
            float since = phase == 1 ? t - (dot + 1) * InvarFlicker.DOT : (all - dot) * InvarFlicker.DOT + t;
            int color = Light.mix(0xFFFFFF, Metal.INVAR.flame, since / 14);
            dot(poseStack, buffers, corner.add(InvarRune.dot(face, sign, dot, 0.024)), face, 1 / 32.0, phase == 2 ? Light.mix(color, 0xFFFFFF, Ease.hit(t, 0, 6)) : color, fade);
        }
        if (phase == 2) {
            Light.glow(poseStack, buffers, corner.add(InvarRune.middle(face)).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.1)), 1.3F, Metal.INVAR.flame, Ease.hit(t, 0, 9) * 0.9F);
            return;
        }
        Vec3 tip = tip(flicker, partialTick);
        if (tip == null || done >= all) return;
        // It goes from one dot to the next one without a jump.
        Vec3 at = corner.add(InvarRune.dot(face, sign, done, 0.02)), last = done == 0 ? at : corner.add(InvarRune.dot(face, sign, done - 1, 0.02));
        Vec3 to = last.lerp(at, Mth.clamp((t / InvarFlicker.DOT - done) * 2, 0, 1)), from = tip.subtract(here);
        float flutter = 0.85F + 0.15F * Mth.sin(age * 3.1F);
        Light.bar(poseStack, buffers, from, to, 0.13F * flutter, 0xB9C6C6, 0.35F, true);
        Light.bar(poseStack, buffers, from, to, 0.075F, 0xD5DEDE, 0.75F, false);
        Light.bar(poseStack, buffers, from, to, 0.04F, 0xFFFFFF, 1, false);
        Light.flare(poseStack, buffers, from, 0.14F * flutter, 0xC4D0D0, 0xFFFFFF, age);
        Light.flare(poseStack, buffers, to, 0.17F * flutter, 0xC4D0D0, 0xFFFFFF, -age);
    }

    /** Where in the world its joined rods end, or null if nobody has seen them yet. */
    private static Vec3 tip(InvarFlicker flicker, float partialTick) {
        Vec3 sum = Vec3.ZERO;
        for (int rod = 4; rod < 8; rod++) {
            TinMotions.Place place = TinMotions.place(flicker, rod, partialTick);
            if (place == null) return null;
            Vector3f end = place.turn().transform(new Vector3f(0, 4 * SMALL / 16, 0));
            sum = sum.add(place.at().add(end.x, end.y, end.z));
        }
        return sum.scale(0.25);
    }

    /** One dot of a sign: a flat square on this side of a block. */
    static void dot(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Direction face, double half, int color, float strength) {
        Vec3 corner = InvarRune.point(face, 0, 0, 0), across = InvarRune.point(face, half, 0, 0).subtract(corner), along = InvarRune.point(face, 0, half, 0).subtract(corner);
        Light.tile(poseStack, buffers, at, across, along, color, strength);
    }

    // Looking somebody up and down

    private static void examine(InvarFlicker flicker, Moment now) {
        float t = now.ticks;
        if (now.phase == 0) {
            // From a crouch until it is as tall as it gets, and back again.
            float gaze = InvarFlicker.gaze(t), late = InvarFlicker.gaze(Math.max(0, t - 3)), begun = Ease.smooth(t, 0, 7), low = (1 - gaze) * begun, high = gaze * begun;
            Vector3f ahead = new Quaternionf().rotationY(now.headYaw).transform(new Vector3f(0, 0, -1));
            float near = 4.5F * begun * (0.5F + Math.abs(gaze - 0.5F));
            now.pose.head().move(ahead.x * near, 6.5F * low - 8 * high, ahead.z * near);
            now.pose.head().stretch = 1 + 0.1F * high - 0.08F * low;
            // It tilts its head while it thinks about that.
            now.pose.head().turn.mul(new Quaternionf().rotationZ(Mth.sin(t * 0.21F) * 0.16F * begun));
            for (int i = 0; i < FlickerMotions.RODS; i++) {
                Pose.Part rod = now.pose.rod(i);
                float around = (float) Mth.atan2(rod.at.z, rod.at.x), up = late * begun, down = (1 - late) * begun, ring = i < 4 ? 1 : 0.5F;
                rod.move(Mth.cos(around) * (down * 3.2F - up * 1.6F) * ring, (down * 3 - up * 5) * ring, Mth.sin(around) * (down * 3.2F - up * 1.6F) * ring).lean(around, (down * 0.55F - up * 0.12F) * ring);
            }
            return;
        }
        // Then it takes one of its own rods and holds it right in front of its eyes.
        int active = flicker.activeRod();
        float held = Ease.over(t, 0, 12) * (1 - Ease.smooth(t, InvarFlicker.SHOW - 12, InvarFlicker.SHOW)), change = InvarFlicker.CHANGE;
        float shakes = Ease.part(t, 20, change) * (t < change ? 1 : 0), pop = Ease.hit(t, change, 9), proud = Ease.smooth(t, change, change + 6);
        // Turned one way and the other at first, and upright once it is done.
        float turn = Mth.lerp(proud, Mth.sin(t * 0.17F) * 0.9F, Mth.HALF_PI);
        Vector3f at = now.aimed(0, -0.5F - pop * 2, -10.5F - pop), way = now.aimed(Mth.cos(turn), -Mth.sin(turn), 0.15F * (1 - proud));
        Pose.Part shown = part(1).at(at.x, at.y + HEAD, at.z).point(-way.x, -way.y, -way.z);
        Pose.Part rod = now.pose.rod(active).mix(shown, held);
        float wild = shakes * shakes * 1.15F;
        rod.move(Mth.sin(now.age * 6.1F) * wild, Mth.sin(now.age * 7.3F) * wild * 0.8F, Mth.cos(now.age * 6.7F) * wild);
        rod.turn.mul(new Quaternionf().rotationX(Mth.sin(now.age * 5.7F) * wild * 0.22F));
        rod.size = 1 + 0.4F * pop + 0.12F * shakes;
        // White-hot is the moment in which it turns into something else.
        rod.heat = t < change ? shakes * shakes : 1 - Ease.smooth(t, change + 1, change + 15);
        for (int i = 0; i < FlickerMotions.RODS; i++) {
            if (i == active) continue;
            Pose.Part other = now.pose.rod(i);
            float around = (float) Mth.atan2(other.at.z, other.at.x);
            other.move(Mth.cos(around) * pop * 4, held * 1.5F, Mth.sin(around) * pop * 4).lean(around, held * 0.22F + pop * 0.5F);
        }
        float tilt = Mth.sin(t * 0.24F) * 0.24F * (1 - proud) * Mth.clamp(held, 0, 1);
        Vector3f back = now.aimed(0, 0, pop * 3);
        now.pose.head().move(back.x, back.y - Math.abs(Mth.sin(proud * Mth.PI)) * 2, back.z).turn.mul(new Quaternionf().rotationZ(tilt)).mul(new Quaternionf().rotationX(shakes * 0.12F - pop * 0.3F));
        now.blend = 5;
    }

    // What others do, with a single rod

    private static void mimic(InvarFlicker flicker, Moment now) {
        Imitation what = flicker.imitation();
        if (what == null) return;
        int active = flicker.activeRod();
        Pose.Part rod = now.pose.rod(active), head = now.pose.head();
        float t = now.ticks, act = what.act, held = Ease.over(t, 0, Math.min(8, act)) * (1 - Ease.smooth(t, what.end - 8, what.end)), hit = Ease.hit(t, act, 8), charge = Ease.part(t, 2, act) * (t < act ? 1 : 0);
        // The others shrink back from it.
        for (int i = 0; i < FlickerMotions.RODS; i++) {
            if (i == active) continue;
            Pose.Part other = now.pose.rod(i);
            float around = (float) Mth.atan2(other.at.z, other.at.x);
            other.move(Mth.cos(around) * hit * 2, charge * 1.2F, Mth.sin(around) * hit * 2).lean(around, hit * 0.35F - charge * 0.12F);
        }
        now.blend = 4;
        switch (what) {
            case WHIRL -> {
                float pace = flicker.spinner().pace(), out = Ease.over(t, 0, 12) * (1 - Ease.smooth(t, what.end - LeadFlicker.WIND_DOWN, what.end));
                float around = now.inWorld(flicker.spinner().angle(now.partialTick)), x = Mth.cos(around), z = Mth.sin(around), radius = LeadFlicker.armRadius(pace) * out;
                rod.mix(part(1).at(x * radius, 9.5F - pace * 1.5F, z * radius).point(x + z * pace * 0.25F, 0.12F * (1 - pace), z - x * pace * 0.25F), Mth.clamp(out, 0, 1));
                rod.size = 1 + 0.18F * out;
                rod.heat = Math.max(pace * 0.5F * out, now.jolt);
                // One weight on one side drags it around.
                head.move(-x * pace * 2.2F, 0, -z * pace * 2.2F);
                for (int i = 0; i < FlickerMotions.RODS; i++) if (i != active) now.pose.rod(i).move(-x * pace * 2.2F, 0, -z * pace * 2.2F);
                now.blend = 3;
            }
            case BEAM -> {
                float slam = Ease.in(t, 6, 11), bounce = Ease.hit(t, 11, 6), lit = Ease.part(t, 11, act) * (1 - Ease.smooth(t, act, act + 9));
                rod.mix(part(1).at(0, 17 - slam * 4 + bounce * 1.5F + hit * 3, 0), held);
                rod.heat = Math.max(lit, bounce);
                Vector3f kick = now.aimed(0, 0, hit * 3);
                head.move(kick.x, kick.y - lit * 1.5F + bounce, kick.z);
                head.heat = lit * 0.7F;
                if (t > 11 && t < act) now.shake(lit * 0.25F);
            }
            case MOTE -> {
                float dip = Ease.smooth(t, act - 7, act - 1) * (t < act ? 1 : 0);
                rod.mix(part(1).at(0, -6.5F + dip * 2 - hit * 4, 0).lean(now.age * 0.5F, 0.22F * (1 - dip)), held);
                rod.heat = Math.max(charge * 0.8F, hit);
                head.move(0, dip * 1.5F - hit * 2, 0).turn.mul(new Quaternionf().rotationX(-0.2F * Mth.clamp(held, 0, 1)));
            }
            case BREATH -> {
                boolean blows = t >= act && t < what.end - 11;
                Vector3f at = now.aimed(0, 2.4F, -7.5F + (blows ? 1.5F : 0)), way = now.aimed(0, -0.12F, -1);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), held);
                rod.heat = blows ? 0.8F : charge;
                Vector3f back = now.aimed(0, 0, blows ? 1.6F : -charge * 1.2F);
                head.move(back.x, back.y, back.z);
                head.heat = blows ? 0.55F : charge * 0.6F;
                head.size = 1 + (blows ? 0 : charge * 0.08F);
                now.shake(blows ? 0.3F : charge * charge * 0.45F);
            }
            case SHOT -> {
                Vector3f at = now.aimed(0, 0, -9 + hit * 6), way = now.aimed(0, 0, -1), kick = now.aimed(0, 0, hit * 3);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), held);
                // It turns like a drum with only one barrel in it.
                rod.turn.mul(new Quaternionf().rotationY(Math.min(t, act) * 0.45F));
                rod.heat = Math.max(charge, hit);
                head.move(kick.x, kick.y, kick.z);
            }
            case SPIKE -> {
                float drawn = Ease.smooth(t, 9, act - 1) * (t < act ? 1 : 0), loose = t < act ? 0 : Mth.cos((t - act) * 1.4F) * Ease.hit(t, act, 9);
                Vector3f at = now.aimed(0, 0, -1 + drawn * 3 - loose * 2), way = now.aimed(0, 0, -1);
                rod.mix(part(1).at(at.x, at.y - 6.8F, at.z).point(way.x, way.y, way.z), held);
                rod.heat = Math.max(drawn * 0.6F, Math.abs(loose) * 0.8F);
                head.move(0, drawn * 1.2F - Math.abs(loose) * 1.5F, 0);
            }
            case KICK, JAB, STRIKE -> thrust(flicker, what, now);
            case THROW -> {
                // Far back over its shoulder first.
                float wind = Ease.smooth(t, 0, act - 3) * (1 - Ease.in(t, act - 3, act)), swing = Ease.in(t, act - 3, act);
                Vector3f at = now.aimed(-4 + swing * 3, -3 - wind * 3, 7 * wind - 9 * swing), way = now.aimed(0, -1 + swing * 0.8F, 0.6F * wind - swing);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), t < act ? Ease.smooth(t, 0, 5) : 1);
                rod.heat = wind * 0.5F;
                float follow = Ease.hit(t, act - 1, 8);
                Vector3f lunge = now.aimed(0, 0, wind * 2.5F - follow * 5);
                head.move(lunge.x, lunge.y + follow * 1.5F, lunge.z).turn.mul(new Quaternionf().rotationX(-wind * 0.35F + follow * 0.5F)).mul(new Quaternionf().rotationZ(wind * 0.2F));
            }
            case BAT -> {
                // Across its face, faster than anybody can see.
                float swing = Ease.out(t, 0, 7), angle = Mth.lerp(swing, -1.7F, 1.5F), left = 1 - Ease.smooth(t, 7, what.end);
                Vector3f at = now.aimed(Mth.sin(angle) * 10, -1, -Mth.cos(angle) * 10), way = now.aimed(Mth.sin(angle), 0, -Mth.cos(angle));
                rod.mix(part(1).at(at.x, at.y + HEAD + 2, at.z).point(way.x, way.y, way.z), left);
                rod.size = 1 + 0.25F * left;
                rod.heat = Ease.hit(t, 1, 9) * 0.7F;
                head.turn.mul(new Quaternionf().rotationY((swing - 0.5F) * 0.7F * left));
                now.blend = 1.5F;
            }
            case BOLT -> {
                Vector3f at = now.aimed(0, -0.5F, -8.5F - charge + hit * 4), way = now.aimed(0, 0, -1);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), held);
                rod.move(Mth.sin(now.age * 7.1F) * charge * 0.6F, Mth.sin(now.age * 8.3F) * charge * 0.6F, 0);
                rod.heat = Math.max(charge * charge, hit);
                Vector3f kick = now.aimed(0, 0, hit * 3.5F);
                head.move(kick.x, kick.y, kick.z).turn.mul(new Quaternionf().rotationX(-hit * 0.3F));
            }
            case PARRY -> {
                float give = Ease.hit(t, 0, 9), up = 1 - Ease.smooth(t, 8, what.end);
                Vector3f at = now.aimed(0, 0.5F, -9 + give * 5), way = now.aimed(1, 0.3F, 0);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), up);
                rod.size = 1 + 0.25F * up;
                rod.stretch = 1 + 0.25F * up;
                rod.heat = give;
                Vector3f back = now.aimed(0, 0, give * 4);
                head.move(back.x, back.y, back.z).turn.mul(new Quaternionf().rotationX(-give * 0.35F));
                now.shake(give * 0.5F);
                now.blend = 1.5F;
            }
            case CHIRP -> {
                // It has only one that does this, so it needs one of its own to strike it with.
                float until = t < act ? act - t : 100, since = t < act ? 100 : t - act, up = Ease.smooth(t, 0, 5) * (1 - Ease.smooth(t, what.end - 8, what.end));
                float felt = UraniumMotions.tap(now, new int[]{active, active / 4 * 4 + (active + 2) % 4}, new Vector3f(0, 15, 0), 0.25F, until, since, up);
                head.move(0, felt * 1.3F - up * 0.8F, 0);
            }
            case RIPOSTE -> {
                // Aside with the blow, and from there straight ahead, all with the same rod.
                float give = Ease.hit(t, 0, 5), out = Ease.in(t, act - 2.2F, act) * (1 - Ease.smooth(t, act + 2, what.end - 2)), up = 1 - Ease.smooth(t, what.end - 6, what.end), turned = Ease.smooth(t, 1, act - 1.5F), stretch = 1.25F + 0.55F * out;
                float far = (float) flicker.way().subtract(0, flicker.getBbHeight() / 2, 0).length() * 16 / SMALL;
                Vector3f at = now.aimed(-1.5F * (1 - out), 1.5F, -Mth.lerp(out, 8 - give * 4, far - 4 * stretch)), way = now.aimed(1 - turned, 0.3F * (1 - turned), -0.05F - turned);
                rod.mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), up);
                rod.size = 1 + 0.15F * up;
                rod.stretch = Mth.lerp(up, 1, stretch);
                rod.heat = Math.max(give, out * 0.8F);
                Vector3f lunge = now.aimed(0, 0, give * 2.5F - out * 4);
                head.move(lunge.x, lunge.y, lunge.z).turn.mul(new Quaternionf().rotationX(-give * 0.25F)).mul(new Quaternionf().rotationZ(out * 0.12F));
                now.blend = 1.5F;
            }
            case WHISTLE -> {
                boolean blows = t >= act && t < what.end - 8;
                float puff = Ease.smooth(t, 2, act - 1) * (t < act ? 1 : 0);
                Vector3f at = now.aimed(0, 2, -6.4F);
                rod.mix(part(1).at(at.x, at.y + HEAD - 3.2F, at.z), held);
                if (blows) rod.move(Mth.sin(now.age * 8) * 0.25F, 0, Mth.cos(now.age * 9) * 0.25F);
                rod.heat = blows ? 0.4F : 0;
                rod.stretch = 1 + hit * 0.25F;
                Vector3f back = now.aimed(0, 0, puff * 2);
                head.move(back.x, back.y - puff, back.z).turn.mul(new Quaternionf().rotationX(-0.3F * puff + (blows ? 0.12F : 0)));
                head.size = 1 + puff * 0.12F - (blows ? 0.05F : 0);
            }
            case WALL -> {
                // Planted in front of it like a staff.
                float lift = Ease.smooth(t, 0, act - 4) * (1 - Ease.in(t, act - 4, act));
                Vector3f at = now.aimed(0, 0, -9);
                rod.mix(part(1).at(at.x, 14 - lift * 9 + hit, at.z), held);
                rod.size = 1.15F;
                rod.heat = Math.max(charge * 0.5F, hit);
                Vector3f lean = now.aimed(0, 0, lift * 2 - hit * 2.5F);
                head.move(lean.x, lean.y + hit * 2 - lift * 2, lean.z).turn.mul(new Quaternionf().rotationX(hit * 0.35F - lift * 0.3F));
            }
        }
    }

    /** What shoots straight ahead and comes back. */
    private static void thrust(InvarFlicker flicker, Imitation what, Moment now) {
        float t = now.ticks, act = what.act, back = what == Imitation.STRIKE ? act + 12 : what == Imitation.JAB ? act + 5 : act + 8, drawn = Ease.smooth(t, 0, act - 2.5F) * (1 - Ease.in(t, act - 2.5F, act)), recoil = Ease.hit(t, act - 1, 9);
        Vector3f way = now.aimed(0, 0, -1);
        float reach = (float) flicker.way().subtract(0, flicker.getBbHeight() / 2, 0).length() * 16 / SMALL - 6;
        float held = Ease.smooth(t, 0, Math.min(5, act - 1)) * (1 - Ease.smooth(t, back - 2, what.end));
        CopperMotions.kicked(now, now.pose.rod(flicker.activeRod()), new Vector3f(way.x * 2, 11.5F, way.z * 2), Math.max(reach, 6), act, back, held);
        now.pose.head().move(way.x * (recoil * -2.5F - drawn * 1.5F), drawn * 1.5F - recoil, way.z * (recoil * -2.5F - drawn * 1.5F)).turn.mul(new Quaternionf().rotationX(-0.28F * drawn + 0.35F * recoil));
        now.blend = 2.5F;
    }

    static void finish(InvarFlicker flicker, Moment now) {
        for (int i = 0; i < InvarFlicker.RODS; i++) if (flicker.isAway(i)) now.pose.rod(i).size = 0;
        Rods.Arrival arrival = flicker.arrival();
        int tin = -1;
        for (int i = 0; i < InvarFlicker.RODS; i++) if (flicker.copied(i) == Metal.TIN) tin = i;
        if (arrival != null && tin >= 0 && !flicker.isAway(tin)) TinMotions.lead(now.pose.rod(tin), arrival, flicker, now);
    }

    // Flint and steel

    /** Two rods that meet in front of its face and slide off each other. */
    private static void strike(Moment now, int first, int second, int hot) {
        float t = now.ticks, up = Ease.smooth(t, 0, 5) * (1 - Ease.smooth(t, Flint.END - 7, Flint.END)), wide = Ease.smooth(t, 1, Flint.STRIKE - 3), meet = Ease.in(t, Flint.STRIKE - 3, Flint.STRIKE), past = Ease.out(t, Flint.STRIKE, Flint.STRIKE + 5), hit = Ease.hit(t, Flint.STRIKE, 7);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * (3 + wide * 5) * (1 - meet) + side * (0.9F - past * 5), y = side * (past * 2.5F - wide * (1 - meet) * 2);
            Vector3f at = now.aimed(x, y + 0.5F, -9.5F), way = now.aimed(-side * 0.8F, 0.55F * side * (1 - 2 * past), -0.55F);
            Pose.Part rod = now.pose.rod(side < 0 ? first : second).mix(part(hot).at(at.x, at.y + (hot > 0 ? HEAD : 0), at.z).point(way.x, way.y, way.z), up);
            rod.heat = Math.max(hit, meet * 0.4F * up);
        }
        Vector3f back = now.aimed(0, 0, wide * (1 - meet) * 2 - hit * 1.5F);
        now.pose.head().move(back.x, back.y, back.z).turn.mul(new Quaternionf().rotationX(-0.15F * wide * (1 - meet) + 0.2F * hit));
        now.blend = 4;
    }

    // The smith

    static void blaze(InvarBlaze blaze, Moment now) {
        switch (now.move) {
            case BROOD -> brood(now);
            case MUSTER -> muster(now);
            case FORGE -> forge(blaze, now);
            case SMITH -> smith(blaze, now);
            case SPARK -> strike(now, 4, 6, -1);
            default -> {
            }
        }
    }

    /** Huddled over a fire with all its rods around it. */
    private static void brood(Moment now) {
        float t = now.ticks, shut = Ease.smooth(t, 0, InvarBlaze.CLOSED), open = Ease.over(t, InvarBlaze.OPEN, InvarBlaze.BROOD_END - 2) * (t < InvarBlaze.OPEN ? 0 : 1);
        float work = Ease.part(t, InvarBlaze.CLOSED, InvarBlaze.HATCH), made = Ease.hit(t, InvarBlaze.HATCH, 16), heat = t < InvarBlaze.HATCH ? 0.15F + 0.8F * work * work : 0.75F - 0.5F * Ease.part(t, InvarBlaze.HATCH, InvarBlaze.OPEN);
        // It works like a bellows, faster and faster.
        float breath = Mth.sin(InvarBlaze.breathing(t)) * (0.35F + work * 0.5F) * (t < InvarBlaze.HATCH ? 1 : 0), radius = 7.4F - work * 1.1F + breath + made * 2.2F;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            int tier = i & 1;
            float around = i * Mth.PI / 6 + now.age * 0.035F + tier * work * 0.2F, x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part bar = part(-1).at(x * radius, 13 + tier * 6.5F - breath * 0.6F, z * radius).lean(around, (tier == 0 ? -0.22F : 0.14F) - made * 0.25F);
            Pose.Part rod = now.pose.rod(i);
            rod.mix(bar, shut * (1 - open));
            float flung = Ease.hit(t, InvarBlaze.OPEN, 10);
            rod.move(x * flung * 5, 0, z * flung * 5);
            rod.heat = Math.max(shut * (1 - Mth.clamp(open, 0, 1)) * heat, made);
        }
        float down = shut * (1 - open);
        now.pose.head().move(0, down * (3.2F + breath * 0.8F) - made * 2.5F, 0);
        now.pose.head().heat = down * heat * 0.35F;
        if (t < InvarBlaze.HATCH) now.shake(work * work * 0.5F);
        now.blend = 6;
    }

    /** Its rods reach down like the fingers of two hands and lift something up. */
    private static void muster(Moment now) {
        float t = now.ticks, low = Ease.smooth(t, 0, InvarBlaze.LIFT - 4) * (1 - Ease.over(t, InvarBlaze.LIFT - 3, InvarBlaze.LIFT + 5)), high = Ease.smooth(t, InvarBlaze.LIFT - 2, InvarBlaze.LIFT + 4) * (1 - Ease.smooth(t, InvarBlaze.LIFT + 6, InvarBlaze.MUSTER_END));
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = i * Mth.PI / 6 + now.age * 0.05F, x = Mth.cos(around), z = Mth.sin(around);
            rod.mix(part(-1).at(x * 13, 19 + (i & 1) * 2, z * 13).lean(around, 1.15F), Mth.clamp(low, -0.15F, 1));
            rod.mix(part(-1).at(x * 11.5F, 2 - (i & 1) * 3, z * 11.5F).lean(around, 0.6F), high);
            rod.heat = Math.max(Math.abs(low) * 0.35F, high * 0.75F);
        }
        now.pose.head().move(0, low * 3 - high * 4, 0).turn.mul(new Quaternionf().rotationX(low * 0.4F - high * 0.45F));
        now.blend = 5;
    }

    /** How long a weapon is from end to end, in blocks. */
    private static final float WEAPON = 1.5F;

    /** Where the middle of the weapon is that a smith works on, seen from its feet, and which way the point shows. */
    private static Vec3[] weapon(InvarBlaze blaze, int phase, float t, float partialTick) {
        BlockPos spot = blaze.spot();
        double surface = blaze.level().getFluidState(spot).getHeight(blaze.level(), spot);
        Vec3 pool = Vec3.atBottomCenterOf(spot).add(0, surface, 0).subtract(blaze.getPosition(partialTick));
        // Under the surface at first, with the point down.
        Vec3 out = pool.add(0, -WEAPON * 0.5 - 0.06 + (phase < 2 ? 0 : phase == 2 ? InvarBlaze.drawn(t) : 1) * (WEAPON + 0.16), 0), down = new Vec3(0, -1, 0);
        if (phase < 3) return new Vec3[]{out, down};
        Vec3 ahead = Vec3.directionFromRotation(0, blaze.getViewYRot(partialTick));
        float up = Ease.smooth(t, 2, 20), turn = Mth.PI * Ease.over(t, 6, 23);
        Vec3 held = ahead.scale(InvarBlaze.AHEAD).add(0, InvarBlaze.HELD, 0);
        return new Vec3[]{out.lerp(held, up).add(ahead.scale(0.35 * Mth.sin(up * Mth.PI))), down.scale(Mth.cos(turn)).add(ahead.scale(Mth.sin(turn)))};
    }

    /** Reaches down with four of its rods, and pulls with all its might, again and again, until there is a weapon between them. */
    private static void smith(InvarBlaze blaze, Moment now) {
        float t = now.ticks;
        int phase = now.phase;
        float ready = phase == 0 ? Ease.smooth(t, 0, 20) : phase == 3 ? 1 - Ease.smooth(t, InvarBlaze.GIVEN + 2, InvarBlaze.SMITH_END) : 1;
        Vec3[] weapon = weapon(blaze, phase, t, now.partialTick);
        // How hard it is pulling right now, and how far the wheel of its other rods has turned.
        float into = phase == 2 ? t % InvarBlaze.HEAVE / InvarBlaze.HEAVE : 0, strain = phase == 2 ? Ease.smooth(into, 0, 0.3F) * (1 - Ease.smooth(into, 0.62F, 0.95F)) : 0;
        float wound = phase == 2 ? InvarBlaze.drawn(t) * 9 : phase == 3 ? 9 : 0, show = phase == 3 ? Ease.over(t, 14, 26) * (1 - Ease.smooth(t, InvarBlaze.GIVEN - 4, InvarBlaze.GIVEN + 6)) : 0;
        float shine = phase == 3 ? Ease.hit(t, 24, 12) : 0;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            if (i % 3 == 0) continue;
            float around = i * Mth.PI / 6 + now.age * 0.015F + wound, x = Mth.cos(around), z = Mth.sin(around), far = 10.5F + show * 2.5F - strain * 1.5F;
            Pose.Part spoke = part(-1).at(x * far, 5 - strain * 2 - show * 5, z * far).lean(around, 1.2F - show * 0.9F + strain * 0.15F);
            now.pose.rod(i).mix(spoke, ready);
            now.pose.rod(i).heat = Math.max(strain * 0.35F, shine);
        }
        // The other four are the tongs. They hold the grip, which is the end that comes out first.
        float reach = phase == 0 ? 0 : phase == 1 ? Ease.smooth(t, 3, 16) : phase == 2 ? 1 : 1 - Ease.smooth(t, InvarBlaze.GIVEN - 6, InvarBlaze.GIVEN);
        float gap = phase == 1 ? Mth.lerp(Ease.over(t, 20, 28), 5.5F, 1.9F) : phase == 3 ? 1.9F + Ease.smooth(t, InvarBlaze.GIVEN - 6, InvarBlaze.GIVEN) * 5 : 1.9F;
        Vector3f way = now.local(weapon[1], 1).normalize(), end = now.local(weapon[0], 1).add(0, Moment.FEET, 0).sub(new Vector3f(way).mul(WEAPON * 16 * 0.36F));
        Vector3f side = Math.abs(way.y) > 0.99F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(way).normalize(), other = new Vector3f(way).cross(side).normalize();
        for (int i = 0; i < 4; i++) {
            float around = i * Mth.HALF_PI + Mth.PI / 4 + (phase == 1 ? (1 - Ease.smooth(t, 3, 24)) * 1.4F : 0), a = Mth.cos(around), b = Mth.sin(around), shake = strain * 0.35F;
            Vector3f out = new Vector3f(side).mul(a).add(new Vector3f(other).mul(b)), at = new Vector3f(end).add(new Vector3f(out).mul(gap)).add(new Vector3f(way).mul(phase == 1 ? -2 : -3.5F));
            Vector3f point = new Vector3f(way).add(new Vector3f(out).mul(-0.16F));
            Pose.Part tong = part(-1).at(at.x + Mth.sin(now.age * 2.9F + i) * shake, at.y, at.z + Mth.cos(now.age * 3.3F + i) * shake).point(point.x, point.y, point.z);
            Pose.Part rod = now.pose.rod(i * 3).mix(tong, reach);
            rod.heat = reach * (phase == 1 ? Ease.part(t, 12, 30) : phase == 2 ? 0.95F - 0.35F * InvarBlaze.drawn(t) : 0.6F * (1 - Ease.smooth(t, 0, 30)));
        }
        // It leans back while it pulls, and looks at its work from both sides.
        float dip = phase == 1 ? Ease.smooth(t, 3, 16) : phase == 2 ? 1 - Ease.smooth(t, InvarBlaze.HEAVES * InvarBlaze.HEAVE - 12, InvarBlaze.HEAVES * InvarBlaze.HEAVE) : 0;
        now.pose.head().move(0, dip * 2.5F - strain * 4, 0).turn.mul(new Quaternionf().rotationXYZ(-strain * 0.3F, 0, show * Mth.sin(t * 0.2F) * 0.22F));
        now.pose.head().heat = strain * 0.2F;
        now.shake(strain * strain * 0.7F);
        now.blend = 5;
    }

    /** The weapon itself. It comes out white hot, and cools down until it is done. */
    private static void drawWeapon(InvarBlaze blaze, float t, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        ItemStack stack = blaze.workpiece();
        int phase = blaze.moves().phase();
        Metal metal = stack.isEmpty() ? null : ForgedArms.metal(stack);
        if (metal == null || phase < 2) return;
        Vec3[] weapon = weapon(blaze, phase, t, partialTick);
        float drawn = phase == 2 ? InvarBlaze.drawn(t) : 1, heat = phase == 2 ? 1 - 0.4F * drawn * drawn : 0.6F * (1 - Ease.smooth(t, 0, 26)), into = t % InvarBlaze.HEAVE / InvarBlaze.HEAVE;
        float strain = phase == 2 ? Ease.smooth(into, 0, 0.3F) * (1 - Ease.smooth(into, 0.62F, 0.95F)) * 0.012F : 0;
        poseStack.pushPose();
        poseStack.translate(weapon[0].x + Mth.sin(age * 2.9F) * strain, weapon[0].y, weapon[0].z + Mth.cos(age * 3.3F) * strain);
        // It turns around its own axis once while it shows it.
        float roll = -blaze.getViewYRot(partialTick) * Mth.DEG_TO_RAD + (phase == 3 ? Ease.smooth(t, 22, InvarBlaze.GIVEN) * Mth.TWO_PI : 0);
        Vector3f way = weapon[1].toVector3f();
        poseStack.mulPose(new Quaternionf().rotationAxis(way.y < 0 ? -roll : roll, way).mul(new Quaternionf().rotationTo(ScrapRenderer.POINT, way)));
        poseStack.scale(ScrapRenderer.WEAPON, ScrapRenderer.WEAPON, ScrapRenderer.WEAPON);
        int light = heat > 0.05F ? LightTexture.FULL_BRIGHT : LightTexture.pack(12, blaze.level().getBrightness(LightLayer.SKY, blaze.blockPosition()));
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.pack(OverlayTexture.u(heat * 0.9F), OverlayTexture.v(false)), poseStack, buffers, blaze.level(), blaze.getId());
        poseStack.popPose();
        // Its glow has the color of the metal.
        float out = drawn * WEAPON;
        Vec3 top = weapon[0].subtract(weapon[1].scale(WEAPON * 0.5));
        for (int i = 0; i < 4; i++) {
            float along = (i + 0.5F) / 4 * out;
            Light.glow(poseStack, buffers, top.add(weapon[1].scale(along)), 0.85F, metal.flame, heat * 0.75F);
        }
        if (phase == 3) Light.star(poseStack, buffers, weapon[0].add(weapon[1].scale(0.5)), 5, metal.flame, 0xFFFFFF, Ease.hit(t, 24, 10));
    }

    /** Where one of the bars belongs, in the coordinates of a Flicker that stands there. */
    static Vector3f bar(int bar) {
        int rod = ORDER[bar], ring = rod / 4;
        float around = rod * Mth.HALF_PI + ring * Mth.PI / 4, radius = ring == 0 ? 7.5F : 5;
        return new Vector3f(Mth.cos(around) * radius, (ring == 0 ? 9.5F : 16) + Mth.cos(rod * 0.5F), Mth.sin(around) * radius);
    }

    /** How far a bar has come up, from 0 for under the surface to 1. */
    static float raised(float ticks) {
        return Ease.over(ticks, 0, RAISE);
    }

    private static void forge(InvarBlaze blaze, Moment now) {
        float t = now.ticks;
        BlockPos spot = blaze.spot();
        float level = blaze.level().getFluidState(spot).getHeight(blaze.level(), spot);
        // The feet of the Flicker that is going to be there, in the coordinates of the blaze.
        Vec3 base = Vec3.atBottomCenterOf(spot).add(0, level + InvarBlaze.ABOVE, 0);
        Vector3f origin = now.local(base.subtract(blaze.getPosition(now.partialTick)), 1).add(0, Moment.FEET, 0);
        // All the time it has them ready in a wide ring.
        float ready = now.phase == 0 ? Ease.smooth(t, 0, 20) : 1, sink = now.phase == 2 ? Ease.smooth(t, 2, InvarBlaze.SUNK - 6) : now.phase == 3 ? 1 - Ease.smooth(t, 0, 6) : 0;
        float rise = now.phase == 3 ? Ease.smooth(t, 4, Forged.RISE) * (1 - Ease.smooth(t, Forged.RISE + 10, InvarBlaze.ADMIRE)) : 0, calm = now.phase == 3 ? Ease.smooth(t, Forged.RISE + 8, InvarBlaze.ADMIRE) : 0;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            float around = i * Mth.PI / 6 + now.age * 0.02F, x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part waiting = part(-1).at(x * (10.5F - sink * 2 + rise * 2.5F), 9 + sink * 7 - rise * 9 + Mth.sin(now.age * 0.1F + i) * 0.8F, z * (10.5F - sink * 2 + rise * 2.5F)).lean(around, 0.18F - sink * 0.35F + rise * 0.9F);
            Pose.Part rod = now.pose.rod(i).mix(waiting, ready * (1 - calm));
            rod.heat = Math.max(sink * 0.5F, rise * 0.65F);
        }
        now.pose.head().move(0, 1.5F * ready * (1 - calm) - rise * 2.5F, 0);
        now.blend = 6;
        if (now.phase != 1) return;
        float busy = 0;
        int current = (int) (t / InvarBlaze.BAR);
        for (int bar = Math.max(0, current - 1); bar <= Math.min(current, InvarBlaze.BARS - 1); bar++) {
            float s = t - bar * InvarBlaze.BAR, since = s - InvarBlaze.PULLED;
            Vector3f place = bar(bar).sub(0, Moment.FEET, 0).mul(SMALL);
            // The Flicker is turned another way than the blaze.
            Vector3f there = now.local(new Vec3(ForgelingRenderer.facing(spot).transform(place).mul(1 / 16F)), 1).add(origin);
            float down = Ease.smooth(s, 0, 10), up = since <= 0 ? 0 : raised(since), let = Ease.smooth(s, InvarBlaze.PULLED + RAISE - 1, InvarBlaze.PULLED + RAISE + 9);
            float surface = origin.y + 3.5F, y = Mth.lerp(up, surface, there.y);
            Vector3f out = new Vector3f(there.x - origin.x, 0, there.z - origin.z).normalize(), side = new Vector3f(-out.z, 0, out.x);
            for (int half = -1; half <= 1; half += 2) {
                Pose.Part rod = now.pose.rod((bar % 6) * 2 + (half + 1) / 2);
                // Like a pair of tongs, that only close under the surface.
                float gap = Mth.lerp(Ease.smooth(s, 9, 14), 4.5F, 2) + let * 4, tremble = down * (1 - let) * 0.16F;
                Pose.Part grip = part(-1).at(there.x + side.x * gap * half + Mth.sin(now.age * 2.9F + half) * tremble, y - 4.5F, there.z + side.z * gap * half + Mth.cos(now.age * 3.3F) * tremble);
                float lean = (float) Mth.atan2(side.z * half, side.x * half);
                grip.lean(lean, 0.2F + let * 0.4F);
                rod.mix(grip, down * (1 - let));
                rod.heat = Math.max(rod.heat, Ease.part(s, 8, InvarBlaze.PULLED) * (1 - let) * 0.8F);
            }
            busy = Math.max(busy, down * (1 - let));
        }
        now.pose.head().move(0, busy * 1.5F, 0);
        now.blend = 5;
    }

    /** Somebody who is just being made: what will be its rods waits above it, and all of it is hot. */
    static void forged(LivingEntity mob, Moment now) {
        float heat = Forged.heat(mob, now.partialTick), lift = (float) Forged.lift(mob, now.partialTick) * 16 / SMALL;
        if (heat <= 0) return;
        for (int i = 0; i < now.pose.rods; i++) now.pose.rod(i).at.y -= lift;
        now.pose.heat(Ease.smooth(heat));
    }

    // What is not a part of them

    private static Vec3 eyes(LivingEntity mob, double ahead, float partialTick) {
        return new Vec3(0, 1.09F, 0).add(mob.getViewVector(partialTick).scale(ahead));
    }

    static void extras(InvarFlicker flicker, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float t = flicker.moves().ticks(partialTick);
        if (flicker.moves().is(Move.ETCH)) carving(flicker, partialTick, age, poseStack, buffers);
        if (flicker.moves().is(Move.SPARK)) Light.glow(poseStack, buffers, eyes(flicker, 0.6, partialTick), 0.9F, Metal.INVAR.core, Ease.hit(t, Flint.STRIKE, 5));
        if (flicker.moves().is(Move.EXAMINE) && flicker.moves().phase() == 1) {
            Metal copied = flicker.copied(flicker.activeRod());
            Light.glow(poseStack, buffers, eyes(flicker, 0.62, partialTick), 1.5F, copied == null ? Metal.INVAR.flame : copied.flame, Ease.hit(t, InvarFlicker.CHANGE, 12));
        }
        Imitation what = flicker.moves().is(Move.MIMIC) ? flicker.imitation() : null;
        if (what == null) return;
        float charge = Ease.part(t, 3, what.act) * (t < what.act ? 1 : 0), flash = Ease.hit(t, what.act, 6);
        int color = what.metal.flame, core = what.metal.core;
        switch (what) {
            case WHIRL -> Extras.trails(poseStack, buffers, flicker.spinner(), 1, LeadFlicker.armRadius(flicker.spinner().pace()) * SMALL / 16, 0.79F, partialTick);
            case BEAM -> {
                Vec3 from = eyes(flicker, 0.32, partialTick);
                Light.glow(poseStack, buffers, from, charge * charge * 0.8F, color, 0.9F);
                Light.beam(poseStack, buffers, from, flicker.beamEnd(partialTick), 0.06F, color, 0xFFFFFF, flicker.beamPower(partialTick), age);
            }
            case MOTE -> {
                Vec3 at = new Vec3(0, flicker.getBbHeight() + 0.75, 0);
                if (t < what.act) Light.flare(poseStack, buffers, at, charge * 0.32F, color, 0xFFFFE8, age);
                else Light.glow(poseStack, buffers, at, 1, core, flash);
            }
            case SHOT -> {
                Vec3 at = eyes(flicker, 0.8, partialTick);
                if (t < what.act) Light.flare(poseStack, buffers, at, charge * 0.24F, color, core, age);
                else Light.glow(poseStack, buffers, at, 1.1F, core, flash);
            }
            case SPIKE -> {
                if (t >= what.act) return;
                float size = Ease.over(t, 5, 16) * 0.75F;
                Vec3 look = flicker.getViewVector(partialTick), at = new Vec3(0, flicker.getBbHeight() + 0.45, 0).subtract(look.scale(Ease.smooth(t, 9, what.act - 1) * 0.16));
                Extras.spike(poseStack, buffers, at, look, size);
            }
            case BOLT -> {
                Vec3 at = eyes(flicker, 0.78, partialTick);
                if (t < what.act) Light.flare(poseStack, buffers, at, charge * charge * 0.3F, color, 0xFFFFFF, age);
                else Light.glow(poseStack, buffers, at, 1.2F, core, flash);
            }
            case STRIKE -> {
                float out = CopperMotions.thrust(t, what.act, what.act + 12), away = (1 - Ease.smooth(t, what.act + 10, what.act + 14)) * Ease.part(t, what.act - 3, what.act);
                TinMotions.Place rod = TinMotions.place(flicker, flicker.activeRod(), partialTick);
                if (rod == null || out < 0.05F) return;
                Vec3 from = new Vec3(0, flicker.getBbHeight() / 2, 0).add(flicker.getViewVector(partialTick).scale(0.3)), to = rod.at().subtract(flicker.getPosition(partialTick));
                // Blue on the way out, red on the way back.
                Tether.draw(poseStack, buffers, from, to, flicker.getId(), age, t < what.act + 2 ? 0 : 1, away * 0.8F);
            }
            case PARRY -> Light.glow(poseStack, buffers, eyes(flicker, 0.6, partialTick), 1.2F, core, Ease.hit(t, 0, 6));
            case RIPOSTE -> {
                Light.star(poseStack, buffers, eyes(flicker, 0.6, partialTick), 1 + (int) (Ease.hit(t, 0, 6) * 5), color, 0xFFFFFF, Ease.hit(t, 0, 6));
                Vec3 from = new Vec3(0, flicker.getBbHeight() / 2, 0), way = flicker.way().subtract(from);
                MithrilMotions.thrust(poseStack, buffers, from, way.normalize(), (float) way.length(), t - what.act);
            }
            case CHIRP -> UraniumMotions.light(poseStack, buffers, UraniumMotions.meeting(15), t < what.act ? what.act - t : 100, t < what.act ? 100 : t - what.act);
            case WALL -> Light.glow(poseStack, buffers, eyes(flicker, 0.6, partialTick).add(0, -0.6, 0), 1.3F, color, flash);
            default -> {
            }
        }
    }

    static void extras(InvarBlaze blaze, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float t = blaze.moves().ticks(partialTick);
        if (blaze.moves().is(Move.SPARK)) Light.glow(poseStack, buffers, new Vec3(0, 1.5, 0).add(blaze.getViewVector(partialTick).scale(0.7)), 1.1F, Metal.INVAR.core, Ease.hit(t, Flint.STRIKE, 5));
        if (blaze.moves().is(Move.SMITH)) drawWeapon(blaze, t, partialTick, age, poseStack, buffers);
        if (!blaze.moves().is(Move.BROOD)) return;
        // The fire in the middle, until there is somebody in it.
        float work = Ease.part(t, InvarBlaze.CLOSED - 8, InvarBlaze.HATCH), made = Ease.hit(t, InvarBlaze.HATCH, 14);
        Vec3 at = new Vec3(0, 0.45, 0);
        if (t < InvarBlaze.HATCH) {
            Light.glow(poseStack, buffers, at, work * (1.2F + 0.12F * Mth.sin(age * 1.7F)), Metal.INVAR.flame, 0.85F);
            Light.flare(poseStack, buffers, at, work * work * 0.42F, Metal.INVAR.flame, 0xFFFFFF, age);
        } else Light.glow(poseStack, buffers, at, 2.6F, 0xFFFFFF, made);
    }
}

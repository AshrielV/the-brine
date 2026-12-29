package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.client.music.Jukeboxes;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the brass ones hop, play their instruments, and nod to the music. */
final class BrassMotions {
    /** Where the motion keeps how fast it rises, how deep it nods, to which side, and how loud it sings. The blaze uses none of the lower ones for anything else. */
    private static final int RISE = 3, NOD = 4, SWAY = 5, SING = 6;

    private BrassMotions() {
    }

    private static float around(Pose.Part part) {
        return (float) Mth.atan2(part.at.z, part.at.x);
    }

    /** Leans the upper end of a rod away from the middle, on top of what it does already. */
    private static void tilt(Pose.Part part, float around, float angle) {
        part.turn.premul(new Quaternionf().rotationAxis(angle, -Mth.sin(around), 0, Mth.cos(around)));
    }

    private static void push(Pose.Part part, float around, float out, float y) {
        part.move(Mth.cos(around) * out, y, Mth.sin(around) * out);
    }

    /** Hangs from its upper end, and its lower one swings outwards by this angle. */
    private static void swing(Pose.Part part, float around, float angle) {
        push(part, around, Mth.sin(angle) * 4, Mth.cos(angle) * 4 - 4);
        tilt(part, around, -angle);
    }

    // The music

    /** Everything of it goes along with the beat: down with each of them, and to one side after the other. */
    private static void nod(LivingEntity mob, Moment now, float much) {
        Jukeboxes.Groove groove = now.move == Move.NONE ? Jukeboxes.groove(mob) : null;
        float phase = 0, side = 0;
        if (groove != null) {
            phase = (float) (groove.beat() - Math.floor(groove.beat()));
            side = ((long) Math.floor(groove.beat()) & 1) == 0 ? 1 : -1;
        }
        // At the beat it is all the way down.
        float dip = now.motion.follow(NOD, groove == null ? 0 : (float) Math.pow(0.5 + 0.5 * Math.cos(phase * Mth.TWO_PI), 1.5) * (0.75F + 0.35F * groove.loud()), 1.4F);
        float sway = now.motion.follow(SWAY, side, 0.28F);
        if (Math.abs(dip) < 0.002F && Math.abs(sway) < 0.002F) return;
        Vector3f lean = now.aimed(sway * 1.1F, 0, -dip * 1.2F);
        now.pose.head().move(lean.x * much, dip * 2.6F * much, lean.z * much).turn.mul(new Quaternionf().rotationXYZ(dip * 0.32F * much, 0, sway * 0.13F * much));
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod), turn = (i / 4 & 1) == 0 ? 1 : -1;
            push(rod, around, dip * 0.9F * turn * much, (i & 1) == 0 ? -dip * 1.5F * much : dip * 0.8F * much);
            tilt(rod, around, dip * 0.12F * turn * much);
        }
    }

    // The Flicker

    static void flicker(BrassFlicker flicker, Moment now) {
        hop(flicker, now);
        nod(flicker, now, 1);
        switch (now.move) {
            case CHIME -> chime(now);
            case FLUTE -> flute(now);
            case WHISTLE -> whistle(now);
            // As the zinc Flicker on top of it would.
            case ZIP -> ZincMotions.dart(now);
            default -> {
            }
        }
    }

    /** Its rods are a little late: they hang behind on its way up, and fly apart on its way down. */
    private static void hop(BrassFlicker flicker, Moment now) {
        float rise = now.motion.follow(RISE, Mth.clamp((float) (flicker.getY() - flicker.yo), -0.4F, 0.4F), 0.7F);
        if (Math.abs(rise) < 0.002F) return;
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod), late = i < 4 ? 5 : 9;
            push(rod, around, -rise * 5, rise * late);
            tilt(rod, around, -rise * 0.9F);
        }
        now.pose.head().move(0, -rise * 5, 0).stretch = 1 + Math.abs(rise) * 0.35F;
    }

    /** How far a rod swings out this long after the head has touched it. */
    private static float ringing(float since) {
        return since <= 0 ? 0 : Mth.sin(since * 0.78F) * (float) Math.exp(-since * 0.13F);
    }

    private static void chime(Moment now) {
        float t = now.ticks, into = t - BrassFlicker.DIP, all = BrassFlicker.ROUND * BrassFlicker.ROUNDS;
        float down = Ease.smooth(t, 0, BrassFlicker.DIP) * (1 - Ease.smooth(t, BrassFlicker.CHIME_END - 9, BrassFlicker.CHIME_END - 1));
        float run = Ease.smooth(t, BrassFlicker.DIP - 3, BrassFlicker.DIP + 1) * (1 - Ease.smooth(into, all, all + 4)), head = BrassFlicker.round(Mth.clamp(into, 0, all));
        for (int i = 0; i < 8; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod);
            // Straight down like chimes, with room for the head between them.
            rod.turn.slerp(new Quaternionf(), down);
            push(rod, around, down * (i < 4 ? 1.2F : 3), down * (i < 4 ? 1.5F : -0.5F));
            float first = Mth.positiveModulo(around, Mth.TWO_PI) / Mth.TWO_PI * BrassFlicker.ROUND, swing = 0, touch = 0;
            for (int round = 0; round < BrassFlicker.ROUNDS; round++) {
                float since = into - first - round * BrassFlicker.ROUND;
                swing += ringing(since);
                touch = Math.max(touch, Ease.hit(since, 0, 5));
            }
            swing(rod, around, swing * 0.78F);
            rod.heat = Math.max(rod.heat, touch * 0.8F);
        }
        Pose.Part part = now.pose.head();
        part.move(Mth.cos(head) * run * 3.6F, down * 8.5F, Mth.sin(head) * run * 3.6F);
        tilt(part, head, run * 0.3F);
        now.blend = 3;
    }

    private static void flute(Moment now) {
        float t = now.ticks, up = Ease.over(t, 0, BrassFlicker.RAISED) * (1 - Ease.smooth(t, BrassFlicker.FLUTE_END - 8, BrassFlicker.FLUTE_END - 1)), held = Mth.clamp(up, 0, 1), into = t - BrassFlicker.RAISED, beat = 0, side = 0;
        for (int pop = 0; pop < BrassFlicker.POPS; pop++) {
            float since = into - pop * BrassFlicker.POP;
            if (since < -1 || since > 9) continue;
            Pose.Part pipe = now.pose.rod(BrassFlicker.pipe(pop));
            float lift = Ease.over(since, -0.5F, 1.5F) * (1 - Ease.smooth(since, 2.5F, 8));
            pipe.move(0, -lift * 4.2F, 0);
            pipe.heat = Math.max(pipe.heat, lift * 0.75F);
            beat = Math.max(beat, Ease.hit(since, 0, BrassFlicker.POP));
            if (since >= 0 && since < BrassFlicker.POP) side = (pop & 1) == 0 ? 1 : -1;
        }
        for (int i = 0; i < 4; i++) {
            Pose.Part pipe = now.pose.rod(i);
            pipe.turn.slerp(new Quaternionf(), held);
            push(pipe, around(pipe), -held * 0.4F, -up * 6);
        }
        float sway = now.motion.follow(SWAY, side, 0.3F) * held;
        now.pose.head().move(0, beat * 0.9F + held * 0.8F, 0).turn.mul(new Quaternionf().rotationXYZ(beat * 0.08F - held * 0.1F, 0, sway * 0.12F));
        for (int i = 4; i < 8; i++) {
            Pose.Part rod = now.pose.rod(i);
            push(rod, around(rod), beat * 0.7F, -beat * 0.8F);
        }
        now.blend = 3;
    }

    private static void whistle(Moment now) {
        float t = now.ticks, end = BrassFlicker.WHISTLE_END - 5, crouch = Mth.sin(Mth.PI * Ease.part(t, 0, 3)), up = Ease.over(t, 2, BrassFlicker.BLOW + 1) * (1 - Ease.smooth(t, end, end + 4));
        float blow = Ease.smooth(t, BrassFlicker.BLOW - 1, BrassFlicker.BLOW) * (1 - Ease.smooth(t, end - 3, end)), shrill = Mth.sin(now.age * 4.1F) * blow;
        Pose.Part head = now.pose.head();
        Vector3f back = now.aimed(0, 0, blow * 0.9F);
        head.move(shrill * 0.22F + back.x, crouch * 2 - up * 8.5F, back.z).turn.mul(new Quaternionf().rotationXYZ(-blow * 0.16F, 0, shrill * 0.03F));
        head.stretch = 1 + up * 0.08F + shrill * 0.03F;
        head.heat = Math.max(head.heat, blow * 0.45F);
        for (int i = 0; i < 8; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod);
            // They let go of the head, and shiver.
            push(rod, around, up * (i < 4 ? 1.4F : 0.8F) + shrill * 0.25F, crouch * 1.5F + up * 0.8F);
            tilt(rod, around, up * 0.24F);
        }
        now.blend = 1.5F;
    }

    static void extras(BrassFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = flicker.moves().ticks(partialTick);
        Extras.streak(flicker, partialTick, poseStack, buffers);
        if (flicker.moves().is(Move.WHISTLE)) {
            Vec3 look = flicker.getViewVector(partialTick), mouth = flicker.mouth().subtract(flicker.position());
            float end = BrassFlicker.WHISTLE_END - 6;
            Light.star(poseStack, buffers, mouth.add(look.scale(0.08)), Math.round(Ease.hit(t, BrassFlicker.BLOW, 7) * 6), Metal.BRASS.flame, 0xFFFFFF, 1);
            for (float start = BrassFlicker.BLOW; start < end; start += 3) {
                float age = (t - start) / 10;
                if (age > 0 && age < 1) Light.ring(poseStack, buffers, mouth.add(look.scale(0.15 + age * 2.6)), look, 0.1F + age * 0.75F, 0.05F + age * 0.08F, Metal.BRASS.flame, (1 - age) * (1 - age) * 0.8F);
            }
        } else if (flicker.moves().is(Move.CHIME)) {
            float ring = Ease.part(t, BrassFlicker.DIP + BrassFlicker.ROUND, BrassFlicker.DIP + BrassFlicker.ROUND + 14);
            if (ring > 0) Light.pixelRing(poseStack, buffers, new Vec3(0, 0.6, 0), 0.6F + ring * 1.9F, 0.9F, Metal.BRASS.flame, Metal.BRASS.core, (1 - ring) * 0.85F);
        }
    }

    // The blaze

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    static void blaze(BrassBlaze blaze, Moment now) {
        nod(blaze, now, 1.25F);
        sing(blaze, now);
        switch (now.move) {
            case BELL -> bell(now);
            case HARP -> harp(now);
            case THRUM -> thrum(now);
            case ZIP -> ZincMotions.dart(now);
            default -> {
            }
        }
    }

    /** Lifts its head and opens up its upper rods like a choir its mouths, the louder the wider. */
    private static void sing(BrassBlaze blaze, Moment now) {
        Jukeboxes.Groove groove = now.move == Move.NONE ? Jukeboxes.groove(blaze) : null;
        float loud = now.motion.follow(SING, groove == null ? 0 : 0.25F + 0.75F * groove.loud(), 0.35F);
        if (loud < 0.01F) return;
        now.pose.head().move(0, -loud * 1.4F, 0).turn.mul(new Quaternionf().rotationX(-loud * 0.3F));
        now.pose.head().heat = Math.max(now.pose.head().heat, loud * 0.25F);
        for (int i = 0; i < 4; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod);
            push(rod, around, loud * 1.6F, -loud * 1.2F);
            tilt(rod, around, loud * 0.42F);
            rod.heat = Math.max(rod.heat, loud * loud * 0.5F);
        }
    }

    /** The upper rods fly far out, strike its head all at once, and are carried away by that while they still ring. */
    private static void bell(Moment now) {
        float t = now.ticks, out = Ease.smooth(t, 0, BrassBlaze.OUT), strike = Ease.in(t, BrassBlaze.OUT, BrassBlaze.CLANG), hit = Ease.hit(t, BrassBlaze.CLANG, 18), drift = Ease.out(t, BrassBlaze.CLANG, BrassBlaze.TURN), back = Ease.smooth(t, BrassBlaze.TURN, BrassBlaze.BELL_END - 1);
        float ringing = t < BrassBlaze.CLANG ? 0 : 1 - Ease.part(t, BrassBlaze.CLANG, BrassBlaze.BELL_END - 4), aim = now.headYaw;
        for (int i = 0; i < 4; i++) {
            Pose.Part rod = now.pose.rod(i);
            // One for each edge of its head.
            float around = Mth.PI / 4 + i * Mth.HALF_PI - aim + drift * 0.9F, radius = Mth.lerp(strike, 9 + out * 10, 6.2F) + drift * 9;
            float shiver = Mth.sin(now.age * 7.3F + i * 1.9F) * ringing, y = Mth.lerp(strike, 2 - out * 3, 0) + drift * 0.6F;
            Pose.Part held = part().at(Mth.cos(around) * radius - Mth.sin(around) * shiver * 0.9F, y, Mth.sin(around) * radius + Mth.cos(around) * shiver * 0.9F);
            // Laid back before the blow, and thrown back by it.
            held.lean(around, (out * (1 - strike) * 0.75F) + hit * 0.45F + shiver * 0.07F);
            rod.mix(held, Math.min(out * 1.5F, 1) * (1 - back));
            rod.stretch = 1 + out * (1 - back) * 0.12F;
            rod.heat = Math.max(rod.heat, Math.max(out * (1 - strike) * 0.35F, Math.max(hit, ringing * 0.45F)));
        }
        for (int i = 4; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod), late = Ease.hit(t, BrassBlaze.CLANG + i / 4 * 1.5F, 10), pull = out * (1 - strike);
            push(rod, around, late * 4 - pull * 0.8F, 0);
            tilt(rod, around, late * 0.5F);
            rod.heat = Math.max(rod.heat, late * 0.6F);
        }
        Pose.Part head = now.pose.head();
        float shiver = Mth.sin(now.age * 8.1F) * hit;
        Vector3f shake = now.aimed(shiver * 1.5F, 0, 0);
        head.move(shake.x, out * (1 - strike) * -1.4F, shake.z).turn.mul(new Quaternionf().rotationXYZ(out * (1 - strike) * -0.22F, 0, shiver * 0.16F));
        head.size = 1 + hit * 0.12F * Mth.cos(now.age * 6.7F);
        head.heat = Math.max(head.heat, Math.max(hit, ringing * 0.3F));
        now.blend = 3;
    }

    /** Its head sinks in between the rods, which whirl around it and are plucked by its edges. */
    private static void harp(Moment now) {
        float t = now.ticks, into = t - BrassBlaze.DIP, all = BrassBlaze.PLUCK * BrassBlaze.PLUCKS;
        float down = Ease.smooth(t, 0, BrassBlaze.DIP) * (1 - Ease.smooth(t, BrassBlaze.HARP_END - 9, BrassBlaze.HARP_END - 1)), aim = now.headYaw;
        // It gets going and slows down again without a jerk.
        float run = into <= all ? Math.max(into, 0) : all + (float) (3 * (1 - Math.exp(-(into - all) / 3))), whirl = BrassBlaze.whirl(into <= 0 ? Math.max(into, -4) * 0.4F : run), playing = Ease.smooth(into, -2, 2) * (1 - Ease.smooth(into, all, all + 3));
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = i * Mth.TWO_PI / MetalBlaze.RODS + whirl - aim;
            // How far behind the last edge of the head it is, as a part of the way to the next one.
            float past = Mth.positiveModulo(around + aim - Mth.PI / 4, Mth.HALF_PI) / Mth.HALF_PI, pluck = (float) Math.exp(-past * 5) * playing, shiver = Mth.sin(now.age * 9.4F + i * 2.1F) * (0.25F + pluck) * playing;
            float radius = 6.6F + pluck * 1.7F;
            Pose.Part string = part().at(Mth.cos(around) * radius - Mth.sin(around) * shiver * 0.8F, 8 + (i % 3 - 1) * 1.1F, Mth.sin(around) * radius + Mth.cos(around) * shiver * 0.8F).lean(around, pluck * 0.2F);
            string.stretch = 1.35F;
            rod.mix(string, down);
            rod.heat = Math.max(rod.heat, pluck * 0.9F * down);
        }
        Pose.Part head = now.pose.head();
        head.move(0, down * 8, 0).turn.slerp(new Quaternionf().rotationY(aim).rotateX(0.12F), down * 0.8F);
        head.heat = Math.max(head.heat, playing * (0.15F + 0.2F * Mth.sin(into * Mth.TWO_PI / BrassBlaze.PLUCK)));
        now.blend = 4;
    }

    /** All of it stands still, except that it shakes so fast that one can hardly see it. */
    static void thrum(Moment now) {
        float hum = hum(now.phase, now.ticks);
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod), fast = now.age * 11.3F + i * 2.3F;
            float shiver = Mth.sin(fast) * hum;
            rod.move(-Mth.sin(around) * shiver * 1.5F, Mth.cos(fast * 1.27F) * hum * 0.5F, Mth.cos(around) * shiver * 1.5F);
            rod.turn.premul(new Quaternionf().rotationAxis(shiver * 0.16F, Mth.cos(around), 0, Mth.sin(around)));
            rod.stretch = 1 + hum * 0.1F;
            rod.heat = Math.max(rod.heat, hum * (0.55F + 0.35F * Mth.sin(now.age * 0.8F + i / 4 * 1.4F)));
        }
        Pose.Part head = now.pose.head();
        Vector3f lean = now.aimed(Mth.sin(now.age * 9.7F) * hum * 0.45F, 0, -hum * 1.4F);
        head.move(lean.x, hum * 0.9F, lean.z).turn.mul(new Quaternionf().rotationX(hum * 0.14F));
        head.heat = Math.max(head.heat, hum * 0.5F);
        now.blend = 1;
    }

    /** How hard it shakes. */
    private static float hum(int phase, float ticks) {
        return switch (phase) {
            case 0 -> 0.45F * Ease.in(ticks, 0, BrassBlaze.TIGHTEN);
            case 1 -> 0.45F + 0.55F * Ease.smooth(ticks, 0, 5);
            default -> 1 - Ease.smooth(ticks, 0, BrassBlaze.QUIET);
        };
    }

    static void extras(BrassBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = blaze.moves().ticks(partialTick);
        switch (blaze.moves().current()) {
            case BELL -> {
                float flash = Ease.hit(t, BrassBlaze.CLANG, 9);
                Light.star(poseStack, buffers, new Vec3(0, 1.5, 0).add(blaze.getViewVector(partialTick).scale(0.45)), Math.round(flash * 14), Metal.BRASS.flame, 0xFFFFFF, flash * 1.4F);
                // The alarm, which spreads as far as one can see.
                for (int wave = 0; wave < 3; wave++) {
                    float age = (t - BrassBlaze.CLANG - wave * 5) / 26;
                    if (age > 0 && age < 1) Light.ring(poseStack, buffers, new Vec3(0, 1.5, 0), new Vec3(0, 1, 0), 0.5F + age * 17, 0.12F + age * 0.4F, Metal.BRASS.flame, (1 - age) * (0.8F - wave * 0.2F));
                }
            }
            case HARP -> {
                float into = t - BrassBlaze.DIP, pluck = into > 0 && into < BrassBlaze.PLUCK * BrassBlaze.PLUCKS ? Ease.hit(into % BrassBlaze.PLUCK, 0, BrassBlaze.PLUCK) : 0;
                Light.glow(poseStack, buffers, new Vec3(0, 1, 0), 1.6F + pluck * 0.6F, Metal.BRASS.flame, pluck * 0.45F);
            }
            case THRUM -> hum(blaze, blaze.victim(), partialTick, poseStack, buffers);
            case ZIP -> Extras.streak(blaze, partialTick, poseStack, buffers);
            default -> {
            }
        }
    }

    /** Where the rods seem to be as well while they shake, and the waves on their way to whoever has to listen. */
    static <T extends LivingEntity & MetalMob> void hum(T mob, @Nullable LivingEntity victim, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = mob.moves().ticks(partialTick), hum = hum(mob.moves().phase(), t);
        int color = mob.metal().flame, core = mob.metal().core;
        Vec3 origin = mob.getPosition(partialTick);
        for (int i = 0; i < (mob instanceof MetalBlaze ? MetalBlaze.RODS : FlickerMotions.RODS); i++) {
            TinMotions.Place rod = TinMotions.place(mob, i, partialTick);
            if (rod == null || mob instanceof CopperMob copper && copper.loans().isOut(i)) continue;
            Vec3 at = rod.at().subtract(origin), along = new Vec3(rod.turn().transform(new Vector3f(0, 0.27F, 0))), side = new Vec3(-at.z, 0, at.x).normalize();
            for (int ghost = -2; ghost <= 2; ghost++) {
                if (ghost == 0) continue;
                Vec3 off = at.add(side.scale(ghost * 0.075 * hum));
                Light.bar(poseStack, buffers, off.subtract(along), off.add(along), 0.09F, color, hum * (Math.abs(ghost) == 1 ? 0.3F : 0.14F), true);
            }
        }
        if (victim == null || mob.moves().phase() != 1) return;
        Vec3 from = new Vec3(0, mob.getBbHeight() * 0.72, 0), to = victim.getPosition(partialTick).subtract(origin).add(0, victim.getEyeHeight(), 0), way = to.subtract(from);
        double length = way.length();
        if (length < 0.5) return;
        Vec3 ahead = way.scale(1 / length);
        float time = mob.tickCount + partialTick;
        // They leave wide and close in on the head of that one.
        int waves = Mth.ceil(Light.length(way) / 1.4F);
        for (int i = 0; i < waves; i++) {
            float share = Mth.positiveModulo((i + time * 0.32F) / waves, 1);
            if (t * 0.45F < share * length) continue;
            float strength = Mth.sin(Mth.PI * Math.min(share * 1.1F, 1)) * 0.5F + 0.12F;
            Light.ring(poseStack, buffers, from.add(way.scale(share)), ahead, Mth.lerp(share, 0.75F, 0.32F) + Mth.sin(time * 5 + i) * 0.03F, 0.07F, color, strength);
        }
        float pulse = (time * 0.4F) % 1;
        if (t * 0.45F > length) Light.pixelRing(poseStack, buffers, to, 0.45F + pulse * 0.4F, 0.8F, color, core, 1 - pulse);
    }
}

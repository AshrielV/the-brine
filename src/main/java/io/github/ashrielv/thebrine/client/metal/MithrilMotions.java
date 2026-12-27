package io.github.ashrielv.thebrine.client.metal;

import net.minecraftforge.event.TickEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.MithrilFlicker;
import io.github.ashrielv.thebrine.metal.MithrilGuard;
import io.github.ashrielv.thebrine.metal.MithrilMob;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the mithril ones move, and what lights up around them. The Flicker holds a rod like a rapier and another one like a dagger, the blaze makes a lance of five. */
public final class MithrilMotions {
    private static final float HEAD = 4, FLICKER = 0.875F;
    /** Where the motion keeps how ready it is, and which way it goes. */
    private static final int READY = 3, WAY = 4;
    /** The rod that beats blows aside. */
    private static final int DAGGER = 2;
    /** How many rods the lance is made of. */
    private static final int LANCE = 5;
    private static final float CHEST = Moment.FEET - (float) MithrilBlaze.GRIP * 16;

    private MithrilMotions() {
    }

    private static Pose.Part part(int hot) {
        return new Pose(1, hot).rod(0);
    }

    // The Flicker

    static void flicker(MithrilFlicker flicker, Moment now) {
        MithrilGuard guard = flicker.guard();
        float slack = guard.slack(now.partialTick), ready = Ease.smooth(now.motion.approach(READY, flicker.isAggressive() && !flicker.isDoused() ? 1 : 0, 0.12F)) * (1 - slack);
        if (ready > 0) fence(now, ready);
        switch (now.move) {
            case JAB -> stab(now, MithrilFlicker.JAB, MithrilFlicker.JAB_END, flicker.far());
            case RIPOSTE -> stab(now, MithrilFlicker.RIPOSTE, MithrilFlicker.RIPOSTE_END, flicker.far());
            case SIDESTEP -> {
                // Everything but the rapier is late.
                float rush = 1 - Ease.smooth(now.ticks, MithrilFlicker.DASH - 1, MithrilFlicker.DASH_END);
                Vector3f way = new Vector3f(-now.lagX, 0, -now.lagZ);
                Quaternionf tilt = tilt(way, 0.09F * way.length() * rush);
                for (int i = 1; i < FlickerMotions.RODS; i++) {
                    float late = (i < 4 ? 0.5F : 0.95F) * rush;
                    now.pose.rod(i).move(now.lagX * late, 0, now.lagZ * late).turn.premul(tilt);
                    now.pose.rod(i).stretch = 1 + 0.12F * rush;
                }
                now.pose.head().move(way.x * 0.3F * rush, 0.6F * rush, way.z * 0.3F * rush).turn.premul(new Quaternionf().slerp(tilt, 0.5F));
                now.blend = 2;
            }
            default -> {
            }
        }
        parry(guard, now, 8.5F, HEAD + 3.5F, 1);
        droop(guard, now, slack);
    }

    /** Leans the upper end of something in this direction. */
    private static Quaternionf tilt(Vector3f way, float angle) {
        return way.lengthSquared() < 0.01F ? new Quaternionf() : new Quaternionf().rotationAxis(angle, new Vector3f(-way.z, 0, way.x).normalize());
    }

    /** On its toes, the rapier ahead, the dagger in the other hand, and two rods raised behind it. */
    private static void fence(Moment now, float ready) {
        float hop = Math.abs(Mth.sin(now.age * 0.3F)), sway = Mth.sin(now.age * 0.15F) * 1.2F, point = now.age * 0.21F;
        held(now, 0, ready, new Vector3f(-5.5F, 4.5F - hop * 0.7F, -8 + sway), new Vector3f(0.14F + 0.05F * Mth.sin(point), -0.2F + 0.05F * Mth.cos(point), -1)).stretch = 1 + 0.25F * ready;
        held(now, DAGGER, ready, new Vector3f(5.6F, 4 - hop * 0.6F, -5.5F + sway * 0.7F), new Vector3f(-0.45F, -1, -0.45F));
        held(now, 1, ready, new Vector3f(-6.5F, 0.5F - hop * 0.5F, 6), new Vector3f(-0.5F, -0.9F, 0.55F));
        held(now, 3, ready, new Vector3f(6.5F, -1.5F - hop * 0.9F, 6), new Vector3f(0.55F, -1, 0.3F));
        for (int i = 4; i < FlickerMotions.RODS; i++) now.pose.rod(i).move(0, -hop * 1.1F * ready, 0);
        now.pose.head().move(0, (0.8F - hop * 0.9F) * ready, 0);
    }

    /** Puts a rod of a Flicker somewhere, seen from its head. */
    private static Pose.Part held(Moment now, int rod, float share, Vector3f at, Vector3f way) {
        at = now.aimed(at.x, at.y, at.z);
        way = now.aimed(way.x, way.y, way.z);
        return now.pose.rod(rod).mix(part(1).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), share);
    }

    /** Back, and out in a straight line, with all of it behind that. */
    static void stab(Moment now, int hit, int end, float far) {
        float t = now.ticks, back = Ease.smooth(t, 0, hit - 2) * (1 - Ease.in(t, hit - 2.2F, hit)), out = Ease.in(t, hit - 2.2F, hit) * (1 - Ease.smooth(t, hit + 2.5F, end));
        float held = Math.min(1, Ease.smooth(t, 0, 2)) * (1 - Ease.smooth(t, end - 4, end)), stretch = 1.25F + 0.75F * out;
        float ahead = Mth.lerp(out, 8.5F - back * 6, far * 16 / FLICKER - 4 * stretch);
        Pose.Part rapier = held(now, 0, held, new Vector3f(-4 + 3 * out, 4 - 2 * out, -ahead), new Vector3f(0.05F * (1 - out), -0.06F, -1));
        rapier.stretch = stretch;
        rapier.heat = Math.max(out * 0.85F, back * 0.4F);
        Vector3f lunge = now.aimed(0, 0, back * 2 - out * 5);
        now.pose.head().move(lunge.x, lunge.y * 0.5F + out, lunge.z).turn.mul(new Quaternionf().rotationZ(out * 0.16F - back * 0.1F));
        // The others swing back, so that it does not fall over.
        for (int i : new int[]{1, 3}) {
            Vector3f swing = now.aimed(0, -1.5F * out, 4.5F * out - back * 2);
            now.pose.rod(i).move(swing.x, swing.y, swing.z).turn.premul(tilt(now.aimed(0, 0, 1), 0.6F * out));
        }
        for (int i = 4; i < FlickerMotions.RODS; i++) {
            Vector3f legs = now.aimed(0, 0, (i & 1) == 0 ? -4 * out : 3.5F * out);
            now.pose.rod(i).move(legs.x, 0, legs.z);
        }
        now.blend = hit < 5 ? 1.5F : 3;
    }

    // Both

    /** One rod goes across to where the blow comes from, too fast to see. */
    private static void parry(MithrilGuard guard, Moment now, float radius, float height, int hot) {
        float t = guard.struck(now.partialTick);
        if (t >= 11) return;
        float swing = Ease.out(t, 0, 4), up = Ease.part(t, 0, 0.8F) * (1 - Ease.smooth(t, 5, 11)), around = now.inWorld(guard.bearing()) + Mth.lerp(swing, -0.75F, 0.45F);
        float x = Mth.cos(around), z = Mth.sin(around), tip = Mth.lerp(swing, -1.25F, 0.8F), hit = Ease.hit(t, 0.5F, 8);
        Pose.Part rod = now.pose.rod(DAGGER).mix(part(hot).at(x * radius, height - swing * 2, z * radius).point(-z * Mth.sin(tip) + x * 0.15F, -Mth.cos(tip), x * Mth.sin(tip) + z * 0.15F), up);
        rod.size = 1 + 0.2F * up;
        rod.stretch = 1 + 0.35F * up;
        rod.heat = Math.max(rod.heat, hit);
        // It gives way a little, but does not lose its place.
        for (Pose.Part part : now.pose.parts) if (part != rod) part.move(-x * hit * 1.4F, 0, -z * hit * 1.4F);
    }

    /** With a broken guard the rods hang down and still ring from the blow, louder and softer in turns. */
    private static void droop(MithrilGuard guard, Moment now, float slack) {
        float since = guard.since(now.partialTick);
        boolean broken = guard.isBroken();
        if (!broken && slack <= 0) {
            // Back, and they snap into place.
            float pop = Ease.hit(since, 0, 9);
            if (pop <= 0) return;
            for (int i = 0; i < now.pose.rods; i++) {
                Pose.Part rod = now.pose.rod(i);
                Vector3f out = new Vector3f(rod.at.x, 0, rod.at.z);
                if (out.lengthSquared() > 0.01F) out.normalize(pop * 2.2F);
                rod.move(out.x, -pop, out.z).stretch *= 1 + 0.18F * pop;
                rod.heat = Math.max(rod.heat, pop * 0.8F);
            }
            return;
        }
        float left = broken ? 1 - Ease.part(since, 0, MithrilGuard.BROKEN) : 0, shock = broken ? Ease.hit(since, 0, 11) : 0;
        float ring = slack * (0.3F + 0.7F * left) * (0.55F + 0.45F * Mth.sin(now.age * 0.62F));
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            Vector3f out = new Vector3f(rod.at.x, 0, rod.at.z);
            if (out.lengthSquared() > 0.01F) out.normalize();
            float buzz = now.age * 3.3F + i * 1.7F;
            rod.move(out.x * (shock * 5 - slack) + Mth.sin(buzz) * 0.55F * ring, slack * (4 + i % 3) - shock * 4, out.z * (shock * 5 - slack) + Mth.cos(buzz * 0.93F) * 0.55F * ring);
            rod.turn.premul(tilt(out, slack * (0.28F + 0.14F * (i % 3)) + shock * 0.8F)).premul(new Quaternionf().rotationXYZ(Mth.sin(buzz * 1.1F) * 0.2F * ring, 0, Mth.cos(buzz) * 0.2F * ring));
            rod.heat = Math.max(rod.heat, shock);
        }
        now.pose.head().move(Mth.sin(now.age * 3.1F) * 0.3F * ring, slack * 1.8F, 0).turn.mul(new Quaternionf().rotationXYZ(slack * 0.22F - shock * 0.5F, 0, Mth.sin(now.age * 0.62F) * 0.15F * slack * left));
    }

    // The blaze

    static void blaze(MithrilBlaze blaze, Moment now) {
        MithrilGuard guard = blaze.guard();
        float slack = guard.slack(now.partialTick), waits = Ease.smooth(now.motion.approach(READY, now.move == Move.EN_GARDE ? 1 : 0, now.move == Move.IMPALE ? 0.5F : 0.11F)) * (1 - slack);
        if (waits > 0) enGarde(now, waits);
        switch (now.move) {
            case SWEEP -> sweep(blaze, now);
            case IMPALE -> impale(blaze, now);
            case BESTOW -> bestow(blaze, now);
            default -> {
            }
        }
        if (now.move != Move.IMPALE || now.phase == 0) parry(guard, now, 11, 5, -1);
        droop(guard, now, slack);
    }

    private static Pose.Part place(Moment now, float x, float y, float z, float wayX, float wayY, float wayZ) {
        Vector3f at = now.aimed(x, 0, z), way = now.aimed(wayX, wayY, wayZ);
        return part(-1).at(at.x, y, at.z).point(way.x, way.y, way.z);
    }

    /** Quite still: two rods are the blade that points at somebody, two are the arm behind it, six stand up behind its back like a fan, and two are its legs. */
    private static void enGarde(Moment now, float share) {
        float breath = Mth.sin(now.age * 0.11F), circle = now.age * 0.17F;
        Vector3f way = new Vector3f(0.3F + 0.07F * Mth.sin(circle), -0.16F + 0.07F * Mth.cos(circle), -1).normalize();
        // Every now and then a light runs along the blade: come on.
        float glint = Mth.positiveModulo(now.age, 34);
        for (int i = 0; i < 2; i++) {
            float along = 3 + i * 8;
            Pose.Part rod = now.pose.rod(i).mix(place(now, -8.5F + way.x * along, 7 + breath * 0.4F + way.y * along, -5 + way.z * along, way.x, way.y, way.z), share);
            rod.size = 1 - 0.12F * i * share;
            rod.heat = Ease.hit(glint, i * 2.5F, 7) * share * 0.9F;
        }
        now.pose.rod(2).mix(place(now, 8.5F, 3 + breath * 0.5F, 4.5F, 0.55F, -0.75F, 0.6F), share);
        now.pose.rod(3).mix(place(now, 11, -4 + breath * 0.8F, 6, -0.25F, -1, -0.35F), share);
        for (int i = 4; i < 10; i++) {
            float angle = (i - 6.5F) * (0.42F + 0.025F * breath), x = Mth.sin(angle), y = -Mth.cos(angle);
            now.pose.rod(i).mix(place(now, x * 11.5F, 7 + y * 10.5F, 8.5F - Math.abs(x) * 1.5F, x, y, 0.22F), share);
        }
        now.pose.rod(10).mix(place(now, -3.2F, 17 + breath * 0.4F, -2.5F, 0.12F, -1, 0.3F), share);
        now.pose.rod(11).mix(place(now, 3.4F, 17.5F + breath * 0.4F, 3.5F, -0.12F, -1, -0.35F), share);
        now.pose.head().move(0, breath * 0.3F * share, 0);
    }

    private static void sweep(MithrilBlaze blaze, Moment now) {
        float t = now.ticks;
        if (now.phase == 0) {
            // It winds itself up against the way that it is about to go.
            float coil = Ease.smooth(t, 0, MithrilBlaze.GATHER - 1), side = blaze.sweepSide();
            Vector3f back = now.aimed(-side, 0, 0.25F).normalize();
            for (int i = 0; i < MetalBlaze.RODS; i++) {
                float around = i * Mth.TWO_PI / MetalBlaze.RODS + now.age * 0.12F + coil * 1.5F * side, radius = 6.5F - i / 4;
                Pose.Part rod = now.pose.rod(i).mix(part(-1).at(back.x * 4 + Mth.cos(around) * radius, 3 + i / 4 * 5.5F, back.z * 4 + Mth.sin(around) * radius).lean(around, 0.2F), coil);
                rod.turn.premul(tilt(back, -0.5F * coil));
                rod.heat = coil * 0.65F;
            }
            now.pose.head().move(back.x * 2.5F * coil, 2 * coil, back.z * 2.5F * coil).turn.mul(new Quaternionf().rotationZ(0.3F * coil * side));
            now.shake(coil * coil * 0.3F);
            return;
        }
        float rush = now.phase == 1 ? Ease.over(t, 0, 3) : 1 - Ease.over(t, 0, MithrilBlaze.SETTLE);
        Vector3f way = now.local(blaze.position().subtract(blaze.xo, blaze.yo, blaze.zo), 1);
        if (way.lengthSquared() < 1 || now.phase == 2) way = now.aimed(blaze.sweepSide(), 0, 0);
        else way.normalize();
        // Not from one tick to the next.
        float yaw = now.motion.turn(WAY, (float) Mth.atan2(way.z, way.x), 0.7F);
        Vector3f ahead = new Vector3f(Mth.cos(yaw), Mth.clamp(way.y, -0.4F, 0.4F), Mth.sin(yaw)).normalize(), across = new Vector3f(-ahead.z, 0, ahead.x).normalize(), up = new Vector3f(ahead).cross(across);
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            // Three rings, one behind the other, that get narrower, and all of them twist.
            int ring = i / 4;
            float around = i * Mth.HALF_PI + ring * 0.6F + now.age * 0.55F, radius = 6.8F - ring * 2, behind = 3 + ring * 8.5F;
            Vector3f out = new Vector3f(across).mul(Mth.cos(around)).add(new Vector3f(up).mul(Mth.sin(around)));
            Pose.Part rod = now.pose.rod(i).mix(part(-1).at(out.x * radius - ahead.x * behind, 7 + out.y * radius - ahead.y * behind, out.z * radius - ahead.z * behind)
                    .point(ahead.x + out.x * 0.18F, ahead.y + out.y * 0.18F, ahead.z + out.z * 0.18F), Mth.clamp(rush, 0, 1));
            rod.stretch = 1 + 0.3F * rush;
            rod.heat = 0.5F * rush;
        }
        now.pose.head().move(ahead.x * 3 * rush, 2.5F * rush, ahead.z * 3 * rush).turn.premul(tilt(ahead, 0.35F * rush));
        now.blend = 2;
    }

    private static void impale(MithrilBlaze blaze, Moment now) {
        float t = now.ticks;
        boolean lets = now.phase > 2;
        // From its chest to whoever is on there.
        Vector3f way = now.phase == 0 ? now.aimed(0, 0, -(float) MithrilBlaze.LANCE * 16 * 0.85F) : now.local(blaze.hold(now.partialTick).subtract(0, MithrilBlaze.GRIP, 0), 1);
        float length = way.length(), number = now.phase == 2 ? t / MithrilBlaze.PULSE : 0, wave = (number - Mth.floor(number)) * MithrilBlaze.PULSE;
        way.normalize();
        float gathered = now.phase == 0 ? Ease.smooth(t, 0, 2.5F) : lets ? 1 - Ease.smooth(t, 2, 9) : 1;
        float slide = now.phase == 0 ? -10 * Ease.smooth(t, 0, 3) * (1 - Ease.in(t, 3, MithrilBlaze.THRUST)) : lets ? -length * Ease.out(t, 0, 5) : 0;
        Vector3f across = new Vector3f(-way.z, 0, way.x).normalize(), up = new Vector3f(way).cross(across);
        float reach = (length + 10 - 5) / LANCE, tense = now.phase == 2 ? Math.min(0.3F + number * 0.12F, 1.2F) : 0, struck = now.phase == 1 ? Ease.hit(t, 0, 9) : 0;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part goal = part(-1);
            float heat;
            if (i < LANCE) {
                float at = 5 + reach * (i + 0.5F) + slide;
                goal.at(way.x * at, CHEST + way.y * at, way.z * at).point(way.x, way.y, way.z);
                goal.stretch = reach / 8;
                goal.size = 1.1F - i * 0.06F;
                goal.stretch /= goal.size;
                // The pulse runs out along the lance.
                heat = Math.max(struck, now.phase == 2 ? Math.max(0.25F, 1 - Math.abs(wave - (MithrilBlaze.PULSE - 7 + i * 1.4F)) / 2.6F) : 0.3F);
            } else if (i < LANCE + 4) {
                // Four around its foot, like the guard of a sword.
                float around = i * Mth.HALF_PI + now.age * 0.12F + (now.phase == 2 ? t * t * 0.0022F : 0), radius = 6.5F + struck * 3;
                Vector3f out = new Vector3f(across).mul(Mth.cos(around)).add(new Vector3f(up).mul(Mth.sin(around)));
                float at = 4 + slide * 0.5F;
                goal.at(way.x * at + out.x * radius, CHEST + way.y * at + out.y * radius, way.z * at + out.z * radius).point(out.x + way.x * 0.45F, out.y + way.y * 0.45F, out.z + way.z * 0.45F);
                heat = now.phase == 2 ? 0.3F + 0.6F * Ease.hit(wave, MithrilBlaze.PULSE - 9, 9) : struck;
            } else {
                // Three behind it, braced against the weight.
                float side = i - LANCE - 5;
                goal.at(-way.x * 7 + across.x * side * 6.5F, 13 + Math.abs(side) * -1.5F, -way.z * 7 + across.z * side * 6.5F).point(way.x * 0.8F, -1, way.z * 0.8F);
                goal.stretch = 1.15F;
                heat = 0;
            }
            Pose.Part rod = now.pose.rod(i).mix(goal, gathered);
            rod.heat = Math.max(rod.heat, heat * gathered);
        }
        float lean = now.phase == 0 ? Ease.smooth(t, 0, 3) * -0.25F + Ease.in(t, 3, MithrilBlaze.THRUST) * 0.6F : lets ? -0.3F * gathered : 0.1F;
        now.pose.head().move(way.x * lean * 9, 1.5F * gathered, way.z * lean * 9).turn.mul(new Quaternionf().rotationX(lean * 0.6F));
        now.pose.head().heat = now.phase == 2 ? 0.25F + 0.5F * Math.min(number / 5, 1) : 0;
        if (tense > 0) now.shake(tense * 0.45F);
        now.blend = now.phase == 0 ? 2 : lets ? 1 : 1.5F;
    }

    private static void bestow(MithrilBlaze blaze, Moment now) {
        float t = now.ticks, up = Ease.smooth(t, 0, 6) * (1 - Ease.smooth(t, MithrilBlaze.FLICK + 4, MithrilBlaze.FLICK_END)), side = -blaze.activeSide();
        float wind = Ease.smooth(t, 4, MithrilBlaze.FLICK - 2) * (1 - Ease.in(t, MithrilBlaze.FLICK - 2, MithrilBlaze.FLICK)), flick = Ease.hit(t, MithrilBlaze.FLICK, 9);
        Pose.Part rod = now.pose.rod(blaze.activeRod()).mix(place(now, side * 9.6F, -3.5F - wind + flick * 2, -4 + wind * 4 - flick * 4, side * 0.1F, -1, wind * 0.8F - flick * 0.9F), up);
        rod.heat = Ease.part(t, 2, MithrilBlaze.FLICK) * (1 - Ease.smooth(t, MithrilBlaze.FLICK, MithrilBlaze.FLICK + 6));
        now.pose.head().turn.mul(new Quaternionf().rotationZ(side * 0.12F * up)).mul(new Quaternionf().rotationX(flick * 0.2F));
    }

    /** How white all of it is, from 0 to 1. */
    static float flash(MithrilBlaze blaze, float partialTick) {
        if (!blaze.moves().is(Move.IMPALE)) return 0;
        float t = blaze.moves().ticks(partialTick);
        return switch (blaze.moves().phase()) {
            case 2 -> {
                float wave = t % MithrilBlaze.PULSE / MithrilBlaze.PULSE;
                // It flashes right up to the pulse, and more and more of it stays.
                yield Mth.clamp(wave * wave * 0.95F + Math.min(t * 0.0022F, 0.3F), 0, 1);
            }
            case 4 -> Ease.hit(t, 0, 12);
            default -> 0;
        };
    }

    // What lights up around them

    static void extras(MithrilFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ringing(flicker, partialTick, poseStack, buffers, 0.75F);
        float t = flicker.moves().ticks(partialTick);
        if (flicker.moves().is(Move.SIDESTEP)) {
            Vec3 back = new Vec3(flicker.xo, flicker.yo, flicker.zo).subtract(flicker.position()).multiply(2.6, 0, 2.6);
            float left = 1 - Ease.smooth(t, MithrilFlicker.DASH - 1, MithrilFlicker.DASH_END);
            for (int i = 0; i < 3; i++) Light.streak(poseStack, buffers, back.add(0, 0.3 + i * 0.35, 0), new Vec3(0, 0.3 + i * 0.35, 0), 0.13F, Metal.MITHRIL.flame, 0.6F * left);
            return;
        }
        boolean answers = flicker.moves().is(Move.RIPOSTE);
        if (!answers && !flicker.moves().is(Move.JAB)) return;
        thrust(poseStack, buffers, new Vec3(0, flicker.getBbHeight() / 2, 0), flicker.getViewVector(partialTick), flicker.far(), t - (answers ? MithrilFlicker.RIPOSTE : MithrilFlicker.JAB));
    }

    /** The line on which a rod has just gone out, and the point where it ends. */
    static void thrust(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 look, float far, float since) {
        float hit = Ease.hit(since, -0.8F, 5);
        if (hit <= 0) return;
        Vec3 to = from.add(look.scale(far));
        Light.streak(poseStack, buffers, from.add(look.scale(0.4)), to, 0.07F, Metal.MITHRIL.flame, hit * 0.8F);
        Light.star(poseStack, buffers, to, 2 + (int) (hit * 4), Metal.MITHRIL.flame, 0xFFFFFF, hit);
    }

    /** The flash where a blow met its rod, and the waves that go out from a broken guard. */
    private static <T extends LivingEntity & MithrilMob> void ringing(T mob, float partialTick, PoseStack poseStack, MultiBufferSource buffers, float reach) {
        MithrilGuard guard = mob.guard();
        float struck = guard.struck(partialTick), hit = Ease.hit(struck, 0, 7), since = guard.since(partialTick), height = mob.getBbHeight();
        if (hit > 0) {
            float around = guard.bearing();
            Vec3 out = new Vec3(Mth.cos(around), 0, Mth.sin(around)), at = out.scale(reach).add(0, height * 0.66, 0);
            Light.star(poseStack, buffers, at, 3 + (int) (hit * 7), Metal.MITHRIL.flame, 0xFFFFFF, hit);
            Light.pixelRing(poseStack, buffers, at, out, 0.15F + (1 - hit) * 0.5F, 0.5F, Metal.MITHRIL.flame, Metal.MITHRIL.core, hit * 0.7F);
        }
        if (!guard.isBroken()) return;
        float left = 1 - since / MithrilGuard.BROKEN;
        Light.star(poseStack, buffers, new Vec3(0, height / 2, 0), (int) (Ease.hit(since, 0, 8) * 14), Metal.MITHRIL.flame, 0xFFFFFF, Ease.hit(since, 0, 8));
        // One wave for each swell of the sound.
        float beat = Mth.TWO_PI / 0.62F;
        for (int i = 0; i < 3; i++) {
            float age = (since + i * beat) % (beat * 3);
            if (age > since) continue;
            float share = age / (beat * 3);
            Light.pixelRing(poseStack, buffers, new Vec3(0, height * 0.45, 0), 0.4F + share * (0.9F + left), 0.7F, Metal.MITHRIL.flame, Metal.MITHRIL.core, (1 - share) * (0.25F + 0.55F * left));
        }
    }

    static void extras(MithrilBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ringing(blaze, partialTick, poseStack, buffers, 0.9F);
        float t = blaze.moves().ticks(partialTick);
        int phase = blaze.moves().phase();
        if (blaze.moves().is(Move.SWEEP) && phase == 1) {
            Vec3 moved = blaze.position().subtract(blaze.xo, blaze.yo, blaze.zo);
            if (moved.lengthSqr() < 0.04) return;
            Vec3 back = moved.normalize().scale(-1), middle = new Vec3(0, 1.05, 0);
            Light.wake(poseStack, buffers, middle, back, 0.42F, Math.min(t * 0.8F, 3.6F), 4, (blaze.tickCount + partialTick) * 0.55F, 0.7F, Metal.MITHRIL.flame, 0.6F);
            Light.streak(poseStack, buffers, middle.add(back.scale(Math.min(t * 0.9F, 3))), middle, 0.34F, Metal.MITHRIL.flame, 0.35F);
        } else if (blaze.moves().is(Move.BESTOW) && t < MithrilBlaze.FLICK) {
            Light.star(poseStack, buffers, blaze.tip().subtract(blaze.position()), (int) (Ease.part(t, 2, MithrilBlaze.FLICK) * 4), Metal.MITHRIL.flame, 0xFFFFFF, 1);
        } else if (blaze.moves().is(Move.IMPALE)) lance(blaze, t, phase, partialTick, poseStack, buffers);
    }

    /** While it lifts somebody, all they get to see is its face. */
    public static void holdHead(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.getVehicle() instanceof MithrilBlaze blaze) || !blaze.moves().is(Move.IMPALE) || blaze.moves().phase() != 1) return;
        float partialTick = event.renderTickTime;
        Vec3 way = blaze.getEyePosition(partialTick).subtract(player.getEyePosition(partialTick));
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        yaw = player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot());
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
        player.yRotO = player.yHeadRotO = yaw;
        player.xRotO = pitch;
    }

    private static void lance(MithrilBlaze blaze, float t, int phase, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 grip = new Vec3(0, MithrilBlaze.GRIP, 0), hold = blaze.hold(partialTick), way = hold.subtract(grip).normalize();
        if (phase == 1) {
            float hit = Ease.hit(t, 0, 9);
            Light.star(poseStack, buffers, hold, (int) (hit * 13), Metal.MITHRIL.flame, 0xFFFFFF, hit);
            Light.pixelRing(poseStack, buffers, hold, way, 0.3F + (1 - hit) * 1.4F, 0.8F, Metal.MITHRIL.flame, Metal.MITHRIL.core, hit * 0.8F);
        } else if (phase == 2) {
            float wave = t % MithrilBlaze.PULSE, run = Ease.part(wave, MithrilBlaze.PULSE - 8, MithrilBlaze.PULSE - 1), number = t / MithrilBlaze.PULSE, power = Math.min(0.6F + number * 0.1F, 1.3F);
            Light.glow(poseStack, buffers, grip, 1.1F + run * power, Metal.MITHRIL.flame, 0.3F + 0.5F * wave / MithrilBlaze.PULSE);
            if (run > 0) Light.glow(poseStack, buffers, grip.lerp(hold, run), 0.9F * power, Metal.MITHRIL.core, 0.9F);
            float hit = t < MithrilBlaze.PULSE - 1 ? 0 : Ease.hit((wave + 1) % MithrilBlaze.PULSE, 0, 9);
            Light.star(poseStack, buffers, hold, (int) (hit * (7 + number * 1.5F)), Metal.MITHRIL.flame, 0xFFFFFF, hit);
            Light.pixelRing(poseStack, buffers, hold, way, 0.25F + (1 - hit) * power * 1.3F, 0.7F, Metal.MITHRIL.flame, Metal.MITHRIL.core, hit * 0.8F);
        } else if (phase == 4) {
            float hit = Ease.hit(t, 0, 10);
            Light.glow(poseStack, buffers, grip, 2 + (1 - hit) * 3.5F, 0xFFFFFF, hit);
            Light.star(poseStack, buffers, grip, (int) (hit * 20), Metal.MITHRIL.core, 0xFFFFFF, hit);
        }
    }
}

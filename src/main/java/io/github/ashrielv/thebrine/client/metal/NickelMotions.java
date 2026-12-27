package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.Arms;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.NickelMob;
import io.github.ashrielv.thebrine.metal.NickelRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Rods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of nickel reach out, take back, spin, collect and throw. Called after they have been put in their usual circles. */
final class NickelMotions {
    /** Where the motion keeps how much each of the middle rods of the blaze reaches out. */
    private static final int REACH = 8;
    /** The three rods that hold each tether. */
    private static final int[][] HOLDERS = {{1, 4, 5}, {3, 6, 7}, {9, 10, 11}};
    /** Where the ring of the blaze begins and ends, in blocks above its feet, and how wide it is. */
    private static final float BOTTOM = 0.05F, TOP = 2.35F, RING = 0.62F;

    private NickelMotions() {
    }

    // The arms

    /** Where the end of a tether is that belongs to this arm: beside the head for the first two, and where the legs were for the third one that blazes have. */
    private static Vector3f end(Moment now, int arm) {
        boolean blaze = now.pose.rods > 8;
        Vector3f end = arm == 2 ? now.aimed(0, 0, 0.5F) : now.aimed((arm * 2 - 1) * (blaze ? 8.5F : 7), 0, 1.5F);
        end.y += arm == 2 ? 16 : blaze ? 5 : 4;
        return end;
    }

    static void reach(Arms arms, Moment now) {
        if (now.move != Move.REACH) return;
        if (now.phase == Arms.RESET) {
            spin(now);
            return;
        }
        float t = now.ticks, ready = now.phase == Arms.AIM ? Ease.over(t, 0, 8) : 1, back = now.phase == Arms.TAKE_BACK ? Ease.smooth(t, 0, 5) : 0;
        float lean = 0;
        for (int arm = 0; arm < arms.count(); arm++) {
            // The first one is on its right.
            int side = arm == 0 ? -1 : 1;
            NickelRod out = arms.seen(arm);
            Vector3f way = now.aimed(0, 0, -1), socket = end(now, arm);
            float kick = 0, heat = Ease.part(t, 0, Arms.LAUNCH) * (now.phase == Arms.AIM ? 0.6F : 0.35F);
            if (out != null) {
                // They follow the rod wherever it goes.
                Vector3f to = now.local(out.getPosition(now.partialTick).add(out.middle()).subtract(arms.mob().getPosition(now.partialTick)), now.pose.rods > 8 ? 1 : 0.875F).add(0, Moment.FEET, 0);
                Vector3f towards = to.sub(socket);
                if (towards.length() > 3) way = towards.normalize();
                float since = out.stateTicks(now.partialTick);
                kick = switch (out.state()) {
                    case WINDING -> -0.6F * Ease.smooth(since, 0, NickelRod.WIND_UP);
                    case STRIKING -> Ease.hit(since, 0, 8);
                    default -> 0;
                };
                heat = Math.max(heat, Math.max(Math.abs(kick) * 0.9F, back * 0.8F));
                kick += out.jolt(now.partialTick) * Mth.sin(now.age * 3.1F) * 0.5F;
            }
            Vector3f across = Math.abs(way.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(way).normalize(), over = new Vector3f(way).cross(across);
            for (int i = 0; i < 3; i++) {
                float around = i * Mth.TWO_PI / 3 + side * now.age * (0.14F + back * 0.5F), x = Mth.cos(around), y = Mth.sin(around);
                // Three prongs around the end of the tether. They open up for a rod that comes back.
                float radius = 2.5F + back * 1.6F + Math.max(kick, 0) * 1.2F, open = 0.28F + back * 0.5F, ahead = 0.5F + kick * 3 - back * 1.5F;
                Pose.Part prong = new Pose(1, 1).rod(0)
                        .at(socket.x + way.x * ahead + (across.x * x + over.x * y) * radius, socket.y + way.y * ahead + (across.y * x + over.y * y) * radius, socket.z + way.z * ahead + (across.z * x + over.z * y) * radius)
                        .point(way.x + (across.x * x + over.x * y) * open, way.y + (across.y * x + over.y * y) * open, way.z + (across.z * x + over.z * y) * open);
                Pose.Part rod = now.pose.rod(HOLDERS[arm][i]).mix(prong, ready);
                rod.heat = heat;
            }
            // Until it is sent, the rod waits between them, and is drawn back at the last moment.
            float drawn = now.phase == Arms.AIM ? Ease.in(t, 5, Arms.LAUNCH) : 0;
            Vector3f ahead = now.aimed(0, 0, -1);
            Pose.Part held = new Pose(1, 1).rod(0).at(socket.x + ahead.x * (3.5F - drawn * 3), socket.y + ahead.y * (3.5F - drawn * 3), socket.z + ahead.z * (3.5F - drawn * 3)).point(ahead.x, ahead.y, ahead.z);
            Pose.Part rod = now.pose.rod(arms.rod(arm)).mix(held, back > 0 ? 1 - back : ready);
            rod.heat = heat;
            lean += Math.max(kick, 0);
        }
        // It throws itself into a strike, and holds against the pull.
        Vector3f push = now.aimed(0, 0, back * 2.2F - lean * 1.6F);
        now.pose.head().move(push.x, push.y - back * 0.5F, push.z).turn.mul(new Quaternionf().rotationX(lean * 0.2F - back * 0.3F));
        now.pose.head().heat = back * 0.25F;
        if (back > 0) now.shake(back * 0.22F);
        now.blend = now.phase == Arms.AIM ? 5 : 4;
    }

    /** Two turns and a hop, with everything flung out. */
    private static void spin(Moment now) {
        float t = now.ticks, turn = Ease.smooth(t, 1, Arms.SPIN - 3), out = Ease.over(t, 0, 7) * (1 - Ease.smooth(t, Arms.SPIN - 9, Arms.SPIN - 1)), hop = Mth.sin(Mth.PI * Ease.part(t, 1, Arms.SPIN - 5));
        float angle = turn * Mth.TWO_PI * 2;
        for (int i = 0; i < now.pose.rods; i++) {
            // Like a skirt: the upper ones nearly level, the lower ones half way.
            int ring = i / 4;
            float low = (float) ring / (now.pose.rods / 4 - 1), radius = Mth.lerp(low, now.pose.rods > 8 ? 12 : 10.5F, 7);
            float around = i * Mth.HALF_PI + ring * Mth.PI / 4 - angle * (1 + low * 0.5F), x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part flung = new Pose(1, 1).rod(0).at(x * radius, Mth.lerp(low, 8, now.pose.rods > 8 ? 17 : 14) - hop * 5, z * radius).lean(around, Mth.lerp(low, -1.35F, -0.75F));
            now.pose.rod(i).move(0, -hop * 5, 0).mix(flung, out);
            now.pose.rod(i).heat = Mth.clamp(out, 0, 1) * 0.45F;
        }
        Pose.Part head = now.pose.head().move(0, -hop * 6, 0);
        head.turn.premul(new Quaternionf().rotationY(angle));
        head.turn.mul(new Quaternionf().rotationZ(Mth.sin(turn * Mth.TWO_PI) * 0.14F));
        head.stretch = 1 + 0.12F * hop - 0.16F * Ease.hit(t, Arms.SPIN - 5, 5);
        now.blend = 3;
    }

    /** Hides the rods that are out there, and leads those that have just come back into their places. Nothing may change the pose after this. */
    static void finish(Arms arms, Moment now) {
        for (int arm = 0; arm < arms.count(); arm++) {
            Pose.Part rod = now.pose.rod(arms.rod(arm));
            Rods.Arrival arrival = arms.arrival(arm);
            if (arms.isOut(arm)) rod.size = 0;
            else if (arrival != null) TinMotions.lead(rod, arrival, arms.mob(), now);
        }
    }

    /** Where in the world the tether of this arm begins. That matters also to those who cannot see whose it is. */
    static Vec3 socket(Arms arms, int arm, float partialTick) {
        LivingEntity mob = arms.mob();
        Vec3 sum = Vec3.ZERO;
        for (int rod : HOLDERS[arm]) {
            TinMotions.Place place = TinMotions.place(mob, rod, partialTick);
            // Nobody has looked at it yet.
            if (place == null) return mob.getPosition(partialTick).add(0, mob.getBbHeight() * (arm == 2 ? 0.3 : 0.75), 0).add(Vec3.directionFromRotation(0, mob.yBodyRot + 90 - arm * 180).scale(arm == 2 ? 0 : 0.4));
            sum = sum.add(place.at());
        }
        return sum.scale(1 / 3.0);
    }

    // The blaze

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    static void blaze(NickelBlaze blaze, Moment now) {
        // The middle ones point at whatever it pulls at.
        for (int hand = 0; hand < 4; hand++) {
            Vec3 at = blaze.reaching(hand);
            for (int next = hand + 4; at == null && next < NickelBlaze.CARRY + InvarBlaze.CIRCLE; next += 4) at = blaze.reaching(next);
            float share = Ease.smooth(now.motion.approach(REACH + hand, at != null ? 1 : 0, 0.14F));
            Pose.Part rod = now.pose.rod(4 + hand);
            if (at != null) {
                Vector3f way = now.local(at.subtract(blaze.getPosition(now.partialTick).add(0, 1.1, 0)), 1).normalize();
                float tremble = Mth.sin(now.age * 3.7F + hand) * 0.5F;
                rod.mix(part().at(way.x * (10 + tremble), 6 + way.y * (8 + tremble), way.z * (10 + tremble)).point(way.x, way.y, way.z), share);
                rod.heat = Math.max(rod.heat, share * 0.6F);
            } else rod.heat = Math.max(rod.heat, share * 0.4F);
        }
        if (now.move == Move.HEAVE) heave(now);
        else reach(blaze.arms(), now);
    }

    /** How much something shakes that is about to be shot, in every direction. The numbers are different for the thing and for each rod that holds it. */
    static Vector3f jitter(float age, int number, float charge) {
        // More and more, and hardly any of it at first.
        float strength = charge * (0.3F + 0.7F * charge);
        return new Vector3f(Mth.sin(age * 5.3F + number * 2.1F), Mth.sin(age * 6.7F + number * 3.7F), Mth.cos(age * 4.9F + number * 1.3F)).mul(strength);
    }

    /** Four rods hold the thing from below like the setting of a stone. The ring lifts everything that it passes, and at the top all of it lets go. */
    private static void heave(Moment now) {
        float t = now.ticks, up = now.phase == NickelBlaze.LIFT ? Ease.over(t, 0, NickelBlaze.LIFTED) : now.phase == NickelBlaze.RING ? 1 : 1 - Ease.smooth(t, 3, NickelBlaze.SETTLE);
        float charge = now.phase == NickelBlaze.RING ? Ease.part(t, 0, NickelBlaze.CHARGE) : 0, kick = now.phase == NickelBlaze.THROWN ? Ease.hit(t, 0, 8) : 0;
        float ring = now.phase == NickelBlaze.RING ? Moment.FEET - height(t) * 16 : 1000;
        Vector3f way = now.aimed(0, 0, -1);
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x), x = Mth.cos(around), z = Mth.sin(around);
            if (i < 4) {
                float tight = charge * charge;
                rod.mix(part().at(x * (5.6F - tight * 1.4F) + way.x * kick * 5, -9.5F - kick * 3, z * (5.6F - tight * 1.4F) + way.z * kick * 5).lean(around, 0.55F - tight * 0.45F + kick * 0.7F), up);
                // They can hardly hold it any more.
                Vector3f shake = jitter(now.age, i + 1, charge);
                rod.move(shake.x * 0.8F, shake.y * 0.8F, shake.z * 0.8F).turn.premul(new Quaternionf().rotationXYZ(shake.z * 0.13F, 0, shake.x * 0.13F));
                rod.heat = Math.max(rod.heat, Math.max(tight * 0.8F, kick));
                rod.stretch = 1 + 0.15F * Mth.clamp(up, 0, 1);
                continue;
            }
            float off = (rod.at.y - ring) / 4.5F, near = (float) Math.exp(-off * off);
            rod.move(x * near * 3.2F, -near * 2.5F + kick * 3.5F, z * near * 3.2F);
            rod.turn.premul(new Quaternionf().rotationAxis(near * 0.45F + kick * 0.5F, -z, 0, x));
            rod.heat = Math.max(rod.heat, Math.max(near * 0.9F, kick * 0.6F));
        }
        float off = -ring / 5, near = (float) Math.exp(-off * off);
        Pose.Part head = now.pose.head();
        head.move(way.x * kick * 2.5F, near * -0.8F + charge * 0.8F + kick * 1.5F, way.z * kick * 2.5F).turn.mul(new Quaternionf().rotationX(-0.16F * charge + kick * 0.5F));
        head.heat = Math.max(near * 0.45F, kick * 0.4F);
        if (charge > 0.6F) now.shake((charge - 0.6F) * 0.5F);
        now.blend = now.phase == NickelBlaze.THROWN ? 1.5F : 4;
    }

    /** How high the ring is, in blocks above its feet. It gets faster and faster. */
    static float height(float ticks) {
        float t = Ease.part(ticks, 0, NickelBlaze.CHARGE);
        return Mth.lerp(t * (0.45F + 0.55F * t), BOTTOM, TOP);
    }

    static void extras(NickelBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!blaze.moves().is(Move.HEAVE)) return;
        float t = blaze.moves().ticks(partialTick);
        if (blaze.moves().phase() == NickelBlaze.RING) {
            // The ring, and what the eye still sees of it.
            for (int echo = 3; echo >= 0; echo--) {
                float at = t - echo * 1.3F;
                if (at < 0 || t > NickelBlaze.CHARGE + 1) continue;
                float swell = 0.1F * Mth.sin(height(at) * 2.6F);
                Light.pixelRing(poseStack, buffers, new Vec3(0, (float) Math.rint(height(at) * 16) / 16, 0), RING + swell, echo == 0 ? 1.5F : 1, Arms.PULL, 0xFFD8C8, echo == 0 ? 1 : 0.42F - echo * 0.1F);
            }
            Light.glow(poseStack, buffers, new Vec3(0, height(t), 0), 1.9F, Arms.PULL, 0.35F + 0.4F * Ease.part(t, 0, NickelBlaze.CHARGE));
        } else if (blaze.moves().phase() == NickelBlaze.THROWN) {
            float burst = Ease.hit(t, 0, 7);
            Light.pixelRing(poseStack, buffers, new Vec3(0, TOP + 0.1, 0), RING + (1 - burst) * 1.1F, 1.2F, Arms.PULL, 0xFFD8C8, burst);
            Light.glow(poseStack, buffers, new Vec3(0, TOP + 0.1, 0), 2.6F, Arms.PULL, burst);
        }
    }

    /** Where in the world the tether of this hand of the blaze begins. */
    static Vec3 hand(NickelBlaze blaze, int slot, float partialTick) {
        TinMotions.Place place = TinMotions.place(blaze, 4 + slot % 4, partialTick);
        if (place == null) return blaze.getPosition(partialTick).add(0, 1.1, 0);
        Vector3f tip = place.turn().transform(new Vector3f(0, -0.25F, 0));
        return place.at().add(tip.x, tip.y, tip.z);
    }

    // Both

    /** The shine ends in a sparkle on the edge of its head. */
    static void sparkle(LivingEntity mob, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float progress = mob instanceof NickelMob nickel ? nickel.gleam().progress(partialTick) : -1;
        if (progress < 0.5F) return;
        float strength = Mth.sin(Mth.PI * Ease.part(progress, 0.5F, 1));
        Vector3f right = new Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().getLeftVector()).negate();
        double aside = mob.getBbWidth() * 0.42;
        Light.star(poseStack, buffers, new Vec3(right.x * aside, mob.getBbHeight() * 0.97, right.z * aside), Math.round(strength * 5), Metal.NICKEL.flame, 0xFFFFFF, Math.min(strength * 1.6F, 1));
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Rods;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How a bronze Flicker fights with its cross, how a bronze blaze conducts and rings, and how a bone blaze spits. */
final class BronzeMotions {
    /** How much larger the two rods of the cross are than the others, and how much longer. */
    static final float SIZE = 1.2F, LENGTH = 1.3F;
    private static final int LEFT = BronzeFlicker.LEFT, RIGHT = BronzeFlicker.RIGHT;
    /** Where the motion keeps how much it guards itself, and how much it goes after somebody. */
    static final int GUARD = 3, PRESS = 4;
    /** The same for how much the blaze conducts. */
    private static final int CONDUCT = 8;

    private BronzeMotions() {
    }

    // The cross

    private static Quaternionf frame(float yaw, float pitch, float roll) {
        return new Quaternionf().rotationYXZ(yaw, pitch, 0).rotateZ(roll);
    }

    /**
     * Puts one rod of the cross where it belongs.
     *
     * @param frame  which way the cross faces
     * @param spread half of the angle between the two rods
     */
    private static Pose.Part arm(Quaternionf frame, float x, float y, float z, int rod, float spread) {
        int side = rod == LEFT ? 1 : -1;
        Vector3f at = frame.transform(new Vector3f(0, 0, side * 1.2F)), way = frame.transform(new Vector3f(side * Mth.sin(spread), Mth.cos(spread), 0));
        Pose.Part part = new Pose(1, 1).rod(0).at(x + at.x, y + at.y, z + at.z).point(way.x, way.y, way.z);
        part.size = SIZE;
        part.stretch = LENGTH;
        return part;
    }

    /** Both of them, this far on the way from wherever they are. */
    private static void cross(Moment now, Quaternionf frame, Vector3f at, float spread, float share) {
        for (int rod = LEFT; rod <= RIGHT; rod += RIGHT - LEFT) now.pose.rod(rod).mix(arm(frame, at.x, at.y, at.z, rod, spread), share);
    }

    private static void heat(Moment now, float heat) {
        now.pose.rod(LEFT).heat = Math.max(now.pose.rod(LEFT).heat, heat);
        now.pose.rod(RIGHT).heat = Math.max(now.pose.rod(RIGHT).heat, heat);
    }

    // The Flicker

    static void flicker(BronzeFlicker flicker, Moment now) {
        BronzeFlicker.Stance stance = flicker.stance();
        boolean awake = !flicker.isDoused();
        float guard = Ease.smooth(now.motion.approach(GUARD, awake && stance == BronzeFlicker.Stance.GUARD ? 1 : 0, 0.13F));
        float press = Ease.smooth(now.motion.approach(PRESS, awake && stance.ordinal() > BronzeFlicker.Stance.GUARD.ordinal() ? 1 : 0, 0.13F));
        guard(now, guard);
        press(now, press, stance == BronzeFlicker.Stance.RAGE);
        heat(now, now.jolt * 0.9F);
        switch (now.move) {
            case PARRY -> parry(now);
            case SLAM -> slam(now);
            case TOSS -> toss(now);
            case CLANGOR -> clangor(now);
            case SWOOP -> swoop(now);
            case POUNCE -> pounce(now);
            default -> {
            }
        }
    }

    /** Ducks behind the cross, so low that only its eyes look over that. The other rods brace it. */
    private static void guard(Moment now, float share) {
        if (share <= 0) return;
        float sway = Mth.sin(now.age * 0.21F), pitch = now.headPitch * 0.4F;
        Quaternionf frame = frame(now.headYaw, pitch, sway * 0.05F);
        Vector3f at = frame.transform(new Vector3f(sway * 0.5F, 0, -7.2F)).add(0, 13.4F + Mth.cos(now.age * 0.42F) * 0.35F, 0);
        cross(now, frame, at, Mth.PI / 4, share);
        for (int rod = 1; rod < 4; rod += 2) {
            // At its flanks, laid back.
            int side = 2 - rod;
            Vector3f flank = frame.transform(new Vector3f(side * 6.6F, 0, 3));
            Pose.Part held = new Pose(1, 1).rod(0).at(flank.x, 14.5F, flank.z);
            Vector3f way = frame.transform(new Vector3f(side * 0.22F, 1, -0.65F));
            now.pose.rod(rod).mix(held.point(way.x, way.y, way.z), share);
        }
        for (int rod = 4; rod < 8; rod++) {
            float around = (float) Mth.atan2(now.pose.rod(rod).at.z, now.pose.rod(rod).at.x);
            now.pose.rod(rod).move(Mth.cos(around) * share, share * 2.2F, Mth.sin(around) * share).turn.premul(new Quaternionf().rotationAxis(share * 0.22F, Mth.sin(around), 0, -Mth.cos(around)));
        }
        Vector3f duck = frame.transform(new Vector3f(0, 0, 0.6F));
        now.pose.head().move(duck.x * share, share * (5 + sway * 0.25F), duck.z * share).turn.mul(new Quaternionf().rotationX(share * 0.1F));
    }

    /** The cross at its right shoulder, ready to be thrown, and all of it leans ahead. */
    private static void press(Moment now, float share, boolean angry) {
        if (share <= 0) return;
        Quaternionf frame = frame(now.headYaw - 0.35F, 0, 0.5F + Mth.sin(now.age * 0.3F) * 0.08F);
        Vector3f at = now.aimed(-7.5F, -1, -3.5F).add(0, 6 + Mth.cos(now.age * 0.5F) * 0.4F, 0);
        cross(now, frame, at, Mth.PI / 4, share);
        Vector3f lean = now.aimed(0, 0, -share * 2);
        now.pose.head().move(lean.x, share, lean.z).turn.mul(new Quaternionf().rotationX(share * 0.14F));
        for (int rod = 1; rod < 8; rod++) if (rod != RIGHT) now.pose.rod(rod).turn.premul(new Quaternionf().rotationAxis(share * 0.28F, Mth.cos(now.headYaw), 0, -Mth.sin(now.headYaw)));
        if (!angry) return;
        for (Pose.Part part : now.pose.parts) part.heat = Math.max(part.heat, share * (0.32F + 0.18F * Mth.sin(now.age * 0.7F + part.at.x)));
        now.shake(share * 0.22F);
    }

    /** It hits what comes at it on the spot, and carries that away to the side. */
    private static void parry(Moment now) {
        float t = now.ticks, swipe = Ease.out(t, 0, 4) * (1 - Ease.smooth(t, 5, BronzeFlicker.PARRY)), kick = Ease.hit(t, 0, 6);
        Quaternionf frame = frame(now.headYaw + swipe * 1.05F, now.headPitch * 0.4F - swipe * 0.1F, -swipe * 0.95F);
        Vector3f at = frame.transform(new Vector3f(0, 0, -8 - swipe * 2.5F)).add(0, 13 - swipe * 3, 0);
        cross(now, frame, at, Mth.PI / 4 + swipe * 0.12F, 1);
        // It rings.
        float ring = Mth.sin(now.age * 5.1F) * kick * 0.6F;
        now.pose.rod(LEFT).move(ring, 0, 0);
        now.pose.rod(RIGHT).move(-ring, 0, 0);
        heat(now, kick);
        Vector3f push = now.aimed(-swipe * 1.4F, 0, -swipe * 1.8F);
        now.pose.head().move(push.x, push.y - swipe * 1.5F, push.z).turn.mul(new Quaternionf().rotationZ(swipe * 0.2F));
        now.blend = 0.8F;
    }

    private static void slam(Moment now) {
        float t = now.ticks;
        float draw = now.phase == 0 ? Ease.smooth(t, 0, BronzeFlicker.DRAW - 1) : 0, ram = now.phase == 1 ? Ease.out(t, 0, 2) : now.phase == 2 ? 1 - Ease.smooth(t, 3, BronzeFlicker.RECOVER) : 0;
        float hit = now.phase == 2 ? Ease.hit(t, 0, 7) : 0;
        Quaternionf frame = frame(now.headYaw, -draw * 0.35F + ram * 0.25F, 0);
        Vector3f at = frame.transform(new Vector3f(0, 0, -7 + draw * 2.6F - ram * 4 - hit * 2)).add(0, 13 - ram * 2.5F + draw, 0);
        cross(now, frame, at, Mth.PI / 4 + ram * 0.1F + hit * 0.25F, 1);
        heat(now, Math.max(draw * 0.4F, Math.max(ram * 0.55F, hit)));
        Vector3f head = now.aimed(0, 0, draw * 2.8F - ram * 2);
        now.pose.head().move(head.x, draw * 1.2F, head.z).turn.mul(new Quaternionf().rotationX(draw * -0.2F + ram * 0.42F));
        // The others stay behind, and push at the same time.
        for (int rod = 1; rod < 8; rod++) {
            if (rod == RIGHT) continue;
            Vector3f back = now.aimed(0, 0, ram * 4.5F - draw * 1.5F);
            now.pose.rod(rod).move(back.x, 0, back.z).turn.premul(new Quaternionf().rotationAxis(ram * 0.95F - draw * 0.3F, Mth.cos(now.headYaw), 0, -Mth.sin(now.headYaw)));
        }
        if (hit > 0) now.shake(hit * 0.5F);
        now.blend = now.phase == 0 ? 3 : 1.2F;
    }

    private static void toss(Moment now) {
        float t = now.ticks, wind = now.phase == 0 ? Ease.smooth(t, 0, BronzeFlicker.THROW - 1) : 0, thrown = now.phase == 1 ? Ease.hit(t, 0, 9) : 0, caught = now.phase == 2 ? Ease.hit(t, 0, BronzeFlicker.CATCH + 2) : 0;
        if (now.phase == 0) {
            // Flat like a disc, far back over its right shoulder.
            Quaternionf frame = frame(now.headYaw - 0.5F, 0, 0).rotateX(Mth.HALF_PI * 0.8F).rotateZ(wind * -1.8F);
            Vector3f at = now.aimed(-9, 0, -2 + wind * 8).add(0, 3.5F, 0);
            cross(now, frame, at, Mth.PI / 4, wind);
            heat(now, wind * 0.5F);
        }
        Quaternionf twist = new Quaternionf().rotationY(-wind * 0.55F + thrown * 0.8F);
        for (int rod = 1; rod < 8; rod++) {
            if (rod == RIGHT) continue;
            twist.transform(now.pose.rod(rod).at);
            now.pose.rod(rod).turn.premul(twist);
        }
        Vector3f lean = now.aimed(thrown * 1.5F, 0, wind * 1.6F - thrown * 3.5F + caught * 2);
        now.pose.head().move(lean.x, thrown * 0.8F - caught * 0.4F, lean.z).turn.mul(new Quaternionf().rotationYXZ(-wind * 0.2F, thrown * 0.3F - caught * 0.2F, wind * -0.15F + thrown * 0.2F));
        heat(now, caught);
        now.blend = now.phase == 0 ? 2.5F : 1.5F;
    }

    /** One rod against the other, again and again, and with each blow it lowers its head and snorts like a bull. */
    private static void clangor(Moment now) {
        float beat = now.ticks % BronzeFlicker.BEAT, last = now.ticks >= BronzeFlicker.SNORTS * BronzeFlicker.BEAT ? 0 : 1;
        float apart = (Ease.smooth(beat, BronzeFlicker.SNORT + 1.5F, BronzeFlicker.BEAT) + 1 - Ease.smooth(beat, 0, 1)) * last * (beat < 1 ? now.ticks < 1 ? 0 : 1 : 1);
        float together = beat < BronzeFlicker.SNORT ? 1 - Ease.in(beat, 0, BronzeFlicker.SNORT) : Ease.smooth(beat, BronzeFlicker.SNORT + 2, BronzeFlicker.BEAT);
        float open = last * (now.ticks < BronzeFlicker.SNORT ? Mth.sin(Mth.PI * now.ticks / BronzeFlicker.SNORT) : together), hit = Ease.hit(beat, BronzeFlicker.SNORT, 6) * last;
        Quaternionf frame = frame(now.headYaw, now.headPitch * 0.4F, 0);
        for (int rod = LEFT; rod <= RIGHT; rod += RIGHT - LEFT) {
            int side = rod == LEFT ? 1 : -1;
            Vector3f at = frame.transform(new Vector3f(-side * open * 7, 0, -7.5F - hit)).add(0, 12 - open * 2.5F, 0);
            now.pose.rod(rod).mix(arm(frame, at.x, at.y, at.z, rod, Mth.PI / 4 - open * 0.35F), 1);
            now.pose.rod(rod).move(Mth.sin(now.age * 5.3F) * hit * side * 0.7F, 0, 0);
        }
        heat(now, Math.max(hit, apart * 0.1F));
        // Up while it takes a breath, and down with the snort.
        Vector3f butt = now.aimed(0, 0, open * 1.8F - hit * 2.6F);
        now.pose.head().move(butt.x, hit * 1.6F - open * 2.2F, butt.z).turn.mul(new Quaternionf().rotationX(hit * 0.42F - open * 0.25F));
        now.pose.head().heat = Math.max(now.pose.head().heat, hit * 0.45F);
        for (int rod = 1; rod < 8; rod++) {
            if (rod == RIGHT) continue;
            float around = (float) Mth.atan2(now.pose.rod(rod).at.z, now.pose.rod(rod).at.x);
            now.pose.rod(rod).move(Mth.cos(around) * hit * 2, -hit, Mth.sin(around) * hit * 2).turn.premul(new Quaternionf().rotationAxis(hit * 0.35F, Mth.sin(around), 0, -Mth.cos(around)));
        }
        now.blend = 3;
    }

    /** The cross flies all the way around it, as if on a rope, and it turns along with that. */
    private static void swoop(Moment now) {
        float t = now.ticks, wind = Ease.smooth(t, 0, BronzeFlicker.WIND - 1) * (1 - Ease.smooth(t, BronzeFlicker.WIND - 1, BronzeFlicker.WIND + 2)), angle = (float) BronzeFlicker.swing(t);
        float out = Ease.smooth(t, BronzeFlicker.WIND - 1, BronzeFlicker.WIND + 3) * (1 - Ease.smooth(t, BronzeFlicker.WIND + BronzeFlicker.SWING, BronzeFlicker.SWOOP_END - 1)), speed = Mth.sin(Mth.PI * Ease.part(t, BronzeFlicker.WIND, BronzeFlicker.WIND + BronzeFlicker.SWING));
        Quaternionf turn = new Quaternionf().rotationY(angle - wind * 1.1F), lying = new Quaternionf(turn).rotateX(out * 1.25F).rotateZ(-t * 0.35F * out);
        Vector3f at = turn.transform(new Vector3f(0, 0, -7.5F - out * 24)).add(0, 12 - out * 1.5F, 0);
        cross(now, lying, at, Mth.PI / 4, 1);
        now.pose.rod(LEFT).size = now.pose.rod(RIGHT).size = SIZE * (1 + out * 0.45F);
        heat(now, Math.max(wind * 0.5F, speed * 0.9F));
        for (int rod = 1; rod < 8; rod++) {
            if (rod == RIGHT) continue;
            Pose.Part part = now.pose.rod(rod);
            turn.transform(part.at);
            float around = (float) Mth.atan2(part.at.z, part.at.x);
            part.move(Mth.cos(around) * speed * 3, 0, Mth.sin(around) * speed * 3).turn.premul(turn).premul(new Quaternionf().rotationAxis(speed * 0.7F, Mth.sin(around), 0, -Mth.cos(around)));
        }
        Pose.Part head = now.pose.head();
        head.turn.premul(turn).mul(new Quaternionf().rotationZ(speed * 0.25F));
        head.move(0, wind * 1.5F - speed * 1.5F, 0);
        // At the end it has turned around once, which looks the same as not at all.
        now.blend = 2;
    }

    private static void pounce(Moment now) {
        float t = now.ticks;
        if (now.phase == 0) {
            // Coiled up.
            float coil = Ease.smooth(t, 0, BronzeFlicker.CROUCH - 1);
            for (int rod = 0; rod < 8; rod++) {
                Pose.Part part = now.pose.rod(rod);
                float around = (float) Mth.atan2(part.at.z, part.at.x), pull = coil * 1.8F;
                part.move(-Mth.cos(around) * pull, coil * 3, -Mth.sin(around) * pull);
                part.heat = Math.max(part.heat, coil * 0.45F);
            }
            now.pose.head().move(0, coil * 3.5F, 0).stretch = 1 - coil * 0.12F;
            now.blend = 3;
            return;
        }
        float lands = now.phase == 1 ? 0 : Ease.hit(t, 0, 5), rage = now.phase == 1 ? Ease.smooth(t, 0, 3) : 1;
        for (int i = 0; i < 4; i++) {
            // Two hammers on each side. While it flies all of them are up, and later they come down in turns.
            int rod = i < 2 ? i * 2 : (i - 2) * 2 + 1, side = i % 2 == 0 ? -1 : 1;
            float beat = Mth.positiveModulo((t + i * BronzeFlicker.BLOW / 2F) / BronzeFlicker.BLOW, 2), lift = now.phase == 1 ? 1 : beat < 1 ? 1 - Ease.in(beat, 0.05F, 0.5F) : Ease.smooth(beat, 1, 1.9F);
            Vector3f at = now.aimed(side * (4.5F + i / 2 * 2.5F) * (1 - 0.35F * (1 - lift)), 0, -5 - (1 - lift) * 5.5F).add(0, 15 - lift * 21, 0), way = now.aimed(-side * 0.2F * (1 - lift), 0, -(1 - lift) - 0.1F);
            Pose.Part held = new Pose(1, 1).rod(0).at(at.x, at.y, at.z).point(way.x, 0.25F + lift, way.z);
            held.size = i < 2 ? SIZE : 1.05F;
            held.stretch = i < 2 ? LENGTH : 1.1F;
            now.pose.rod(rod).mix(held, rage);
            now.pose.rod(rod).heat = Math.max(now.pose.rod(rod).heat, (1 - lift) * 0.8F);
        }
        for (int rod = 4; rod < 8; rod++) {
            Vector3f trail = now.aimed(0, 0, now.phase == 1 ? 5 * rage : 0);
            now.pose.rod(rod).move(trail.x, now.phase == 1 ? -rage : 0, trail.z).turn.premul(new Quaternionf().rotationAxis(now.phase == 1 ? rage * 0.9F : 0.25F, Mth.cos(now.headYaw), 0, -Mth.sin(now.headYaw)));
        }
        float nod = now.phase == 1 ? -0.3F * rage : Mth.sin(t * Mth.PI * 2 / BronzeFlicker.BLOW) * 0.22F + 0.2F;
        Vector3f lean = now.aimed(0, 0, -2.5F * rage);
        now.pose.head().move(lean.x, lands * 2.5F + nod * 2, lean.z).turn.mul(new Quaternionf().rotationX(nod));
        now.pose.head().heat = Math.max(now.pose.head().heat, 0.2F * rage);
        now.blend = now.phase == 1 ? 2 : 2.5F;
    }

    /** Hides the cross while it is out there, and leads it back into its place. Nothing may change the pose after this. */
    static void finish(BronzeFlicker flicker, Moment now) {
        for (int i = 0; i < 2; i++) {
            Pose.Part rod = now.pose.rod(i == 0 ? LEFT : RIGHT);
            Rods.Arrival arrival = flicker.arrival(i);
            float size = rod.size;
            if (flicker.isCrossOut()) rod.size = 0;
            else if (arrival != null) {
                TinMotions.lead(rod, arrival, flicker, now);
                rod.size = size;
            }
        }
    }

    static void extras(BronzeFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        SpareCrosses.render(flicker, partialTick, poseStack, buffers);
        float t = flicker.moves().ticks(partialTick), reach = (float) flicker.reach();
        Vec3 look = Vec3.directionFromRotation(0, flicker.getViewYRot(partialTick)), front = new Vec3(0, 0.72, 0).add(look.scale(0.62));
        switch (flicker.moves().current()) {
            case PARRY -> {
                float flash = Ease.hit(t, 0, 7);
                Light.star(poseStack, buffers, front.add(look.scale(0.1)), Math.round(flash * 9), Metal.BRONZE.flame, 0xFFFFFF, flash * 1.4F);
                Light.ring(poseStack, buffers, front, look, 0.25F + (1 - flash) * 0.9F, 0.1F, Metal.BRONZE.flame, flash * 0.8F);
            }
            case SLAM -> {
                if (flicker.moves().phase() == 1) Light.wake(poseStack, buffers, new Vec3(0, 0.7, 0), look.scale(-1), 0.55F, Math.min(t * 0.5F, 2.2F), 4, t * 0.5F, 0.3F, Metal.BRONZE.flame, 0.5F);
                if (flicker.moves().phase() != 2) return;
                float flash = Ease.hit(t, 0, 8);
                Light.star(poseStack, buffers, front.add(look.scale(0.35)), Math.round(flash * 12), Metal.BRONZE.flame, 0xFFFFFF, flash * 1.4F);
                Light.ring(poseStack, buffers, front.add(look.scale(0.2)), look, 0.3F + (1 - flash) * 1.5F, 0.16F, Metal.BRONZE.flame, flash * 0.9F);
            }
            case CLANGOR -> {
                float flash = t < BronzeFlicker.SNORTS * BronzeFlicker.BEAT ? Ease.hit(t % BronzeFlicker.BEAT, BronzeFlicker.SNORT, 6) : 0;
                Light.star(poseStack, buffers, front, Math.round(flash * 6), Metal.BRONZE.flame, Metal.BRONZE.core, flash * 1.3F);
                Light.pixelRing(poseStack, buffers, new Vec3(0, 0.7, 0), 0.7F + (1 - flash) * 1.1F, 0.8F, Metal.BRONZE.flame, Metal.BRONZE.core, flash * 0.8F);
            }
            case SWOOP -> {
                float angle = (float) BronzeFlicker.swing(t), left = 1 - Ease.part(t, BronzeFlicker.WIND + BronzeFlicker.SWING, BronzeFlicker.WIND + BronzeFlicker.SWING + 5);
                float start = (Mth.rotLerp(partialTick, flicker.yBodyRotO, flicker.yBodyRot) + 90) * Mth.DEG_TO_RAD, span = Math.min(angle, 2.6F) * left;
                Light.trail(poseStack, buffers, 0.72F, 1.1F, reach, start + angle, span, Metal.BRONZE.flame, 0.6F * left);
                Light.trail(poseStack, buffers, 0.74F, reach - 0.45F, reach, start + angle, span * 0.8F, Metal.BRONZE.core, 0.75F * left);
            }
            case POUNCE -> {
                if (flicker.moves().phase() == 1) Light.wake(poseStack, buffers, new Vec3(0, 0.7, 0), flicker.getDeltaMovement().lengthSqr() < 0.01 ? look.scale(-1) : flicker.getDeltaMovement().normalize().scale(-1), 0.5F, Math.min(t * 0.4F, 2), 4, t * 0.5F, 0.3F, Metal.BRONZE.flame, 0.45F);
                if (flicker.moves().phase() == 2) Light.star(poseStack, buffers, front.add(look.scale(0.4)), Math.round(flicker.jolt(partialTick) * 6), Metal.BRONZE.flame, 0xFFFFFF, flicker.jolt(partialTick));
            }
            default -> {
            }
        }
    }

    // The blaze

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    static void blaze(BronzeBlaze blaze, Moment now) {
        float conducts = Ease.smooth(now.motion.approach(CONDUCT, blaze.isCommanding() ? 1 : 0, 0.07F));
        if (conducts > 0 && now.move != Move.CALL) conduct(now, conducts * (now.move == Move.TOLL ? 1 - Ease.smooth(now.ticks, 0, 8) : 1));
        if (now.move == Move.CALL) call(now);
        else if (now.move == Move.TOLL) toll(now);
    }

    /** Four beats to the bar, with a stick in each hand: down, in, out, and up. */
    private static void conduct(Moment now, float share) {
        float bar = now.age / 11F;
        int beat = Mth.floor(bar) & 3;
        float part = bar - Mth.floor(bar), go = Ease.smooth(part, 0, 0.7F), dip = Mth.sin(Mth.PI * Math.min(part / 0.7F, 1)) * 1.6F;
        float[] xs = {0, -2.6F, 4.2F, 1.2F}, ys = {5, 2.5F, 1.5F, -5.5F};
        float x = Mth.lerp(go, xs[beat], xs[beat + 1 & 3]), y = Mth.lerp(go, ys[beat], ys[beat + 1 & 3]) + dip;
        for (int hand = 0; hand < 2; hand++) {
            int side = hand * 2 - 1;
            // The left one is a little lazy.
            float much = hand == 0 ? 1 : 0.65F;
            Vector3f at = now.aimed(side * (9 + x * much), 0, -5.5F).add(0, 3 + y * much, 0), way = now.aimed(side * (0.35F + x * 0.1F * much), 0, -0.75F).add(0, -1 + (y + 5) * 0.12F * much, 0);
            Pose.Part baton = now.pose.rod(BronzeBlaze.BATON + hand).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), share);
            baton.stretch = 1 + share * 0.35F;
            baton.heat = Math.max(baton.heat, share * 0.4F);
        }
        now.pose.head().move(0, dip * 0.35F * share, 0).turn.mul(new Quaternionf().rotationXYZ(dip * 0.05F * share, 0, x * 0.03F * share));
    }

    /** Swings its two sticks far apart, and claps them together above its brow. */
    private static void call(Moment now) {
        float t = now.ticks, apart = Ease.smooth(t, 0, 8), clap = Ease.in(t, 8, BronzeBlaze.CLANG), hit = Ease.hit(t, BronzeBlaze.CLANG, 9), back = Ease.smooth(t, 18, BronzeBlaze.CALL_END);
        for (int hand = 0; hand < 2; hand++) {
            int side = hand * 2 - 1;
            float wide = apart * (1 - clap) + hit * 0.18F, spread = 0.2F + wide * 0.9F;
            Vector3f at = now.aimed(side * (1.3F + wide * 14), 0, -6.5F).add(0, -7 + wide * 4, 0), way = now.aimed(-side * 0.75F * clap + side * spread, 0, -0.15F).add(0, -1, 0);
            Pose.Part baton = now.pose.rod(BronzeBlaze.BATON + hand).mix(part().at(at.x + Mth.sin(now.age * 5.3F + hand) * hit * 0.9F, at.y, at.z).point(way.x, way.y, way.z), Math.min(1, t / 4) * (1 - back));
            baton.stretch = 1 + 0.4F * (1 - back);
            baton.heat = Math.max(apart * 0.4F * (1 - back), hit);
        }
        // The blow goes through all of it.
        for (int i = 2; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x), late = Ease.hit(t, BronzeBlaze.CLANG + i / 4 * 1.5F, 9);
            rod.move(Mth.cos(around) * late * 4.5F, 0, Mth.sin(around) * late * 4.5F).lean(around, late * 0.6F);
            rod.heat = Math.max(rod.heat, late * 0.7F);
        }
        Vector3f lean = now.aimed(0, 0, apart * (1 - clap) * 2.4F - hit * 2.5F);
        now.pose.head().move(lean.x, apart * (1 - clap) * -1.2F + hit * 1.5F, lean.z).turn.mul(new Quaternionf().rotationX(apart * (1 - clap) * -0.3F + hit * 0.3F));
        now.pose.head().heat = hit * 0.5F;
        now.shake(hit * 0.35F);
        now.blend = 3;
    }

    /** The upper rods become a bell, and its head swings from side to side in there. Then it shakes until the last rod has left. */
    private static void toll(Moment now) {
        float t = now.ticks, bell = Ease.smooth(t, 0, 7), strokes = BronzeBlaze.STROKE * BronzeBlaze.STROKES, over = Ease.smooth(t, strokes, strokes + 7), end = Ease.smooth(t, BronzeBlaze.RELEASE + 2, BronzeBlaze.RELEASE + 14);
        float swing = Mth.sin(Mth.PI * t / BronzeBlaze.STROKE) * (0.35F + 0.65F * Ease.part(t, 0, BronzeBlaze.STROKE * 1.5F)) * (1 - over);
        float since = t < strokes ? Mth.positiveModulo(t - BronzeBlaze.STROKE / 2F, BronzeBlaze.STROKE) : t - strokes + BronzeBlaze.STROKE / 2F, ring = t < BronzeBlaze.STROKE / 2F ? 0 : (float) Math.exp(-since * 0.28F);
        for (int i = 0; i < 8; i++) {
            Pose.Part rod = now.pose.rod(i);
            // Eight staves, narrow at the top.
            float around = (i % 4 + i / 4 * 0.5F) * Mth.HALF_PI + now.spin * 0.02F, x = Mth.cos(around), z = Mth.sin(around);
            Vector3f side = now.aimed(1, 0, 0);
            float struck = ring * Math.max(0, (x * side.x + z * side.z) * -Math.signum(Mth.sin(Mth.PI * (t - since) / BronzeBlaze.STROKE + 0.01F)) * -1);
            float tremble = Mth.sin(now.age * 5.7F + i) * ring * 0.55F;
            Pose.Part stave = part().at(x * (9.4F + struck * 2.2F + tremble), 1.5F, z * (9.4F + struck * 2.2F + tremble)).lean(around, -0.32F);
            stave.stretch = 1.35F;
            rod.mix(stave, bell * (1 - end));
            rod.heat = Math.max(rod.heat, Math.max(struck, ring * 0.35F) * (1 - end));
        }
        for (int i = 8; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(Mth.cos(around) * ring * 1.5F, bell * 1.5F, Mth.sin(around) * ring * 1.5F).lean(around, ring * 0.25F);
            rod.heat = Math.max(rod.heat, ring * 0.3F);
        }
        // It hangs from a point above it.
        float angle = swing * 0.62F, buzz = Mth.sin(now.age * 6.3F) * ring;
        Vector3f aside = now.aimed(Mth.sin(angle) * 9 + buzz * 0.7F, 0, 0);
        Pose.Part head = now.pose.head().move(aside.x, (Mth.cos(angle) - 1) * 9 + bell * (1 - end) * 1.5F, aside.z);
        head.turn.mul(new Quaternionf().rotationZ(-angle + buzz * 0.09F));
        head.heat = Math.max(head.heat, ring * 0.4F);
        float call = over * (1 - end);
        if (call > 0) now.shake(call * 0.4F);
        now.blend = 5;
    }

    /** Hides the rods that are out there, and leads those that have just come back into their places. Nothing may change the pose after this. */
    static void finish(BronzeBlaze blaze, Moment now) {
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Rods.Arrival arrival = blaze.arrival(i);
            if (blaze.isSpecial(i)) now.pose.rod(i).size = 0;
            else if (arrival != null) TinMotions.lead(now.pose.rod(i), arrival, blaze, now);
        }
    }

    static void extras(BronzeBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        float t = blaze.moves().ticks(partialTick);
        if (blaze.moves().is(Move.CALL)) {
            Vec3 look = Vec3.directionFromRotation(0, blaze.getViewYRot(partialTick)), at = new Vec3(0, 1.95, 0).add(look.scale(0.42));
            float flash = Ease.hit(t, BronzeBlaze.CLANG, 9);
            Light.star(poseStack, buffers, at, Math.round(flash * 14), Metal.BRONZE.flame, 0xFFFFFF, flash * 1.4F);
            waves(poseStack, buffers, new Vec3(0, 1.6, 0), t - BronzeBlaze.CLANG, 3, 2.5F, 0.32F);
        } else if (blaze.moves().is(Move.TOLL)) {
            // One ring with each stroke, lower than those of the clang, and they go farther.
            for (int stroke = 0; stroke < BronzeBlaze.STROKES; stroke++) waves(poseStack, buffers, new Vec3(0, 1.25, 0), t - BronzeBlaze.STROKE * (stroke + 0.5F), 2, 4, 0.24F + stroke * 0.03F);
        }
    }

    /** Rings of sound, one after the other. */
    private static void waves(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, float since, int count, float apart, float speed) {
        for (int i = 0; i < count; i++) {
            float age = since - i * apart, left = 1 - age / 14;
            if (age < 0 || left <= 0) continue;
            Light.pixelRing(poseStack, buffers, middle, 0.75F + age * speed, 1.2F - i * 0.2F, Metal.BRONZE.flame, Metal.BRONZE.core, left * (0.95F - i * 0.22F));
        }
    }

    // What it raises

    /** Nothing holds those bones together but the fire, so they rattle, and never quite hang straight. */
    static void bone(BoneBlaze blaze, Moment now) {
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x), rattle = Ease.hit(Mth.positiveModulo(now.age + i * 23, 71), 0, 8);
            rod.move(0, Mth.sin(now.age * 0.17F + i * 2.1F) * 0.5F, 0).lean(around, 0.1F + 0.13F * Mth.sin(i * 2.4F) + Mth.sin(now.age * 3.9F) * rattle * 0.16F);
        }
        now.pose.head().turn.mul(new Quaternionf().rotationZ(Mth.sin(now.age * 0.07F) * 0.07F));
        now.pose.head().heat = 0.25F + 0.15F * Mth.sin(now.age * 0.23F);
        if (now.move != Move.PUFF) return;
        float t = now.ticks, breath = Ease.smooth(t, 0, BoneBlaze.FIRE - 1) * (1 - Ease.part(t, BoneBlaze.FIRE - 1, BoneBlaze.FIRE)), spit = Ease.hit(t, BoneBlaze.FIRE, 9);
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(Mth.cos(around) * (spit * 3.2F - breath * 2), 0, Mth.sin(around) * (spit * 3.2F - breath * 2)).turn.premul(new Quaternionf().rotationAxis(spit * 0.45F, -Mth.sin(around), 0, Mth.cos(around)));
            rod.heat = Math.max(rod.heat, Math.max(breath * 0.35F, spit * 0.75F) * (i < 4 ? 1 : 0.6F));
        }
        Vector3f push = now.aimed(0, 0, breath * 2.2F - Ease.hit(t, BoneBlaze.FIRE, 4) * 3.4F + spit * 1.4F);
        now.pose.head().move(push.x, push.y - breath, push.z).turn.mul(new Quaternionf().rotationX(spit * 0.24F - breath * 0.22F));
        now.pose.head().heat = Math.max(breath, spit);
        now.blend = 2.5F;
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the constantan ones move. All that they do is square. */
final class ConstantanMotions {
    private static final float SMALL = 0.875F;
    /** The middle of the shield of the Flicker, in its model. */
    private static final float MIDDLE = Moment.FEET - (float) ConstantanFlicker.SIZE * 8 / SMALL;
    private static final int FLICKER_RODS = 8;
    /** When each rod and the head hit the ground without the shield. */
    private static final float[] FALLS = {0, 1.5F, 0.5F, 2.5F, 1, 2, 0, 3, 1.5F};

    private ConstantanMotions() {
    }

    // The Flicker

    /** How much of its fire there is, from 0 to 1. */
    static float fire(ConstantanFlicker flicker, float partialTick) {
        if (!flicker.moves().is(Move.DAZE)) return flicker.isDoused() ? 0 : 1;
        if (flicker.moves().phase() < 3) return 0;
        return Ease.smooth(flicker.moves().ticks(partialTick), 5, ConstantanFlicker.SQUEEZES - 1);
    }

    static boolean isBlank(ConstantanFlicker flicker) {
        if (!flicker.moves().is(Move.DAZE)) return false;
        return flicker.moves().phase() == 0 && flicker.moves().ticks() >= 5 || flicker.moves().phase() == 1 && flicker.moves().ticks() < 12;
    }

    static void flicker(ConstantanFlicker flicker, Moment now) {
        switch (now.move) {
            case RAM -> ram(now, flicker.heading() == Direction.DOWN);
            case DAZE -> daze(now);
            default -> {
                if (!flicker.isDoused()) hold(now);
            }
        }
    }

    /** Each of its rods points at one of the corners of the shield, and those never turn. */
    private static void hold(Moment now) {
        for (int i = 0; i < FLICKER_RODS; i++) {
            float around = now.inWorld(Mth.PI / 4 + i % 4 * Mth.HALF_PI), x = Mth.cos(around) * Mth.SQRT_OF_TWO, z = Mth.sin(around) * Mth.SQRT_OF_TWO, y = i < 4 ? -1 : 1;
            float far = 6.4F + Mth.sin(now.age * 0.13F + i * 2.4F) * 0.45F + now.jolt * 4;
            Pose.Part rod = now.pose.rod(i).at(x * far + now.lagX * 0.5F, MIDDLE + y * far, z * far + now.lagZ * 0.5F).point(x, y, z);
            rod.heat = Math.max(rod.heat, now.jolt * 0.8F);
        }
        now.pose.head().move(0, 1 - now.jolt * 2, 0);
        // The new shield throws them outwards.
        now.blend = now.jolt > 0.4F ? 2.5F : 6;
    }

    /** A place in the square in front of it, or behind it. */
    private static Pose.Part square(int rod, float half, float z, float inwards) {
        int x = (rod & 1) * 2 - 1, y = (rod >> 1 & 1) * 2 - 1;
        return new Pose(1, 1).rod(0).at(x * half, MIDDLE + y * half, z).point(-x * inwards, -y * inwards, -1);
    }

    /** It leans back, pulls itself together, and then all of it goes ahead, or down on somebody. */
    private static void ram(Moment now, boolean down) {
        float t = now.ticks;
        if (now.phase == 3) {
            hold(now);
            if (!down) now.pose.head().move(0, 0, 2 * Ease.hit(t, 0, ConstantanFlicker.BRAKE)).turn.mul(new Quaternionf().rotationX(-0.3F * Ease.hit(t, 0, ConstantanFlicker.BRAKE)));
            return;
        }
        float back = now.phase == 0 ? Ease.smooth(t, 0, 10) : 0, tight = now.phase == 0 ? Ease.in(t, 6, ConstantanFlicker.WINDUP) : 0;
        float rush = now.phase == 1 ? Ease.out(t, 0, 4) : now.phase == 2 ? 1 : 0, press = now.phase == 2 ? 0.6F + 0.4F * Mth.sin(now.age * 0.7F) : 0;
        for (int i = 0; i < FLICKER_RODS; i++) {
            boolean front = i < 4;
            Pose.Part rod = now.pose.rod(i);
            if (now.phase == 0) {
                Pose.Part held = front ? square(i, 6 - tight, -6 + back * 5 + tight * 2, 0.35F) : square(i, 8 - tight * 2, 5 + back * 4 - tight * 3, 0.1F);
                rod.set(held);
                rod.heat = tight * 0.8F;
            } else {
                rod.set(front ? square(i, 7.5F + press, -11 - rush * 1.5F + press * 1.5F, -0.45F) : square(i, 6 + rush * 1.5F, 9 + rush * 2 - press * 3, 0.15F));
                rod.stretch = front ? 1 : 1 + 0.35F * rush * (1 - press);
                rod.heat = 0.45F + 0.4F * press;
            }
        }
        now.pose.head().move(0, 1.5F + back - rush, back * 2.5F - tight * 1.5F - rush * 3.5F - press * 1.2F).turn.mul(new Quaternionf().rotationX(-0.22F * back + tight * 0.4F + rush * 0.32F + press * 0.1F));
        now.pose.head().size = 1 - 0.07F * tight;
        now.pose.head().heat = tight * 0.4F + press * 0.35F;
        now.shake(tight * 0.35F + press * 0.3F);
        now.blend = now.phase == 0 ? 6 : 2;
        if (!down) return;
        // The same thing, face down.
        Quaternionf turn = new Quaternionf().rotationX(now.phase == 0 ? Mth.HALF_PI * Ease.smooth(t, 0, 9) : Mth.HALF_PI);
        Vector3f middle = new Vector3f(0, MIDDLE, 0);
        for (Pose.Part part : now.pose.parts) {
            turn.transform(part.at.sub(middle)).add(middle);
            part.turn.premul(turn);
        }
    }

    /** What is left of it on the ground, or half way up from there. */
    private static void daze(Moment now) {
        float t = now.ticks;
        if (now.phase == 0) {
            for (int i = 0; i <= FLICKER_RODS; i++) {
                float since = t - FALLS[i];
                if (since > 0) CopperMotions.fall(now.pose.parts[i], CopperMotions.lying(i), since, i);
            }
            now.blend = 2;
            return;
        }
        float up = now.phase == 1 ? t : ConstantanFlicker.RISES, groggy = now.phase == 2 ? Ease.smooth(t, 0, 4) * (1 - Ease.smooth(t, ConstantanFlicker.SHAKES - 8, ConstantanFlicker.SHAKES)) : 0;
        float tight = now.phase == 3 ? Ease.smooth(t, 0, ConstantanFlicker.SQUEEZES - 4) : 0, sway = Mth.sin(t * 0.62F) * groggy;
        for (int i = 0; i < FLICKER_RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            // Tired: low, and leaning against each other.
            float low = 1 - tight, late = Mth.sin(t * 0.62F - 0.9F - i % 3 * 0.35F) * groggy;
            rod.move(late * 1.6F, low * (i < 4 ? 3.5F : 1.5F), 0).lean(around, low * (0.16F + 0.07F * (i % 3)) + late * 0.12F);
            if (now.phase == 1) {
                // One after the other, slowly, and the last bit of the way they are dragged up.
                float begin = 2 + i * 1.3F, share = Ease.smooth(up, begin, begin + 15);
                rod.set(CopperMotions.lying(i).mix(rod, share));
                rod.at.y -= Mth.sin(share * Mth.PI) * 1.5F;
            }
            if (tight > 0) {
                Pose.Part pressed = new Pose(1, 1).rod(0).at(Mth.cos(around) * 5.2F, 7.5F + (i < 4 ? 0 : 1.2F), Mth.sin(around) * 5.2F).lean(around, -0.12F);
                rod.mix(pressed, tight);
                rod.stretch = 1 - 0.12F * tight;
                rod.heat = Ease.in(t, 6, ConstantanFlicker.SQUEEZES);
            }
        }
        Pose.Part head = now.pose.head();
        // It hangs its head, shakes it, and looks up again.
        head.move(sway * 1.2F, 2.5F * (1 - tight) + tight * 1.5F, 0);
        head.turn.mul(new Quaternionf().rotationYXZ(sway * 0.85F, 0.32F * (1 - groggy * 0.5F) * (1 - tight) + tight * 0.18F, Mth.cos(t * 0.62F) * groggy * 0.22F));
        if (now.phase == 1) {
            float share = Ease.smooth(up, 0, ConstantanFlicker.RISES - 6);
            head.set(CopperMotions.lying(FLICKER_RODS).mix(head, share));
            head.turn.premul(new Quaternionf().rotationZ(Mth.sin(up * 0.45F) * 0.14F * share));
        }
        if (now.phase == 3) {
            head.size = 1 - 0.1F * tight + 0.12F * Ease.part(t, ConstantanFlicker.SQUEEZES - 3, ConstantanFlicker.SQUEEZES);
            head.heat = Ease.in(t, 5, ConstantanFlicker.SQUEEZES) * 0.6F;
            now.shake(Ease.in(t, 2, ConstantanFlicker.SQUEEZES) * 0.55F);
        }
        now.blend = now.phase == 1 ? 1 : 4;
    }

    // The blaze

    static void blaze(ConstantanBlaze blaze, Moment now) {
        float hides = now.motion.approach(3, blaze.isHiding() ? 1 : 0, 0.08F);
        if (hides > 0) palisade(now, Ease.smooth(hides));
        switch (now.move) {
            case WALL -> wall(now);
            case CRUSH -> crush(now);
            default -> {
            }
        }
    }

    /** Three rods on each side of a square, upright. */
    private static Pose.Part stake(int rod, float half, float y, float gap) {
        int side = rod % 4, step = rod / 4 - 1;
        float x = side % 2 == 0 ? step * gap : side == 1 ? half : -half, z = side % 2 == 1 ? step * gap : side == 0 ? -half : half;
        return new Pose(1, -1).rod(0).at(x, y, z);
    }

    /** Hidden behind its walls it has some of its own, and keeps its head down. */
    private static void palisade(Moment now, float share) {
        float breath = Mth.sin(now.age * 0.09F);
        for (int i = 0; i < ConstantanBlaze.RODS; i++) {
            Pose.Part stake = stake(i, 7 + breath * 0.5F, 9 + Mth.sin(now.age * 0.12F + i * 1.1F) * 0.8F, 5.2F);
            now.pose.rod(i).mix(stake, share);
        }
        now.pose.head().move(0, share * (3.5F + breath * 0.4F), 0).turn.mul(new Quaternionf().rotationX(0.16F * share));
    }

    /** All of it pulls together, and then its rods show the wall that they have made: a square, where it looks. */
    private static void wall(Moment now) {
        float t = now.ticks, tight = Ease.smooth(t, 0, ConstantanBlaze.SQUEEZE - 2) * (1 - Ease.out(t, ConstantanBlaze.SQUEEZE, ConstantanBlaze.SQUEEZE + 2));
        float open = Ease.over(t, ConstantanBlaze.SQUEEZE, ConstantanBlaze.SQUEEZE + 4) * (t < ConstantanBlaze.SQUEEZE ? 0 : 1), back = Ease.smooth(t, ConstantanBlaze.WALL_END - 5, ConstantanBlaze.WALL_END);
        for (int i = 0; i < ConstantanBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            Pose.Part pressed = new Pose(1, -1).rod(0).at(Mth.cos(around) * 5, 4 + i / 4 * 3.4F, Mth.sin(around) * 5).lean(around, -0.15F);
            pressed.stretch = 0.85F;
            rod.mix(pressed, tight);
            if (open > 0) rod.mix(frame(now, i), Math.min(open, 1.15F) * (1 - back));
            rod.heat = Math.max(tight * 0.75F, open * (1 - back) * 0.6F);
        }
        Vector3f lean = now.aimed(0, 0, tight * 1.5F - open * (1 - back) * 1.8F);
        now.pose.head().move(lean.x, lean.y + tight * 2, lean.z).turn.mul(new Quaternionf().rotationX(0.25F * tight - 0.12F * open * (1 - back)));
        now.pose.head().size = 1 - 0.09F * tight;
        now.pose.head().heat = tight * 0.35F;
        now.shake(tight * 0.4F);
        now.blend = 4;
    }

    /** Its rods as a frame in front of it, three for each side. */
    private static Pose.Part frame(Moment now, int rod) {
        int side = rod % 4, step = rod / 4 - 1;
        float half = 12, along = step * 8;
        Vector3f at = side % 2 == 0 ? now.aimed(along, side == 0 ? -half : half, -7) : now.aimed(side == 1 ? half : -half, along, -7);
        Vector3f way = side % 2 == 0 ? now.aimed(1, 0, 0) : now.aimed(0, -1, 0);
        return new Pose(1, -1).rod(0).at(at.x, at.y + 6, at.z).point(way.x, way.y, way.z);
    }

    /** What its walls do its rods do as well, and it strains as if it had to hold all of that by itself. */
    private static void crush(Moment now) {
        float t = now.ticks;
        if (now.phase == 2) {
            float left = Ease.hit(t, 0, ConstantanBlaze.CALM);
            for (int i = 0; i < ConstantanBlaze.RODS; i++) {
                Pose.Part rod = now.pose.rod(i);
                float around = (float) Mth.atan2(rod.at.z, rod.at.x);
                rod.move(Mth.cos(around) * left * 5, 0, Mth.sin(around) * left * 5).lean(around, left * 0.5F);
            }
            now.blend = 3;
            return;
        }
        float shut = now.phase == 0 ? Ease.smooth(t, 6, ConstantanBlaze.SHRINK) : 1, up = now.phase == 0 ? 0 : height(t), half = Mth.lerp(shut, 13, 5.6F);
        float strain = 0.25F + shut * 0.6F;
        for (int i = 0; i < ConstantanBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            rod.set(stake(i, half, 12 - up * 11, Mth.lerp(shut, 7.5F, 3.4F)));
            rod.stretch = 1 + 0.25F * (1 - shut);
            rod.heat = Math.max(strain * 0.6F, now.jolt);
        }
        now.pose.head().move(0, 2.5F * shut - up * 5.5F + now.jolt * 2, 0).turn.mul(new Quaternionf().rotationX(0.22F * shut - up * 0.4F));
        now.pose.head().heat = Math.max(strain * 0.3F, now.jolt * 0.7F);
        now.shake(now.phase == 0 ? strain * 0.35F : 0.2F);
        now.blend = now.phase == 0 ? 6 : 2;
    }

    /** The same as whom it holds, but with nothing left out between two ticks. */
    private static float height(float t) {
        return ConstantanBlaze.height(Mth.positiveModulo(t - 1, ConstantanBlaze.BASH));
    }

    static void extras(ConstantanBlaze blaze, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!blaze.moves().is(Move.WALL)) return;
        float t = blaze.moves().ticks(partialTick), glow = Ease.in(t, 0, ConstantanBlaze.SQUEEZE) * (t < ConstantanBlaze.SQUEEZE ? 1 : 0), burst = Ease.hit(t, ConstantanBlaze.SQUEEZE, 7);
        Vec3 look = blaze.getViewVector(partialTick), at = new Vec3(0, 1.1, 0);
        Light.glow(poseStack, buffers, at, 1.1F + glow, Metal.CONSTANTAN.flame, glow * 0.8F);
        if (burst <= 0.02F) return;
        // The square between its rods lights up and flies ahead.
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(look), middle = at.add(look.scale(0.45 + (1 - burst) * 1.4));
        double half = 0.72 + (1 - burst) * 0.5;
        for (int i = 0; i < 4; i++) {
            Vec3 one = i % 2 == 0 ? side : up, other = i % 2 == 0 ? up : side;
            Vec3 edge = middle.add(other.scale(i < 2 ? half : -half));
            Light.bar(poseStack, buffers, edge.subtract(one.scale(half)), edge.add(one.scale(half)), Light.PIXEL, Light.mix(Metal.CONSTANTAN.flame, Metal.CONSTANTAN.core, 0.5F), burst, false);
        }
    }
}

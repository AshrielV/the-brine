package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the aluminum ones move: an acrobat whose rods are a fan, a dart and a skirt, and a swimmer whose head slips from one end to the other. */
final class AluminumMotions {
    /** Where the motion keeps how fast the fan turns, and how far it has turned. */
    private static final int PACE = 4, WHIRL = 5;
    /** The point around which the Flicker and the blaze tip over, in pixels of the model. */
    private static final float TAIL = 1;
    private static final float WAIST = 9, HEART = 9.6F;

    private AluminumMotions() {
    }

    private static Pose.Part part(int hot) {
        return new Pose(1, hot).rod(0);
    }

    /** Turns up into this direction of the model, or only a share of the way. */
    private static Quaternionf arc(Vector3f to, float share) {
        Vector3f way = new Vector3f(to).normalize();
        float angle = (float) Math.acos(Mth.clamp(-way.y, -1, 1));
        Vector3f axis = new Vector3f(-way.z, 0, way.x);
        if (axis.lengthSquared() < 1.0E-5F) axis.set(1, 0, 0);
        return new Quaternionf().rotationAxis(angle * share, axis.normalize());
    }

    /** Tips all of it over around its middle. The head does not have to go along all the way. */
    private static void tip(Pose pose, float middle, Quaternionf turn, float head) {
        for (int i = 0; i < pose.parts.length; i++) {
            Pose.Part part = pose.parts[i];
            turn.transform(part.at.sub(0, middle, 0)).add(0, middle, 0);
            part.turn.premul(i < pose.rods ? turn : new Quaternionf().slerp(turn, head));
        }
    }

    // The Flicker

    static void flicker(AluminumFlicker flicker, Moment now) {
        float t = now.ticks, goal = switch (now.move) {
            case LEAP -> switch (now.phase) {
                case 0 -> 0.15F + Ease.in(t, 0, AluminumFlicker.WIND);
                case 1 -> 1.15F;
                case 2 -> 0.8F;
                case 3 -> 0.6F;
                default -> 0.02F;
            };
            case DANCE -> 0.5F;
            default -> 0.06F;
        };
        float whirl = now.motion.run(WHIRL, now.motion.approach(PACE, goal, 0.15F));
        switch (now.move) {
            case LEAP -> leap(flicker, now, whirl);
            case JAB -> jab(now);
            case DANCE -> dance(flicker, now, whirl);
            case WHEEL -> wheel(flicker, now);
            default -> {
                if (flicker.isDoused()) return;
                // Light on its feet: the rods sway outwards one after the other.
                for (int i = 0; i < now.pose.rods; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    float around = (float) Mth.atan2(rod.at.z, rod.at.x), sway = 0.5F + 0.5F * Mth.sin(now.age * 0.11F - i * 0.8F);
                    rod.move(Mth.cos(around) * sway, -sway * 0.7F, Mth.sin(around) * sway).lean(around, -0.1F - sway * 0.24F);
                }
            }
        }
    }

    /** A rod that sticks out from the middle like an arm, at this height, lifted by this angle. */
    private static Pose.Part arm(float around, float shoulder, float reach, float lift) {
        float flat = Mth.cos(lift), up = Mth.sin(lift), x = Mth.cos(around) * flat, z = Mth.sin(around) * flat;
        return part(1).at(x * reach, shoulder - up * reach, z * reach).point(x, -up, z);
    }

    private static void leap(AluminumFlicker flicker, Moment now, float whirl) {
        float t = now.ticks;
        Pose.Part head = now.pose.head();
        switch (now.phase) {
            case 0 -> {
                // The arms go out and become a fan, and it goes down on its knees.
                float out = Ease.over(t, 0, 8), dip = Ease.smooth(t, 3, AluminumFlicker.WIND);
                for (int i = 0; i < now.pose.rods; i++) {
                    Pose.Part rod = now.pose.rod(i).mix(arm(i * Mth.PI / 4 + whirl, 10, 8, -0.12F * dip), Mth.clamp(out, 0, 1));
                    rod.move(0, dip * 2.5F, 0).heat = Ease.part(t, 0, AluminumFlicker.WIND) * 0.5F;
                    rod.stretch = 1 + 0.15F * dip;
                }
                head.move(0, dip * 4, 0).stretch = 1 - dip * 0.12F;
                now.blend = 4;
            }
            case 1 -> {
                // The fan always lies across the way it is going, all along the bow of the leap.
                float share = t / AluminumFlicker.RISE;
                Vector3f way = now.local(AluminumFlicker.slope(flicker.heading(), share), 1);
                for (int i = 0; i < now.pose.rods; i++) {
                    Pose.Part rod = now.pose.rod(i);
                    rod.set(arm(i * Mth.PI / 4 + whirl, WAIST, 8.4F, -0.3F * (1 - share)));
                    rod.stretch = 1.2F;
                    rod.heat = 0.5F - share * 0.2F;
                }
                head.at(0, 2.5F, 0);
                tip(now.pose, WAIST, arc(way, 1), 0.55F);
                now.blend = 4;
            }
            case 2 -> {
                // All of them rise over its head and close like a flower, while it turns on the spot.
                float up = Ease.smooth(t, 0, 7), tall = Ease.smooth(t, 3, 9), gather = Ease.smooth(t, AluminumFlicker.PIROUETTE - 3, AluminumFlicker.PIROUETTE);
                for (int i = 0; i < now.pose.rods; i++) {
                    boolean tip = (i & 1) == 0;
                    Pose.Part rod = now.pose.rod(i);
                    rod.set(arm(i * Mth.PI / 4 + whirl, Mth.lerp(up, WAIST, 4), 8.4F + (tip ? 4.5F : 0) * tall, up * (tip ? 1.47F : 1.3F)));
                    rod.stretch = 1.2F - 0.1F * up;
                    rod.heat = 0.3F + 0.3F * gather;
                }
                float spin = Ease.smooth(t, 0, AluminumFlicker.PIROUETTE) * Mth.TWO_PI * 2;
                head.at(0, 4, 0).turn.rotationY(spin).mul(new Quaternionf().slerp(now.aim, gather));
                for (Pose.Part part : now.pose.parts) part.move(0, -2 * tall + gather * 1.5F, 0);
                now.blend = 5;
            }
            case 3 -> {
                // Head over heels, and then it is a dart: a tip, the head behind it, and four fins.
                float over = Ease.smooth(t, 0, 4), fins = Ease.smooth(t, 0, 4);
                for (int i = 0; i < now.pose.rods; i++) {
                    float around = i * Mth.PI / 4 + whirl;
                    Pose.Part rod = now.pose.rod(i);
                    if ((i & 1) == 0) rod.set(arm(around, 4, 12, 1.5F));
                    else {
                        rod.set(arm(around, 4, 8.4F, 1.3F));
                        rod.mix(part(1).at(Mth.cos(around) * 4.4F, 13.5F, Mth.sin(around) * 4.4F).lean(around, -0.4F), fins);
                    }
                    rod.stretch = 1.1F + 0.2F * over;
                    rod.heat = 0.6F;
                }
                // It looks where it falls.
                head.at(0, 4, 0).turn.rotationX(-Mth.HALF_PI * over);
                head.stretch = 1 + 0.1F * over;
                tip(now.pose, 6, arc(now.local(flicker.heading(), 1), over), 1);
                now.blend = 1.5F;
            }
            default -> {
                pose(now, t);
                now.blend = 3;
            }
        }
    }

    /** One leg to stand on, both arms up: it has come down, and stays like that until somebody claps or hits it. */
    private static void pose(Moment now, float t) {
        float squash = Ease.hit(t, 0, 8), flung = Ease.hit(t, 0, 7), breath = Mth.sin(now.age * 0.55F) * 0.5F, sway = Mth.sin(now.age * 0.17F) * 0.06F;
        for (int i = 0; i < now.pose.rods; i++) {
            float around = i * Mth.PI / 4;
            Pose.Part rod = now.pose.rod(i);
            if ((i & 1) == 0) {
                // Those it stands on.
                rod.set(part(1).at(Mth.cos(around) * (2.5F + squash * 3.5F), 16 + squash * 2.5F, Mth.sin(around) * (2.5F + squash * 3.5F)).lean(around, -0.12F - squash * 0.8F));
            } else rod.set(arm(around, 9 + squash * 4 + breath * 0.6F, 7.8F, 0.45F - flung * 0.75F + sway * (i < 4 ? 1 : -1)));
            rod.heat = 0.6F * (1 - Ease.part(t, 0, 9));
        }
        now.pose.head().move(0, squash * 5 - 0.5F + breath, 0).stretch = 1 - squash * 0.2F;
    }

    private static void jab(Moment now) {
        float t = now.ticks, strike = Ease.in(t, AluminumFlicker.JAB - 2.5F, AluminumFlicker.JAB), home = Ease.smooth(t, AluminumFlicker.JAB + 1.5F, AluminumFlicker.JAB_END), back = Ease.smooth(t, 0, AluminumFlicker.JAB - 2.5F) * (1 - strike);
        pose(now, 20);
        float out = strike * (1 - home), turn = back * 0.7F - out * 0.8F;
        // The whole of it turns into the stab, like a fencer.
        for (int i = 0; i < now.pose.rods; i++) {
            now.pose.rod(i).at.rotateY(turn);
            now.pose.rod(i).turn.premul(new Quaternionf().rotationY(turn));
        }
        Vector3f at = now.aimed(-2.5F * (1 - strike), 3, -5 + back * 8 - out * 27), way = now.aimed(-0.15F * back, 0, -1);
        Pose.Part rod = now.pose.rod(1).mix(part(1).at(at.x, at.y + 5, at.z).point(way.x, way.y, way.z), Math.max(back, 1 - home));
        rod.stretch = 1 + out * 1.1F;
        rod.heat = Math.max(out * 0.8F, now.jolt);
        Vector3f lunge = now.aimed(0, 0, back * 2.5F - out * 5);
        now.pose.head().move(lunge.x, lunge.y, lunge.z).turn.mul(new Quaternionf().rotationZ(turn * 0.25F));
        now.blend = 3;
    }

    /** Two hops. Its rods are a skirt that flies up, and on the second one half of them go up over its head. Its eyes stay on whom it leaves for as long as they can. */
    private static void dance(AluminumFlicker flicker, Moment now, float whirl) {
        int hop = Math.min((int) (now.ticks / AluminumFlicker.HOP), 1);
        float share = now.ticks / AluminumFlicker.HOP - hop, air = Mth.sin(Mth.clamp(share, 0, 1) * Mth.PI), turn = Ease.smooth(share, 0.35F, 0.95F) * Mth.TWO_PI * (hop == 0 ? 1 : -1);
        for (int i = 0; i < now.pose.rods; i++) {
            float around = i * Mth.PI / 4 + whirl;
            Pose.Part rod = now.pose.rod(i), skirt = arm(around, 9.5F, 6.8F, -0.85F + air * 0.75F);
            rod.set(skirt);
            if (hop == 1 && (i & 1) == 0) rod.mix(arm(around, 5, 9, 1.15F), Ease.smooth(share, 0, 0.35F) * (1 - Ease.smooth(share, 0.7F, 1)));
            rod.heat = air * 0.3F;
        }
        now.pose.head().move(0, -air * 1.5F, 0).turn.premul(new Quaternionf().rotationY(turn));
        Vector3f way = now.local(flicker.heading(), 1);
        if (way.lengthSquared() > 0.01F) {
            way.normalize().mul(0.45F * Mth.cos(share * Mth.PI));
            tip(now.pose, 12, arc(way.add(0, -1, 0), 1), 0.7F);
        }
        now.blend = 4;
    }

    /** Its rods are the spokes, and its head is the hub. */
    private static void wheel(AluminumFlicker flicker, Moment now) {
        Vector3f way = now.local(flicker.heading(), 1).normalize(), axis = new Vector3f(-way.z, 0, way.x).normalize();
        float share = Ease.part(now.ticks, 0, AluminumFlicker.WHEEL), roll = Mth.TWO_PI * (share * 0.7F + Ease.smooth(share) * 0.3F), out = Ease.smooth(now.ticks, 0, 2.5F) * (1 - Ease.smooth(now.ticks, AluminumFlicker.WHEEL - 2, AluminumFlicker.WHEEL + 1));
        for (int i = 0; i < now.pose.rods; i++) {
            float angle = i * Mth.PI / 4 + roll, ahead = Mth.sin(angle), up = Mth.cos(angle);
            Pose.Part spoke = part(1).at(way.x * ahead * 8.6F, 11 - up * 8.6F, way.z * ahead * 8.6F).point(way.x * ahead, -up, way.z * ahead);
            now.pose.rod(i).mix(spoke, out);
            now.pose.rod(i).heat = out * 0.35F;
        }
        now.pose.head().at.lerp(new Vector3f(0, 11, 0), out);
        now.pose.head().turn.premul(new Quaternionf().rotationAxis(roll, axis));
        now.blend = 3;
    }

    // The blaze

    static void blaze(AluminumBlaze blaze, Moment now) {
        float upper = Ease.smooth((blaze.slip(now.partialTick) + 1) / 2), lower = 1 - upper, pass = upper * lower * 4;
        float haste = blaze.haste(now.partialTick), rotor = blaze.rotor(now.partialTick), front = upper - lower, stroke = Mth.sin(now.age * 0.42F) * Math.min(haste, 1);
        float coil = 0, rush = 0;
        if (now.move == Move.PASS) {
            coil = now.phase == 0 ? Ease.smooth(now.ticks, 0, AluminumBlaze.COIL - 2) : now.phase == 1 ? 1 - Ease.out(now.ticks, 0, 3) : 0;
            rush = now.phase == 1 ? Ease.over(now.ticks, 1, 6) : now.phase == 2 ? 1 - Ease.smooth(now.ticks, 0, AluminumBlaze.RECOVER) : 0;
            now.blend = 2;
        }
        // Like a funnel towards the ground, then a clenched fist, then as far apart as it can.
        float funnel = 0, buzz = 0, blast = 0;
        if (now.move == Move.UPDRAFT) {
            float t = now.ticks;
            switch (now.phase) {
                case 0 -> funnel = 0.45F * Ease.smooth(t, 4, 20);
                case 1 -> funnel = (0.45F + 0.55F * Ease.over(t, 0, 8)) * (1 - Ease.smooth(t, AluminumBlaze.DRAW - 8, AluminumBlaze.DRAW));
                case 2 -> buzz = Ease.smooth(t, 0, 3);
                case 3 -> {
                    buzz = 1 - Ease.out(t, 0, 2);
                    blast = Ease.over(t, 0, 4);
                }
                default -> blast = 1 - Ease.smooth(t, 0, AluminumBlaze.RECOVER);
            }
            coil = buzz * 0.9F;
            now.blend = 2;
        }
        // Along its axis and away from it.
        float length = 1 - 0.58F * coil + 0.3F * rush, width = (1 - 0.42F * coil - 0.28F * rush) * (1 + 0.1F * stroke) + now.jolt * 0.5F;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            int ring = i / 4;
            if (ring == 1) {
                // The rotor. It makes room for the head when that comes through.
                float around = i * Mth.HALF_PI + rotor, x = Mth.cos(around), z = Mth.sin(around), radius = 5.4F + pass * 5 - coil * 1.2F + rush;
                rod.at(x * radius, HEART - 1.2F * length, z * radius).point(x, -0.14F * front, z);
                rod.stretch = 1 + 0.12F * Math.min(haste, 1) + 0.15F * rush;
                rod.move(x * (blast * 5 + funnel * 1.6F), 0, z * (blast * 5 + funnel * 1.6F));
                rod.heat = Math.max(0.12F + 0.22F * Math.min(haste, 1), Math.max(coil * 0.85F, rush * 0.6F));
                continue;
            }
            float around = (float) Mth.atan2(rod.at.z - now.lagZ * (0.2F + ring * 0.35F), rod.at.x - now.lagX * (0.2F + ring * 0.35F));
            boolean top = ring == 0;
            // The ring around its head is the wide one. When the head goes to the other end, the two swap their places, and their rods turn over.
            float wide = top ? upper : lower, radius = (Mth.lerp(wide, 4.8F, 9) + pass * 2.2F) * width, along = Mth.lerp(wide, 5.6F, 7.4F) * length * (top ? 1 : -1);
            rod.at(Mth.cos(around) * radius, HEART - along, Mth.sin(around) * radius).lean(around, Mth.PI * lower - (0.1F + 0.3F * stroke) * front * Math.min(haste, 1) + coil * 0.25F * (top ? -1 : 1));
            rod.stretch = 1 + 0.15F * rush;
            float tail = 1 - wide, pulse = funnel * tail * (0.85F + 0.15F * Mth.sin(now.age * 0.9F - i));
            float out = pulse * 5.5F + blast * 6 - funnel * wide * 2;
            rod.move(Mth.cos(around) * out, 0, Mth.sin(around) * out).lean(around, Mth.PI * lower + (pulse * 0.75F + blast * 1.1F) * (top ? -1 : 1) * TAIL);
            rod.heat = Math.max(Math.max(coil * 0.85F, blast * 0.8F), Math.max(rush * 0.5F, pulse * 0.35F));
        }
        now.look(0, HEART - front * 9.6F * (1 - 0.42F * coil + 0.2F * rush), 0);
        now.pose.head().stretch = 1 + pass * 0.12F;
        now.pose.head().heat = coil * 0.7F;
        if (coil > 0) now.shake(coil * coil * (buzz > 0 ? 1.1F : 0.55F));
        tip(now.pose, HEART, arc(now.local(blaze.axis(now.partialTick), 1), 1), 0.2F);
        float fallen = blaze.fallen(now.partialTick);
        if (fallen > 0) CopperMotions.pile(now, fallen);
    }
}

package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.AluminumBlaze;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.ConstantanBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.DawnstoneBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.GoldBlaze;
import io.github.ashrielv.thebrine.metal.InvarBlaze;
import io.github.ashrielv.thebrine.metal.IronBlaze;
import io.github.ashrielv.thebrine.metal.LeadBlaze;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.github.ashrielv.thebrine.metal.PlatinumBlaze;
import io.github.ashrielv.thebrine.metal.SilverBlaze;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the metal blazes move. The rods 0 to 3 are the upper ring, 4 to 7 the middle one and 8 to 11 the lower one, like those of vanilla's. */
final class BlazeMotions {
    private static final float[] RADIUS = {9, 7, 5}, HEIGHT = {2, 6, 15}, SPEED = {-0.1F * Mth.PI, 0.03F * Mth.PI, -0.05F * Mth.PI}, PHASE = {0, Mth.PI / 4, 0.47F};
    /** Where the motion keeps what it knows about each rod. */
    private static final int RODS = MetalBlaze.RODS, FIRST = 8, SECOND = FIRST + RODS, THIRD = SECOND + RODS;

    private BlazeMotions() {
    }

    static void animate(MetalBlaze blaze, Moment now) {
        for (int i = 0; i < RODS; i++) orbit(now, i, now.pose.rod(i));
        now.look(0, Mth.cos(now.age * 0.09F) * 0.4F, 0);
        if (blaze instanceof LeadBlaze lead) lead(lead, now);
        else if (blaze instanceof PlatinumBlaze platinum) platinum(now);
        else if (blaze instanceof GoldBlaze gold) gold(gold, now);
        else if (blaze instanceof IronBlaze iron) iron(iron, now);
        else if (blaze instanceof DawnstoneBlaze dawnstone) dawnstone(dawnstone, now);
        else if (blaze instanceof SilverBlaze silver) silver(silver, now);
        else if (blaze instanceof CopperBlaze copper) CopperMotions.blaze(copper, now);
        else if (blaze instanceof TinBlaze tin) TinMotions.blaze(tin, now);
        else if (blaze instanceof ZincBlaze zinc) ZincMotions.blaze(zinc, now);
        else if (blaze instanceof AluminumBlaze aluminum) AluminumMotions.blaze(aluminum, now);
        else if (blaze instanceof ElectrumBlaze electrum) ElectrumMotions.blaze(electrum, now);
        else if (blaze instanceof NickelBlaze nickel) NickelMotions.blaze(nickel, now);
        else if (blaze instanceof BronzeBlaze bronze) BronzeMotions.blaze(bronze, now);
        else if (blaze instanceof BrassBlaze brass) BrassMotions.blaze(brass, now);
        else if (blaze instanceof ConstantanBlaze constantan) ConstantanMotions.blaze(constantan, now);
        else if (blaze instanceof InvarBlaze invar) InvarMotions.blaze(invar, now);
        else if (blaze instanceof MithrilBlaze mithril) MithrilMotions.blaze(mithril, now);
        else if (blaze instanceof UraniumBlaze uranium) UraniumMotions.blaze(uranium, now);
        else if (blaze instanceof BoneBlaze bone) BronzeMotions.bone(bone, now);
    }

    private static float around(Moment now, int rod) {
        int ring = rod / 4;
        return PHASE[ring] + rod * Mth.HALF_PI + now.spin * SPEED[ring];
    }

    /** Vanilla's circles, with rods that trail behind when it moves. */
    private static Pose.Part orbit(Moment now, int rod, Pose.Part part) {
        int ring = rod / 4;
        float around = around(now, rod), lag = 0.2F + ring * 0.35F;
        float bob = ring == 2 ? Mth.cos((rod * 1.5F + now.age) * 0.5F * 0.6F) : Mth.cos((rod * 2 + now.age) * 0.25F);
        return part.at(Mth.cos(around) * RADIUS[ring] + now.lagX * lag, HEIGHT[ring] + bob, Mth.sin(around) * RADIUS[ring] + now.lagZ * lag);
    }

    private static Pose.Part part() {
        return new Pose(1, -1).rod(0);
    }

    // Lead: the lower ring becomes four long arms, and single rods become missiles.

    private static void lead(LeadBlaze blaze, Moment now) {
        float pace = blaze.spinner().pace();
        if (now.move == Move.SPIN) {
            float out = Ease.over(now.total, 0, 14) * (now.phase == 0 ? 1 : 1 - Ease.smooth(now.ticks, 0, LeadBlaze.WIND_DOWN)), whirl = blaze.spinner().angle(now.partialTick);
            for (int arm = 0; arm < LeadBlaze.ARMS; arm++) {
                float around = now.inWorld(whirl + arm * Mth.HALF_PI), x = Mth.cos(around), z = Mth.sin(around), radius = LeadBlaze.armRadius(pace) * out;
                Pose.Part rod = now.pose.rod(8 + arm);
                rod.mix(part().at(x * radius, 12 - pace * 2, z * radius).point(x + z * pace * 0.22F, 0.1F * (1 - pace), z - x * pace * 0.22F), Mth.clamp(out, 0, 1));
                rod.size = 1 + 0.15F * out;
                rod.heat = Math.max(pace * 0.5F * out, now.jolt);
            }
            for (int i = 0; i < 8; i++) {
                float around = around(now, i), push = pace * (i < 4 ? 1.5F : 3);
                now.pose.rod(i).move(Mth.cos(around) * push, 0, Mth.sin(around) * push).lean(around, -pace * 0.45F * out);
            }
            now.pose.head().move(0, Mth.sin(now.age * 1.3F) * pace * 0.35F, 0);
            if (now.phase == 1) now.blend = 2;
        }
        for (int i = 4; i < 8; i++) {
            // Those that it has thrown grow back.
            boolean gone = blaze.isSpecial(i);
            float size = now.motion.approach(FIRST + i, gone ? 0 : 1, gone ? 1 : 0.06F);
            now.pose.rod(i).size = size;
            now.pose.rod(i).heat = Math.max(now.pose.rod(i).heat, (1 - size) * 0.9F);
        }
        if (now.move != Move.HURL) return;
        float t = now.ticks, rise = Ease.smooth(t, 0, LeadBlaze.RAISED), aim = Ease.smooth(t, 6, 18), hot = Ease.part(t, LeadBlaze.RAISED, LeadBlaze.HOT);
        float pull = Ease.smooth(t, LeadBlaze.HOT - 3, LeadBlaze.HURL - 1), kick = Ease.hit(t, LeadBlaze.HURL, 13);
        int thrown = blaze.activeRod();
        if (!blaze.isSpecial(thrown)) {
            Vector3f way = now.aimed(0, 0, -1);
            float shake = hot * hot * 1.1F;
            Pose.Part held = part().at(way.x * -pull * 5 + Mth.sin(now.age * 4.9F) * shake, -14 - way.y * pull * 5 + Mth.sin(now.age * 6.1F) * shake * 0.7F, way.z * -pull * 5 + Mth.cos(now.age * 5.3F) * shake);
            held.turn.slerp(part().point(way.x, way.y, way.z).turn, aim);
            Pose.Part rod = now.pose.rod(thrown).mix(held, rise);
            rod.size = 1 + 0.25F * hot;
            rod.heat = hot;
        }
        for (int i = 0; i < RODS; i++) {
            if (i == thrown) continue;
            // The others duck, and get blown apart when it goes off.
            float around = around(now, i);
            now.pose.rod(i).move(Mth.cos(around) * (kick * 4 - hot * 0.8F), hot * (1 - kick) * 1.2F, Mth.sin(around) * (kick * 4 - hot * 0.8F)).lean(around, kick * 0.6F);
        }
        Vector3f back = now.aimed(0, 0, kick * 3);
        now.pose.head().move(back.x, back.y + hot * (1 - kick), back.z);
        now.pose.head().turn.mul(new Quaternionf().rotationX(-0.25F * hot * (t < LeadBlaze.HURL ? 1 : 0) + kick * 0.35F));
    }

    // Platinum: three wheels around its head, then a spinning lance.

    private static final float SPIN_UP = PlatinumBlaze.FIRE - PlatinumBlaze.SNAP, FASTEST = 0.95F;

    /** How far its head has rolled. */
    private static float roll(float total) {
        float t = total - PlatinumBlaze.SNAP;
        if (t <= 0) return 0;
        return t < SPIN_UP ? FASTEST * t * t / (2 * SPIN_UP) : FASTEST * (SPIN_UP / 2 + t - SPIN_UP);
    }

    private static void platinum(Moment now) {
        if (now.move != Move.BEAM) return;
        if (now.phase >= 2) {
            // Back into the circles, the outermost ones last.
            now.blend = PlatinumBlaze.FOLD;
            return;
        }
        now.blend = now.phase == 0 ? 0.01F : 3;
        float t = now.phase == 0 ? now.ticks : PlatinumBlaze.FIRE + now.ticks, total = now.total, roll = roll(total);
        float power = Ease.part(t, PlatinumBlaze.SNAP, PlatinumBlaze.FIRE), shining = now.phase == 1 ? 1 : 0, start = now.phase == 1 ? Ease.hit(now.ticks, 0, 8) : 0;
        for (int i = 0; i < RODS; i++) {
            int wheel = 2 - i / 4, place = i % 4;
            // One after the other they swing out of their circles and into the wheels.
            float out = Ease.over(t, place * 1.6F + wheel * 2.5F, 15 + place * 1.6F + wheel * 2.5F);
            float speed = (wheel == 1 ? -1 : 1) * (0.055F + 0.02F * wheel), drive = Ease.in(t, 10, PlatinumBlaze.FIRE) * 1.6F + shining * now.ticks * 0.16F;
            float around = place * Mth.HALF_PI + wheel * Mth.PI / 4 + now.age * speed + drive * (wheel == 1 ? -1 : 1);
            float x = Mth.cos(around), y = Mth.sin(around);
            float radius = 10 + wheel * 9 - power * wheel * 2.5F + Mth.sin(now.age * 0.5F + wheel * 2) * shining * 0.7F + start * wheel * 3;
            Vector3f at = now.aimed(x * radius, y * radius, wheel * 2.2F + 0.5F - power * wheel), way = now.aimed(x, y, -0.12F * wheel);
            Pose.Part rod = now.pose.rod(i).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), Mth.clamp(out, 0, 1.1F));
            rod.heat = power * (wheel == 0 ? 0.95F : 0.55F);
            if (wheel != 0) continue;
            // The innermost ones draw back, and then snap to its temples.
            float draw = Ease.smooth(t, PlatinumBlaze.SNAP - 7, PlatinumBlaze.SNAP - 2), snap = Ease.in(t, PlatinumBlaze.SNAP - 3, PlatinumBlaze.SNAP), hit = Ease.hit(t, PlatinumBlaze.SNAP, 6);
            float turned = place * Mth.HALF_PI + now.age * speed * (1 - snap) + drive * (1 - snap) + roll;
            float tx = Mth.cos(turned), ty = Mth.sin(turned), near = 5.1F + hit * 1.2F;
            rod.move(way.x * draw * (1 - snap) * 4, way.y * draw * (1 - snap) * 4, way.z * draw * (1 - snap) * 4);
            Vector3f temple = now.aimed(tx * near, ty * near, -2.6F - power * 0.8F), ahead = now.aimed(-tx * 0.05F, -ty * 0.05F, -1);
            rod.mix(part().at(temple.x, temple.y, temple.z).point(ahead.x, ahead.y, ahead.z), snap);
            rod.heat = Math.max(rod.heat, hit);
        }
        Pose.Part head = now.pose.head();
        Vector3f recoil = now.aimed(0, 0, start * 3 + shining * 0.8F);
        head.move(recoil.x, recoil.y, recoil.z).turn.mul(new Quaternionf().rotationZ(roll));
        head.heat = power * 0.75F;
        now.shake(power * 0.18F + shining * 0.2F);
    }

    // Gold: the lower ring holds what it reaches out with.

    private static void gold(GoldBlaze blaze, Moment now) {
        float tied = Ease.smooth(blaze.tether(now.partialTick));
        for (int i = 8; i < RODS; i++) {
            int arm = i - 8;
            float grown = Ease.smooth(blaze.arm(arm, now.partialTick)), reach = blaze.reach(arm, now.partialTick), around = around(now, i);
            Pose.Part rod = now.pose.rod(i);
            // They close around the tether like a hand.
            float held = i * Mth.HALF_PI + now.age * 0.1F;
            rod.mix(part().at(Mth.cos(held) * 2.6F, 15.5F, Mth.sin(held) * 2.6F).lean(held, 0.25F), tied);
            // Or each of them swings an arm, on its own side.
            float side = shoulder(arm), x = Mth.cos(side), z = Mth.sin(side);
            rod.mix(part().at(x * (7.5F - reach * 2), 13 + reach * 4, z * (7.5F - reach * 2)).lean(side, -0.9F + reach * 0.7F), grown);
            rod.heat = Math.max(tied * 0.4F, grown * (0.25F + reach * 0.75F));
        }
        float flight = Math.min(Mth.sqrt(now.lagX * now.lagX + now.lagZ * now.lagZ) / 5, 1);
        for (int i = 0; i < 8; i++) now.pose.rod(i).turn.premul(new Quaternionf().rotationXYZ(now.lagZ * 0.08F * flight, 0, -now.lagX * 0.08F * flight));
    }

    /** The angle in the model at which this arm begins. */
    static float shoulder(int arm) {
        return (arm * 2 + 1) * Mth.PI / 4;
    }

    // Iron: crosses for shields, and a nozzle for its breath.

    private static void iron(IronBlaze blaze, Moment now) {
        float guard = now.motion.approach(4, blaze.isGuarding() ? 1 : 0, 1F / IronBlaze.RAISE), wide = Ease.over(guard, 0.1F, 0.8F);
        int down = 0;
        for (int i = 0; i < IronBlaze.SHIELDS; i++) if (blaze.isGuarding() && !blaze.isUp(i)) down++;
        int fallen = 0;
        for (int i = 0; i < IronBlaze.SHIELDS; i++) {
            boolean up = blaze.isUp(i);
            // The uprights without a cross stay behind its back.
            float slot = up || !blaze.isGuarding() ? blaze.slot(i) : 180 + (fallen++ - (down - 1) / 2F) * (down == 4 ? 90 : 48);
            float facing = now.motion.turn(FIRST + i, slot * Mth.DEG_TO_RAD, 0.32F), x = -Mth.sin(facing), z = -Mth.cos(facing);
            // A little life, so that they do not look like a statue.
            float sway = Mth.sin(now.age * 0.13F + i * 1.6F) * 0.4F, radius = 7 + wide * 3 - now.jolt * 1.5F;
            Pose.Part upright = now.pose.rod(IronBlaze.UPRIGHT + i);
            upright.mix(part().at(x * radius, 7 + sway, z * radius), wide);

            int rod = IronBlaze.CROSSWISE + i;
            float locked = now.motion.approach(SECOND + i, up ? 1 : 0, up ? 1F / IronBlaze.RAISE : 0.075F), since = now.motion.since(THIRD + i, up);
            Pose.Part cross = part().at(x * (radius + 2), 5.6F + sway, z * (radius + 2)).point(z, 0, -x), lower = now.pose.rod(rod);
            if (up) {
                // Floats up outside of the ring, and snaps in.
                float rise = Ease.smooth(locked, 0, 0.72F), snap = Ease.in(locked, 0.72F, 1);
                Pose.Part above = part().at(x * (radius + 6), 5.6F + sway, z * (radius + 6)).point(z, 0, -x);
                lower.mix(above, rise).mix(cross, snap);
                lower.heat = Ease.hit(since, IronBlaze.RAISE, 8) * 0.9F;
                upright.heat = lower.heat;
            } else if (locked > 0) {
                // Knocked off: flies outwards, tumbles and drops into the lower circle.
                float t = 1 - locked, hop = Mth.sin(t * Mth.PI);
                Pose.Part orbit = orbit(now, rod, part());
                lower.set(cross);
                lower.mix(orbit, Ease.smooth(t)).move(x * hop * 7, -hop * 2.5F, z * hop * 7);
                lower.turn.premul(new Quaternionf().rotationAxis((1 - Ease.out(t, 0, 1)) * -7, z, 0, -x));
            }
            lower.dull = now.motion.approach(SECOND + 4 + i, up || !blaze.isGuarding() ? 0 : 0.8F, 0.06F);
        }
        if (now.move == Move.FAN) FanMotions.blaze(now);
        if (now.move != Move.BREATH) return;
        float t = now.ticks, open = now.phase == 0 ? 0 : now.phase == 1 ? Ease.over(t, 0, 5) : 1 - Ease.smooth(t, 0, IronBlaze.SETTLE);
        float inhale = now.phase == 0 ? Ease.smooth(t, 0, IronBlaze.INHALE - 1) : 0;
        for (int i = 0; i < 4; i++) {
            float around = i * Mth.HALF_PI + now.age * 0.2F, x = Mth.cos(around), y = Mth.sin(around), radius = now.phase == 0 ? 7 : 6 + Mth.sin(now.age * 1.5F + i * 2) * 0.4F;
            Vector3f at = now.aimed(x * radius, y * radius, now.phase == 0 ? 1.5F : -5), way = now.aimed(x * 0.5F, y * 0.5F, -1);
            now.pose.rod(i).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), Math.max(open, inhale));
            now.pose.rod(i).heat = Math.max(open, inhale) * 0.85F;
        }
        Vector3f recoil = now.aimed(0, 0, open * 1.2F + inhale * 2);
        now.pose.head().move(recoil.x, recoil.y, recoil.z).turn.mul(new Quaternionf().rotationX(-inhale * 0.3F));
        now.pose.head().heat = Math.max(open * 0.6F, inhale * 0.4F);
        now.pose.head().size = 1 + inhale * 0.08F;
        now.blend = 4;
    }

    // Dawnstone: rods like rifles, and a cone for the big one.

    private static void dawnstone(DawnstoneBlaze blaze, Moment now) {
        for (int i = 0; i < RODS; i++) {
            boolean spent = blaze.isSpecial(i);
            // Loses its color at once, and flares up when it is charged again.
            float since = now.motion.since(FIRST + i, !spent);
            float dull = now.motion.approach(SECOND + i, spent ? 1 : 0, spent ? 0.12F : 0.08F);
            now.pose.rod(i).dull = dull;
            now.pose.rod(i).heat = spent ? 0 : Ease.hit(since, 0, 16);
        }
        if (now.move == Move.RAY) {
            float t = now.ticks, up = Ease.over(t, 0, DawnstoneBlaze.RAISED) * (1 - Ease.smooth(t, 26, DawnstoneBlaze.RAY_END)), charge = Ease.part(t, 5, DawnstoneBlaze.FIRE), kick = Ease.hit(t, DawnstoneBlaze.FIRE, 9);
            int side = blaze.activeSide(), used = blaze.activeRod();
            float shake = charge * charge * (t < DawnstoneBlaze.FIRE ? 0.35F : 0);
            Vector3f at = now.aimed(-side * 9 + Mth.sin(now.age * 4.7F) * shake, Mth.cos(now.age * 5.9F) * shake, -5 + charge * (1 - kick) * 0.8F + kick * 8), way = now.aimed(0, -kick * 0.45F, -1);
            Pose.Part rod = now.pose.rod(used).mix(part().at(at.x, at.y, at.z).point(way.x, way.y, way.z), up);
            rod.heat = t < DawnstoneBlaze.FIRE ? charge : kick;
            rod.size = 1 + 0.12F * Mth.clamp(up, 0, 1);
            // Leans its head over to take aim.
            Vector3f lean = now.aimed(-side * 1.2F * charge * (1 - kick), 0, kick * 2.5F);
            now.pose.head().move(lean.x, lean.y, lean.z).turn.mul(new Quaternionf().rotationZ(-side * 0.16F * Mth.clamp(up, 0, 1)));
        } else if (now.move == Move.COMET) {
            float t = now.ticks, back = now.phase == 0 ? Ease.smooth(t, 0, 12) : 0, gather = now.phase == 1 ? Ease.smooth(t, 0, 34) : now.phase == 2 ? 1 - Ease.over(t, 0, DawnstoneBlaze.RECOVER) : 0;
            float full = now.phase == 1 ? Ease.part(t, 0, DawnstoneBlaze.GATHER) : 0, blast = now.phase == 2 ? Ease.hit(t, 0, 12) : 0;
            for (int i = 0; i < RODS; i++) {
                float around = around(now, i), angle = gather * (0.62F + 0.05F * (i / 4)) + back * 0.12F + blast * 0.7F;
                Pose.Part rod = now.pose.rod(i);
                // The lower ends stay where they are, the upper ones tilt away.
                float outwards = Mth.sin(angle) * 4, drop = 4 - Mth.cos(angle) * 4;
                rod.move(Mth.cos(around) * outwards, drop + blast * 3, Mth.sin(around) * outwards).lean(around, angle);
                rod.heat = Math.max(rod.heat, full * 0.8F * (0.7F + 0.3F * Mth.sin(now.age * 0.6F - i / 4 * 1.2F)));
            }
            now.pose.head().move(0, gather * 1.5F + full * 1.5F + blast * 4, 0);
            now.pose.head().heat = full * 0.7F;
            if (now.phase == 1) now.shake(full * 0.45F);
            now.blend = now.phase == 0 ? 6 : 8;
        }
    }

    // Silver: a peacock's tail.

    private static void silver(SilverBlaze blaze, Moment now) {
        if (now.move != Move.HALO) return;
        float t = now.ticks, open = fan(now.phase, t);
        float shot = now.phase == 1 ? Ease.hit((t - 1) % SilverBlaze.INTERVAL, 0, 8) * (t >= 1 && blaze.fired() > 0 ? 1 : 0) : 0;
        for (int i = 0; i < 8; i++) {
            // The upper and the middle ring are the ribs of the fan, behind its head.
            float angle = (i - 3.5F) * 21 * Mth.DEG_TO_RAD * open, x = -Mth.sin(angle), y = -Mth.cos(angle), radius = 9.5F + (i & 1) * 2.2F + shot * 1.5F;
            float sway = Mth.sin(now.age * 0.12F + i * 0.8F) * 0.25F;
            now.pose.rod(i).mix(part().at(x * radius + sway, y * radius - 0.5F, 5 + (i & 1) * 0.9F).point(x, y, 0.16F), Ease.smooth(open * 1.6F));
            now.pose.rod(i).heat = Math.max(0.35F * open, shot * 0.8F);
        }
        now.pose.head().move(0, shot * 0.8F, shot * 0.8F);
        now.blend = 5;
    }

    /** How far the fan is open. */
    static float fan(int phase, float ticks) {
        return switch (phase) {
            case 0 -> Ease.over(ticks, 2, SilverBlaze.OPEN - 4);
            case 1 -> 1;
            default -> 1 - Ease.smooth(ticks, 0, SilverBlaze.CLOSE);
        };
    }
}

package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.AluminumFlicker;
import io.github.ashrielv.thebrine.metal.BrassFlicker;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.ConstantanFlicker;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.DawnstoneFlicker;
import io.github.ashrielv.thebrine.metal.ElectrumFlicker;
import io.github.ashrielv.thebrine.metal.GoldFlicker;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.metal.IronFlicker;
import io.github.ashrielv.thebrine.metal.LeadFlicker;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.MithrilFlicker;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.NickelFlicker;
import io.github.ashrielv.thebrine.metal.PlatinumFlicker;
import io.github.ashrielv.thebrine.metal.SilverFlicker;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.UraniumFlicker;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the metal Flickers move. The rods 0 to 3 are the wide ring around its head, 4 to 7 the narrow one below that. */
final class FlickerMotions {
    static final int RODS = 8;
    private static final float[] RADIUS = {7.5F, 5}, HEIGHT = {9.5F, 16}, SPEED = {-0.09F * Mth.PI, 0.05F * Mth.PI};
    private static final float HEAD = 4;

    private FlickerMotions() {
    }

    static void animate(MetalFlicker flicker, Moment now) {
        idle(flicker, now);
        if (flicker instanceof LeadFlicker lead) lead(lead, now);
        else if (flicker instanceof PlatinumFlicker platinum) platinum(now);
        else if (flicker instanceof GoldFlicker gold) gold(now);
        else if (flicker instanceof IronFlicker iron) iron(now);
        else if (flicker instanceof DawnstoneFlicker dawnstone) dawnstone(now);
        else if (flicker instanceof SilverFlicker silver) silver(now);
        else if (flicker instanceof CopperFlicker copper) CopperMotions.flicker(copper, now);
        else if (flicker instanceof TinFlicker tin) TinMotions.flicker(tin, now);
        else if (flicker instanceof ZincFlicker zinc) ZincMotions.flicker(zinc, now);
        else if (flicker instanceof AluminumFlicker aluminum) AluminumMotions.flicker(aluminum, now);
        else if (flicker instanceof ElectrumFlicker electrum) ElectrumMotions.flicker(electrum, now);
        else if (flicker instanceof NickelFlicker nickel) NickelMotions.reach(nickel.arms(), now);
        else if (flicker instanceof BronzeFlicker bronze) BronzeMotions.flicker(bronze, now);
        else if (flicker instanceof BrassFlicker brass) BrassMotions.flicker(brass, now);
        else if (flicker instanceof ConstantanFlicker constantan) ConstantanMotions.flicker(constantan, now);
        else if (flicker instanceof InvarFlicker invar) InvarMotions.flicker(invar, now);
        else if (flicker instanceof MithrilFlicker mithril) MithrilMotions.flicker(mithril, now);
        else if (flicker instanceof UraniumFlicker uranium) UraniumMotions.flicker(uranium, now);
    }

    private static float around(Moment now, int rod) {
        int ring = rod / 4;
        return rod * Mth.HALF_PI + ring * Mth.PI / 4 + now.spin * SPEED[ring];
    }

    /** The same as the plain Flicker, except that the rods trail behind when it moves. */
    private static void idle(MetalFlicker flicker, Moment now) {
        float doused = now.motion.approach(2, flicker.isDoused() ? 1 : 0, 0.12F);
        for (int i = 0; i < RODS; i++) {
            int ring = i / 4;
            float around = around(now, i), radius = RADIUS[ring] - doused * 1.5F, lag = ring == 0 ? 0.45F : 0.9F;
            float height = HEIGHT[ring] + Mth.cos((i * 2 + now.spin) * 0.25F) + doused * (ring == 0 ? 3.5F : 1.5F);
            now.pose.rod(i).at(Mth.cos(around) * radius + now.lagX * lag, height, Mth.sin(around) * radius + now.lagZ * lag)
                    .lean(around, doused * (0.12F + 0.06F * (i % 3)));
        }
        now.look(0, HEAD + doused * 2 + (1 - doused) * Mth.cos(now.spin * 0.11F) * 0.4F, 0);
    }

    // Lead: two rods reach out and whirl around it.

    private static void lead(LeadFlicker flicker, Moment now) {
        float pace = flicker.spinner().pace();
        if (now.move == Move.SPIN) {
            float out = Ease.over(now.total, 0, 12) * (now.phase == 0 ? 1 : 1 - Ease.smooth(now.ticks, 0, LeadFlicker.WIND_DOWN));
            float whirl = flicker.spinner().angle(now.partialTick);
            for (int arm = 0; arm < LeadFlicker.ARMS; arm++) {
                Pose.Part rod = now.pose.rod(arm * 2);
                float around = now.inWorld(whirl + arm * Mth.TWO_PI / LeadFlicker.ARMS), x = Mth.cos(around), z = Mth.sin(around);
                float radius = LeadFlicker.armRadius(pace) * out;
                // The tips lag behind and dip when it gets fast.
                Pose.Part held = new Pose(1, 1).rod(0).at(x * radius, 9.5F - pace * 1.5F, z * radius).point(x + z * pace * 0.25F, 0.12F * (1 - pace), z - x * pace * 0.25F);
                rod.mix(held, Mth.clamp(out, 0, 1));
                rod.size = 1 + 0.18F * out;
                rod.heat = Math.max(pace * 0.55F * out, now.jolt);
            }
            for (int i = 0; i < RODS; i++) {
                if (i == 0 || i == 2) continue;
                float around = around(now, i);
                now.pose.rod(i).move(Mth.cos(around) * pace * 2.5F, 0, Mth.sin(around) * pace * 2.5F).lean(around, -pace * 0.5F * out);
            }
            now.pose.head().move(0, Mth.sin(now.age * 1.3F) * pace * 0.35F, 0);
            now.blend = now.phase == 0 ? 6 : 2;
        } else if (now.move == Move.LOB) {
            // They hold the glob from below like a claw, dip, and throw it.
            float up = Ease.smooth(now.ticks, 0, 13), dip = Ease.smooth(now.ticks, 18, 25) - Ease.out(now.ticks, 25, 28);
            float thrown = Ease.hit(now.ticks, LeadFlicker.LOB, 13), back = Ease.smooth(now.ticks, 30, LeadFlicker.LOB_END);
            for (int i = 0; i < RODS; i++) {
                float around = i * Mth.PI / 4 + now.spin * SPEED[0] * 1.5F, radius = 5.6F + thrown * 5;
                Pose.Part held = new Pose(1, 1).rod(0).at(Mth.cos(around) * radius, -7.5F + dip * 3.5F - thrown * 3 + (i & 1) * 1.5F, Mth.sin(around) * radius).lean(around, 0.45F + thrown * 0.9F);
                now.pose.rod(i).mix(held, up * (1 - back));
                now.pose.rod(i).heat = up * (1 - back) * 0.5F * Ease.part(now.ticks, 8, 24);
            }
            now.pose.head().move(0, dip * 2.5F - thrown * 1.5F, 0);
        }
    }

    // Platinum: all rods slam together beneath it.

    private static void platinum(Moment now) {
        if (now.move != Move.BEAM) return;
        float t = now.ticks, wide = Ease.smooth(t, 0, 7), slam = Ease.in(t, 7, PlatinumFlicker.SLAM), bounce = Ease.hit(t, PlatinumFlicker.SLAM, 6);
        float fired = Ease.hit(t, PlatinumFlicker.FIRE, 14), back = Ease.smooth(t, PlatinumFlicker.DARK - 2, PlatinumFlicker.END);
        float charge = Ease.part(t, PlatinumFlicker.SLAM, PlatinumFlicker.FIRE);
        for (int i = 0; i < RODS; i++) {
            float around = around(now, i);
            float bundle = i * Mth.PI / 4 + now.age * 0.05F + charge * charge * 3;
            // Two around the middle and six around those, packed as tightly as they go.
            float radius = (i & 3) == 0 ? 1.1F : 2.9F;
            Pose.Part flung = new Pose(1, 1).rod(0).at(Mth.cos(around) * 12, 11 + (i / 4) * 3, Mth.sin(around) * 12).lean(around, 0.75F);
            Pose.Part packed = new Pose(1, 1).rod(0).at(Mth.cos(bundle) * (radius + bounce * 2.2F), 13.5F + bounce * 1.5F - charge * 1.2F, Mth.sin(bundle) * (radius + bounce * 2.2F))
                    .lean(bundle, bounce * 0.3F - 0.04F);
            Pose.Part rod = now.pose.rod(i).mix(flung, wide).mix(packed, slam);
            // The recoil drives them down and apart.
            rod.move(Mth.cos(bundle) * fired * 5, fired * 4, Mth.sin(bundle) * fired * 5);
            if (fired > 0) rod.turn.premul(new Quaternionf().rotationAxis(-fired * 0.6F, -Mth.sin(bundle), 0, Mth.cos(bundle)));
            if (back > 0) {
                Pose.Part orbit = new Pose(1, 1).rod(0);
                orbit.at(Mth.cos(around) * RADIUS[i / 4], HEIGHT[i / 4] + Mth.cos((i * 2 + now.spin) * 0.25F), Mth.sin(around) * RADIUS[i / 4]);
                rod.mix(orbit, back);
            }
            rod.heat = Math.max(bounce, Math.max(charge * charge * 0.95F, 0)) * (1 - Ease.smooth(t, PlatinumFlicker.FIRE + 2, PlatinumFlicker.DARK));
        }
        Vector3f kick = now.aimed(0, 0, fired * 4);
        now.pose.head().move(kick.x, kick.y - charge * (1 - back) * 2 + bounce * 1.5F, kick.z);
        now.pose.head().heat = charge * charge * 0.85F * (1 - Ease.smooth(t, PlatinumFlicker.FIRE + 1, PlatinumFlicker.DARK));
        if (t > PlatinumFlicker.SLAM && t < PlatinumFlicker.FIRE) now.shake(charge * 0.35F);
    }

    // Gold: a crown that opens when the mote leaves.

    private static void gold(Moment now) {
        // Runs with its rods laid back.
        float flight = Math.min(Mth.sqrt(now.lagX * now.lagX + now.lagZ * now.lagZ) / 5, 1);
        for (int i = 0; i < RODS; i++) now.pose.rod(i).turn.premul(new Quaternionf().rotationXYZ(-now.lagZ * 0.1F * flight, 0, now.lagX * 0.1F * flight).conjugate());
        if (now.move != Move.BLESS) return;
        float t = now.ticks, up = Ease.over(t, 0, 11) * (1 - Ease.smooth(t, 21, GoldFlicker.END)), open = Ease.hit(t, GoldFlicker.RELEASE, 9), gather = Ease.part(t, 6, GoldFlicker.RELEASE);
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.PI / 4 - now.age * 0.12F - Ease.in(t, 4, GoldFlicker.RELEASE) * 4, radius = 6.4F - gather * 1.6F + open * 6;
            Pose.Part crown = new Pose(1, 1).rod(0).at(Mth.cos(around) * radius, -5.5F - (i & 1) * 2 - open * 2, Mth.sin(around) * radius).lean(around, 0.3F - gather * 0.6F + open * 1.4F);
            now.pose.rod(i).mix(crown, up);
            now.pose.rod(i).heat = Math.max(gather * gather * Mth.clamp(up, 0, 1) * 0.9F, open);
        }
        now.pose.head().move(0, gather * 1.5F * Mth.clamp(up, 0, 1) - open * 2.5F, 0);
    }

    // Iron: like the plain one, but longer, and then a nozzle for the fire.

    private static void iron(Moment now) {
        if (now.move == Move.BASH) {
            float t = now.ticks, wind = Ease.smooth(t, 0, 4) - Ease.in(t, 4, IronFlicker.BASH), strike = Ease.in(t, 4, IronFlicker.BASH) * (1 - Ease.smooth(t, 9, IronFlicker.BASH_END));
            Vector3f lunge = now.aimed(0, 0, wind * 4 - strike * 9);
            now.pose.head().move(lunge.x, lunge.y + strike, lunge.z);
            now.pose.head().turn.mul(new Quaternionf().rotationX(-wind * 0.5F + strike * 0.55F));
            for (int i = 0; i < RODS; i++) {
                float around = around(now, i), late = Ease.in(t, 5, 9) * (1 - Ease.smooth(t, 9, IronFlicker.BASH_END));
                now.pose.rod(i).move(lunge.x * 0.35F * (1 - late), 0, lunge.z * 0.35F - late * 3).lean(around, wind * 0.3F + strike * 0.5F);
            }
            return;
        }
        if (now.move == Move.FAN) FanMotions.flicker(now, HEAD);
        if (now.move != Move.BREATH) return;
        float t = now.ticks;
        if (now.phase == 0) {
            float heat = Ease.part(t, 0, IronFlicker.FLASH), tight = Ease.smooth(t, 0, 26), late = Ease.part(t, IronFlicker.FLASH, IronFlicker.FIRE);
            for (int i = 0; i < RODS; i++) {
                float around = around(now, i), ring = (i / 4 == 0 ? i % 4 : i % 4 + 0.5F) * Mth.HALF_PI + now.spin * SPEED[0];
                Pose.Part held = new Pose(1, 1).rod(0).at(Mth.cos(ring) * (5.5F - late * 0.4F), HEAD, Mth.sin(ring) * (5.5F - late * 0.4F));
                held.turn.rotationY(-ring);
                now.pose.rod(i).mix(held, tight);
                now.pose.rod(i).heat = heat * 0.95F;
            }
            now.pose.head().heat = heat * 0.95F;
            // It swells up just before the end.
            now.pose.head().size = 1 + late * 0.1F;
            now.shake(heat * heat * 0.5F + late * 0.4F);
        } else {
            boolean blows = now.phase == 1;
            float open = blows ? Ease.over(t, 0, 5) : 1 - Ease.smooth(t, 0, IronFlicker.SETTLE), heat = blows ? 0.95F - 0.35F * Ease.part(t, 0, IronFlicker.BREATH) : 0.6F * (1 - Ease.part(t, 0, 10));
            for (int i = 0; i < RODS; i++) {
                float around = i * Mth.PI / 4 + now.age * 0.16F, x = Mth.cos(around), y = Mth.sin(around), pulse = Mth.sin(now.age * 1.4F + i * 1.7F) * 0.4F;
                Vector3f at = now.aimed(x * (5.8F + pulse), y * (5.8F + pulse), -5.5F), way = now.aimed(x * 0.42F, y * 0.42F, -1);
                now.pose.rod(i).mix(new Pose(1, 1).rod(0).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), open);
                now.pose.rod(i).heat = heat;
            }
            Vector3f recoil = now.aimed(0, 0, open * 1.6F);
            now.pose.head().move(recoil.x, recoil.y, recoil.z);
            now.pose.head().heat = heat;
            if (blows) now.shake(0.4F);
            now.blend = 4;
        }
    }

    // Dawnstone: eight barrels in front of its face.

    private static void dawnstone(Moment now) {
        if (now.move != Move.SHOOT) return;
        float t = now.ticks, up = Ease.over(t, 0, 9) * (1 - Ease.smooth(t, 17, DawnstoneFlicker.END)), recoil = Ease.hit(t, DawnstoneFlicker.FIRE, 9);
        // The drum turns by one barrel at a time.
        float step = Math.min(t, DawnstoneFlicker.FIRE) / 3.5F, turn = ((int) step + Ease.smooth((step % 1) * 1.8F)) * Mth.PI / 4;
        for (int i = 0; i < RODS; i++) {
            float around = i * Mth.PI / 4 + turn, x = Mth.cos(around), y = Mth.sin(around), radius = 4.6F + recoil * 3;
            Vector3f at = now.aimed(x * radius, y * radius, -8.5F + recoil * 7), way = now.aimed(x * recoil * 0.8F, y * recoil * 0.8F, -1);
            now.pose.rod(i).mix(new Pose(1, 1).rod(0).at(at.x, at.y + HEAD, at.z).point(way.x, way.y, way.z), up);
            now.pose.rod(i).heat = Math.max(Ease.part(t, 3, DawnstoneFlicker.FIRE) * Mth.clamp(up, 0, 1) * (t < DawnstoneFlicker.FIRE ? 1 : 0), recoil);
        }
        Vector3f kick = now.aimed(0, 0, recoil * 3.5F);
        now.pose.head().move(kick.x, kick.y, kick.z);
        now.pose.head().heat = recoil * 0.5F;
    }

    // Silver: a bow above its head, with the spike for an arrow.

    private static void silver(Moment now) {
        if (now.move != Move.SPIKE) return;
        float t = now.ticks, up = Ease.over(t, 0, 10) * (1 - Ease.smooth(t, 23, SilverFlicker.END));
        float drawn = Ease.smooth(t, 9, SilverFlicker.FIRE - 1) * (t < SilverFlicker.FIRE ? 1 : 0);
        float loose = t < SilverFlicker.FIRE ? 0 : Mth.cos((t - SilverFlicker.FIRE) * 1.4F) * Ease.hit(t, SilverFlicker.FIRE, 9);
        for (int i = 0; i < RODS; i++) {
            int side = (i & 1) * 2 - 1, joint = i / 2;
            Vector3f at, way;
            if (joint == 3) {
                // Two of them guide the arrow.
                at = now.aimed(side * 2.4F, 0, -2 + drawn * 3);
                way = now.aimed(0, 0, -1);
            } else {
                // The others are the limbs, which bend back as it draws.
                float bend = 0.22F + drawn * 0.3F - loose * 0.35F, angle = (joint + 0.5F) * bend, away = 4.5F + joint * 6.6F;
                at = now.aimed(side * away * Mth.cos(angle * 0.6F), 0, away * Mth.sin(angle) - 3);
                way = now.aimed(side * Mth.cos(angle * 1.7F), 0, Mth.sin(angle * 1.7F));
            }
            now.pose.rod(i).mix(new Pose(1, 1).rod(0).at(at.x, at.y - 9.5F, at.z).point(way.x, way.y, way.z), up);
            now.pose.rod(i).heat = Math.max(drawn * 0.7F, Math.abs(loose) * 0.8F);
        }
        now.pose.head().move(0, drawn * 1.2F - Math.abs(loose) * 1.5F, 0);
    }
}

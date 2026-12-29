package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Horn;
import io.github.ashrielv.thebrine.metal.Loans;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Moves;
import io.github.ashrielv.thebrine.metal.Rods;
import io.github.ashrielv.thebrine.metal.Tune;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of copper kick, drink, spray, and fall to pieces. Called after they have been put in their usual circles. */
final class CopperMotions {
    /** How much smaller than a blaze a Flicker is drawn. */
    private static final float SMALL = 0.875F;

    private CopperMotions() {
    }

    // The kick

    /** How far out the rod is, as a share of where it hits: it is drawn back first, and springs back afterwards. */
    static float thrust(float t, float hit, float back) {
        if (t < hit) return Ease.in(t, hit - 2.5F, hit);
        return 1 - Ease.smooth(t, hit + 1.2F, back) - 0.06F * Mth.sin(Ease.part(t, hit, hit + 4) * Mth.TWO_PI * 1.5F) * (1 - Ease.part(t, hit, hit + 4));
    }

    /** How strongly the rod flies, for the streak behind it. */
    static float rush(float t, float hit) {
        return t < hit ? Ease.part(t, hit - 2.5F, hit) : 1 - Ease.part(t, hit, hit + 4);
    }

    /** Like an arrow on a string, end first. It gets long on its way out and short where it hits. */
    static Pose.Part kicked(Moment now, Pose.Part rod, Vector3f from, float reach, float hit, float back, float held) {
        float t = now.ticks, drawn = Ease.smooth(t, 0, hit - 3) * (1 - Ease.in(t, hit - 2.5F, hit)), out = thrust(t, hit, back), rush = t < hit ? rush(t, hit) : 0;
        Vector3f way = now.aimed(0, 0, -1);
        float along = out * reach - drawn * 5;
        Pose.Part flying = new Pose(1, 1).rod(0);
        flying.turn.set(rod.turn);
        flying.at(from.x + way.x * along, from.y + way.y * along, from.z + way.z * along).turn.set(aligned(rod, way));
        rod.mix(flying, held);
        float bonk = Ease.hit(t, hit, 5);
        rod.stretch = 1 + rush * 1.6F - bonk * 0.45F - drawn * 0.18F;
        rod.size = 1 + 0.12F * bonk;
        rod.heat = Math.max(rush * 0.45F, bonk * 0.8F);
        if (drawn > 0.8F) rod.move(Mth.sin(now.age * 5.1F) * 0.25F, Mth.sin(now.age * 6.3F) * 0.25F, 0);
        return rod;
    }

    /** The shortest turn that brings one end of the rod to the front. */
    private static Quaternionf aligned(Pose.Part rod, Vector3f way) {
        Vector3f end = rod.turn.transform(new Vector3f(0, 1, 0));
        if (end.dot(way) < 0) end.negate();
        return new Quaternionf().rotationTo(end, way).mul(rod.turn);
    }

    private static void kick(CopperFlicker flicker, Moment now) {
        float t = now.ticks, hit = CopperFlicker.HIT, drawn = Ease.smooth(t, 0, hit - 3) * (1 - Ease.in(t, hit - 2.5F, hit)), recoil = Ease.hit(t, hit - 1, 11);
        int kicking = (flicker.moves().count() >> 1) * 5 % FlickerMotions.RODS;
        // It never lends two in a row.
        if (flicker.loans().isOut(kicking)) kicking = (kicking + 1) % FlickerMotions.RODS;
        Vector3f way = now.aimed(0, 0, -1);
        // The others crouch behind it, and get jerked back.
        for (int i = 0; i < FlickerMotions.RODS; i++) {
            if (i == kicking) continue;
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(way.x * (drawn * 1.5F - recoil * 3.5F), drawn * 1.2F, way.z * (drawn * 1.5F - recoil * 3.5F)).lean(around, recoil * 0.5F - drawn * 0.18F);
        }
        float held = Ease.smooth(t, 0, 5) * (1 - Ease.smooth(t, 17, CopperFlicker.END));
        kicked(now, now.pose.rod(kicking), new Vector3f(way.x * 2, 11.5F, way.z * 2), flicker.kickReach() * 16 / SMALL - 6, hit, 19, held);
        now.pose.head().move(way.x * (recoil * -3 - drawn * 1.5F), drawn * 1.5F - recoil, way.z * (recoil * -3 - drawn * 1.5F)).turn.mul(new Quaternionf().rotationX(-0.28F * drawn + 0.4F * recoil));
    }

    private static void kick(CopperBlaze blaze, Moment now) {
        float t = now.ticks, hit = CopperBlaze.HIT, recoil = Ease.hit(t, hit - 1, 7), wind = Ease.smooth(t, 0, 3) * (1 - Ease.in(t, 3, hit));
        int kicking = blaze.activeRod(), side = blaze.activeSide();
        Vector3f way = now.aimed(0, 0, -1), right = now.aimed(-1, 0, 0);
        // It throws its weight from one side to the other, like a boxer.
        float sway = side * (Ease.smooth(t, 0, hit) * (1 - Ease.smooth(t, 6, CopperBlaze.END)));
        for (int i = 0; i < CopperBlaze.RODS; i++) {
            if (i == kicking) continue;
            Pose.Part rod = now.pose.rod(i);
            float share = i / 4 == kicking / 4 ? 1.6F : 0.7F, around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(right.x * sway * 1.6F - way.x * recoil * 1.8F * share, 0, right.z * sway * 1.6F - way.z * recoil * 1.8F * share).lean(around, (recoil * 0.45F - wind * 0.2F) * share);
        }
        float height = new float[]{4, 9, 15}[kicking / 4], held = Ease.smooth(t, 0, 2.5F) * (1 - Ease.smooth(t, 8, CopperBlaze.END));
        // From its own height to the middle of the target.
        Vector3f from = new Vector3f(right.x * side * 5, height, right.z * side * 5);
        kicked(now, now.pose.rod(kicking), from, blaze.kickReach() * 16 - 5, hit, CopperBlaze.END - 1, held);
        now.pose.head().move(right.x * sway * 1.2F - way.x * recoil * 1.6F, 0, right.z * sway * 1.2F - way.z * recoil * 1.6F).turn.mul(new Quaternionf().rotationZ(sway * 0.16F)).mul(new Quaternionf().rotationX(recoil * 0.2F));
        now.blend = 5;
    }

    // The Flicker

    static void flicker(CopperFlicker flicker, Moment now) {
        float fear = Ease.smooth(now.motion.approach(3, flicker.isScared() ? 1 : 0, 0.09F));
        if (fear > 0) {
            // It hides behind its rods, like in a tent.
            for (int i = 0; i < FlickerMotions.RODS; i++) {
                float around = i * Mth.PI / 4 + 0.2F + now.spin * 0.02F, breath = Mth.sin(now.age * 0.45F) * 0.25F;
                now.pose.rod(i).mix(new Pose(1, 1).rod(0).at(Mth.cos(around) * (6.6F + breath), 9.5F, Mth.sin(around) * (6.6F + breath)).lean(around, -0.42F), fear);
            }
            now.pose.head().move(0, 5.5F * fear, 0).turn.mul(new Quaternionf().rotationX(0.2F * fear));
            now.shake(0.3F * fear);
        }
        switch (now.move) {
            case KICK -> kick(flicker, now);
            case TRUMPET -> trumpet(flicker.horn(), now);
            case THRUM -> BrassMotions.thrum(now);
            case COLLAPSE -> collapse(now, FLICKER_RODS, FLICKER_HEAD, FLICKER_FALLS, SMALL);
            case AWAKEN -> awaken(now);
            default -> {
            }
        }
    }

    // The trumpet

    /** The upper rods stand up straight, and two of them at a time pop up with every note, like the valves of a trumpet, only bigger. */
    private static void trumpet(Horn horn, Moment now) {
        float ready = Ease.smooth(now.ticks, 0, 6), loudest = 0;
        for (int i = 0; i < 4; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x), since = horn.since(i, now.partialTick), lift = Ease.over(since, 0, 2.2F) * (1 - Ease.smooth(since, 3, 9));
            loudest = Math.max(loudest, lift);
            rod.turn.slerp(new Quaternionf(), ready);
            rod.move(Mth.cos(around) * ready * 0.8F, -ready * 1.5F - lift * 6, Mth.sin(around) * ready * 0.8F);
            rod.stretch = 1 + lift * 0.12F;
            rod.heat = Math.max(rod.heat, lift * 0.75F);
        }
        // The others give way to the blast, and its cheeks are full of it.
        for (int i = 4; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(Mth.cos(around) * loudest * 1.1F, loudest * 1.2F, Mth.sin(around) * loudest * 1.1F).lean(around, loudest * 0.14F);
        }
        Pose.Part head = now.pose.head();
        head.move(0, ready * 1.2F + loudest * 0.9F, 0).turn.mul(new Quaternionf().rotationX(-0.2F * ready + loudest * 0.1F));
        head.stretch = 1 - loudest * 0.09F;
        now.blend = 3;
    }

    /** Notes pop out of the ends of the rods that have just gone up, and while it hums they are a blur. */
    static <T extends LivingEntity & CopperMob> void extras(T mob, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Horn horn = mob.horn();
        if (mob.moves().is(Move.THRUM)) BrassMotions.hum(mob, horn.leader() instanceof BrassBlaze brass ? brass.victim() : null, partialTick, poseStack, buffers);
        if (!mob.moves().is(Move.TRUMPET)) return;
        Vec3 origin = mob.getPosition(partialTick);
        for (int i = 0; i < 4; i++) {
            float flash = Ease.hit(horn.since(i, partialTick), 0, 6);
            if (flash <= 0 && !horn.isFresh(i) || mob.loans().isOut(i)) continue;
            TinMotions.Place rod = TinMotions.place(mob, i, partialTick);
            if (rod == null) continue;
            Vector3f along = rod.turn().transform(new Vector3f(0, 0.3F, 0));
            Vec3 end = rod.at().add(along.x, Math.abs(along.y), along.z);
            Light.glow(poseStack, buffers, end.subtract(origin), 0.45F + flash * 0.3F, Metal.COPPER.flame, flash * 0.8F);
            if (!horn.isFresh(i)) continue;
            Vec3 out = rod.at().subtract(origin).multiply(0.1, 0, 0.1);
            mob.level().addParticle(Tune.COPPER, end.x, end.y + 0.1, end.z, out.x, 0.1, out.z);
            mob.level().addParticle(Glint.flame(Metal.COPPER, 0.6F), end.x, end.y, end.z, out.x * 0.5, 0.05, out.z * 0.5);
        }
        horn.seen();
    }

    // The blaze

    static void blaze(CopperBlaze blaze, Moment now) {
        switch (now.move) {
            case KICK -> kick(blaze, now);
            case TRUMPET -> trumpet(blaze.horn(), now);
            case THRUM -> BrassMotions.thrum(now);
            case DRINK -> drink(now);
            case JET -> jet(now);
            case COLLAPSE -> collapse(now, BLAZE_RODS, BLAZE_HEAD, BLAZE_FALLS, 1);
            default -> {
            }
        }
    }

    /** One ring after the other goes down into the fluid and comes up while the next one goes down. */
    private static void drink(Moment now) {
        float t = now.ticks, dip = CopperBlaze.DIP, gulp = Ease.hit(t, CopperBlaze.DRUNK - 4, 7);
        float surface = 24 + (float) CopperBlaze.ABOVE * 16;
        for (int i = 0; i < CopperBlaze.RODS; i++) {
            int ring = i / 4;
            float down = Ease.smooth(t, ring * dip, ring * dip + dip) - Ease.smooth(t, (ring + 1) * dip, (ring + 2) * dip);
            // They reach out for the fluid and close around it once it is there.
            float open = Ease.smooth(t, CopperBlaze.LIFT - 6, CopperBlaze.LIFT + 4) - Ease.smooth(t, CopperBlaze.DRUNK - 6, CopperBlaze.DRUNK);
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x) + down * (ring == 1 ? 1 : -1) * 1.2F, radius = Mth.sqrt(rod.at.x * rod.at.x + rod.at.z * rod.at.z) + open * 2 - gulp * 1.2F;
            float ripple = Mth.sin(now.age * 0.8F + i * Mth.HALF_PI) * 0.8F * down;
            rod.at(Mth.cos(around) * radius, Mth.lerp(down, rod.at.y, surface + 1 + ripple), Mth.sin(around) * radius).lean(around, open * 0.4F - down * 0.1F);
            rod.heat = gulp * 0.4F;
        }
        float nod = Ease.smooth(t, 0, 8) * (1 - Ease.smooth(t, CopperBlaze.LIFT, CopperBlaze.DRUNK - 4));
        now.pose.head().move(0, nod * 1.5F - gulp * 1.5F, 0).turn.mul(new Quaternionf().rotationX(0.2F * nod - gulp * 0.35F));
        now.pose.head().size = 1 + gulp * 0.08F;
    }

    /** The top ring folds up and the middle one down, out of the way of the stream. */
    private static void jet(Moment now) {
        float t = now.ticks, open = now.phase == 0 ? Ease.over(t, 0, CopperBlaze.OPEN) : now.phase == 1 ? 1 : 1 - Ease.smooth(t, 0, CopperBlaze.CLOSE);
        float power = now.phase == 1 ? Math.min(t / 4, 1) : now.phase == 2 ? 1 - Ease.part(t, 0, 4) : 0, pump = Mth.sin(now.age * 1.1F) * power;
        Vector3f back = now.aimed(0, 0, power * 1.8F);
        for (int i = 0; i < CopperBlaze.RODS; i++) {
            int ring = i / 4;
            Pose.Part rod = now.pose.rod(i), folded = new Pose(1, -1).rod(0);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x) + power * now.age * (ring == 1 ? 0.13F : -0.13F), x = Mth.cos(around), z = Mth.sin(around);
            switch (ring) {
                case 0 -> folded.at(x * 11.5F, -4.5F - pump * 0.6F, z * 11.5F).lean(around, Mth.HALF_PI);
                case 1 -> folded.at(x * 9.5F, 18.5F + pump * 0.6F, z * 9.5F).lean(around, -Mth.HALF_PI);
                // The bottom ring only has to get below the stream.
                default -> folded.at(x * (3.6F + pump * 0.3F), 23, z * (3.6F + pump * 0.3F)).lean(around, -0.15F);
            }
            rod.mix(folded, open).move(back.x, 0, back.z);
            rod.heat = power * 0.25F;
        }
        now.pose.head().move(back.x, -1.5F * open + pump * 0.3F, back.z).turn.mul(new Quaternionf().rotationX(-0.12F * power));
        if (power > 0) now.shake(power * 0.22F);
        now.blend = now.phase == 0 ? 4 : 1;
    }

    /** Hides the rods that it has lent to somebody, and leads those that have just come back into their places. */
    static void finish(Loans loans, Moment now) {
        for (int i = 0; i < now.pose.rods; i++) {
            Rods.Arrival arrival = loans.arrival(i);
            if (loans.isOut(i)) now.pose.rod(i).size = 0;
            else if (arrival != null) TinMotions.lead(now.pose.rod(i), arrival, loans.mob(), now);
        }
    }

    // To pieces and back

    /** A piece of the pile: where its middle is in the block, in pixels, which way it lies, and how it is turned. The same as in art/copper_pile.py. */
    private record Piece(float x, float y, float z, Way way, float angle) {
        enum Way {
            X, Z, UP_X, UP_Z
        }

        /** The same place, in the coordinates of the model. */
        Pose.Part in(float scale) {
            Pose.Part part = new Pose(1, 1).rod(0).at((8 - this.x) / scale, 24 - this.y / scale, (this.z - 8) / scale);
            float angle = this.angle * Mth.DEG_TO_RAD;
            // The model is the block turned by half a turn around z, which turns x and y around.
            switch (this.way) {
                case X -> part.turn.rotationY(-angle).rotateZ(Mth.HALF_PI);
                case Z -> part.turn.rotationY(-angle).rotateX(-Mth.HALF_PI);
                case UP_X -> part.turn.rotationX(-angle);
                case UP_Z -> part.turn.rotationZ(angle);
            }
            return part;
        }
    }

    private static Piece x(double x, double y, double z, double angle) {
        return new Piece((float) x, (float) y, (float) z, Piece.Way.X, (float) angle);
    }

    private static Piece z(double x, double y, double z, double angle) {
        return new Piece((float) x, (float) y, (float) z, Piece.Way.Z, (float) angle);
    }

    private static Piece up(double x, double y, double z, Piece.Way way, double angle) {
        return new Piece((float) x, (float) y, (float) z, way, (float) angle);
    }

    private static final float HEAD_TURN = 22.5F * Mth.DEG_TO_RAD;
    private static final Piece FLICKER_HEAD = new Piece(8, 3.5F, 8.5F, Piece.Way.UP_X, 0), BLAZE_HEAD = new Piece(8, 4, 8.3F, Piece.Way.UP_X, 0);
    private static final Piece[] FLICKER_RODS = {x(4.6, 0.9, 3, 22.5), z(13.4, 0.9, 7, -22.5), x(4.6, 0.9, 14, 22.5), z(2.4, 0.9, 8, 22.5),
            up(3.4, 3.1, 11.2, Piece.Way.UP_Z, -45), up(10, 3.1, 13.4, Piece.Way.UP_X, -45), x(8.4, 7.9, 8.2, -22.5), x(11.8, 0.9, 2.2, -22.5)};
    private static final Piece[] BLAZE_RODS = {x(4.6, 1, 2.4, 22.5), x(11.6, 1, 2, -22.5), z(14.4, 1, 8, 0), z(1.8, 1, 8, -22.5),
            x(4.8, 1, 14.2, -22.5), x(11.8, 1, 14.2, 22.5), up(3, 3.5, 11, Piece.Way.UP_Z, -45), up(13, 3.5, 6, Piece.Way.UP_Z, 45),
            up(9.6, 3.5, 13.4, Piece.Way.UP_X, -45), x(8, 9, 8, 45), x(8, 3, 2.2, 0), z(2, 3, 5.6, 22.5)};
    /** When each rod lets go, and the head after them. What ends up on top falls last. */
    private static final float[] FLICKER_FALLS = {2, 9, 5, 12, 17, 21, 34, 14, 25}, BLAZE_FALLS = {2, 5, 8, 10, 12, 15, 18, 21, 23, 36, 29, 31, 25};

    /** Whether its eyes are empty, as in the pile: from when its head has hit the ground until that wakes up again. */
    static boolean isBlank(MetalMob mob) {
        Moves moves = mob.moves();
        return moves.is(Move.COLLAPSE) ? moves.phase() > 0 && moves.ticks() >= 32 : moves.is(Move.AWAKEN) && moves.ticks() < 14;
    }

    private static Pose.Part head(Piece piece, float scale) {
        Pose.Part part = piece.in(scale);
        part.turn.rotationY(-HEAD_TURN);
        return part;
    }

    /** A blaze that has let go of all of its rods, or does so right now. They fall one after the other, and the head after most of them. */
    static void pile(Moment now, float fallen) {
        for (int i = 0; i <= BLAZE_RODS.length; i++) {
            boolean head = i == BLAZE_RODS.length;
            float start = BLAZE_FALLS[i] / 36 * 0.55F, share = Mth.clamp((fallen - start) / 0.45F, 0, 1);
            Pose.Part part = head ? now.pose.head() : now.pose.rod(i);
            part.mix(head ? head(BLAZE_HEAD, 1) : BLAZE_RODS[i].in(1), share * share);
            part.heat *= 1 - fallen;
        }
    }

    private static void collapse(Moment now, Piece[] pile, Piece head, float[] falls, float scale) {
        // At first they only hang there, and shudder.
        float t = now.phase == 0 ? 0 : now.ticks, tired = Math.min(now.phase == 0 ? Ease.smooth(now.ticks, 0, 24) : 1, 1);
        int rods = pile.length;
        for (int i = 0; i < rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(0, tired * (24 - rod.at.y) * 0.18F, 0).lean(around, tired * (0.25F + 0.12F * (i % 3)));
        }
        now.pose.head().move(0, tired * 2, 0).turn.slerp(new Quaternionf().rotationXYZ(0.35F, 0, 0.12F), tired);
        if (now.phase == 0) now.shake(0.35F * Ease.hit(now.ticks % 14, 0, 8) * tired);
        for (int i = 0; i <= rods; i++) {
            float since = t - falls[i];
            if (since <= 0) {
                // Those that are left wobble a little more with each that falls.
                if (now.phase > 0) now.pose.parts[i].move(0, Mth.sin(now.age * 0.9F + i) * 0.35F, 0);
                continue;
            }
            fall(now.pose.parts[i], i == rods ? head(head, scale) : pile[i].in(scale), since, i);
        }
        now.blend = 5;
    }

    /** Where a part of a Flicker lies when it is on the ground. The head comes after the rods. */
    static Pose.Part lying(int part) {
        return part == FLICKER_RODS.length ? head(FLICKER_HEAD, SMALL) : FLICKER_RODS[part].in(SMALL);
    }

    /** Lets go, tumbles, and bounces once where it lands. */
    static void fall(Pose.Part part, Pose.Part end, float since, int seed) {
        float drop = Ease.part(since, 0, 7), slide = Ease.smooth(since, 0, 9), bounce = Mth.sin(Ease.part(since, 7, 12) * Mth.PI) * 1.6F;
        float height = Mth.lerp(drop * drop, part.at.y, end.at.y) - bounce, tumble = (1 - Ease.out(since, 0, 11)) * (seed % 2 == 0 ? 2.6F : -2.6F);
        part.mix(end, slide);
        part.at.y = height;
        if (since < 11) part.turn.premul(new Quaternionf().rotationAxis(tumble * slide, Mth.cos(seed * 2.4F), 0, Mth.sin(seed * 2.4F)));
    }

    /** What lies on top comes up first, then the head shakes itself awake, and the rest swirls up around it. */
    private static void awaken(Moment now) {
        float t = now.ticks;
        for (int i = 0; i <= FlickerMotions.RODS; i++) {
            boolean isHead = i == FlickerMotions.RODS;
            float from = isHead ? 5 : i == 6 ? 0 : 9 + (i < 6 ? i : 6) * 3, up = Ease.over(t, from, from + 15), turned = Ease.smooth(t, from, from + 13);
            Pose.Part part = now.pose.parts[i], start = isHead ? head(FLICKER_HEAD, SMALL) : FLICKER_RODS[i].in(SMALL);
            Vector3f to = new Vector3f(part.at);
            Quaternionf turn = new Quaternionf(part.turn);
            float swirl = (1 - turned) * turned * 5;
            part.at.set(start.at).lerp(to, turned).rotateY(isHead ? 0 : swirl);
            part.at.y = Mth.lerp(up, start.at.y, to.y);
            part.turn.set(start.turn).slerp(turn, turned);
            if (isHead) part.turn.mul(new Quaternionf().rotationY(Mth.sin(Ease.part(t, 18, 32) * Mth.TWO_PI * 2) * 0.45F * (1 - Ease.part(t, 18, 32))));
            else if (t < from) part.move(0, -Math.abs(Mth.sin(now.age * 1.7F + i)) * 0.4F * Ease.part(t, 0, 8), 0);
        }
        now.blend = 0.01F;
    }

    /** How far along the fluid is on its way up into the blaze. */
    static float drunk(CopperBlaze blaze, float partialTick) {
        if (!blaze.moves().is(Move.DRINK)) return 1;
        return Ease.smooth(blaze.moves().ticks(partialTick), CopperBlaze.LIFT, CopperBlaze.DRUNK - 3);
    }

    /** How long one takes until the rod hits. */
    static float hit(CopperMob mob) {
        return mob instanceof CopperFlicker ? CopperFlicker.HIT : CopperBlaze.HIT;
    }
}

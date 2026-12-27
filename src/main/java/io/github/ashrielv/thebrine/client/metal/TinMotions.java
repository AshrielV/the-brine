package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Rods;
import io.github.ashrielv.thebrine.metal.TinBlaze;
import io.github.ashrielv.thebrine.metal.TinFlicker;
import io.github.ashrielv.thebrine.metal.TinMob;
import io.github.ashrielv.thebrine.metal.Trance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of tin wobble, throw, shriek, and go to pieces and come back. Called after they have been put in their usual circles. */
final class TinMotions {
    /** How much smaller than a blaze a Flicker is drawn, and where the ground is in the model. */
    private static final float SMALL = 0.875F, GROUND = 24;
    /** The feet of a mob are this far below the origin of its model, in pixels. */
    private static final float FEET = 24.016F;
    // Where the motion keeps these.
    private static final int LOSS = 3, SWAY = 4, BALANCE = 5, BACK = 6;

    private TinMotions() {
    }

    // Trouble with hovering

    /**
     * With every rod that is missing it bobs and lists a bit more, slowly like a boat. On its last one it balances like a plate on a stick.
     *
     * @param height where its middle is
     * @param stick  where the last rod stands
     */
    private static void wobble(TinMob mob, Moment now, float height, float stick) {
        Rods rods = mob.rods();
        boolean alone = rods.left() <= 1 && !mob.isApart();
        float loss = now.motion.follow(LOSS, mob.isApart() ? 0 : rods.loss(), 0.12F), balance = Ease.smooth(now.motion.approach(BALANCE, alone ? 1 : 0, 0.07F));
        float sway = now.motion.run(SWAY, 0.05F + 0.07F * loss + 0.03F * balance);
        if (balance > 0) {
            // The rod leans one way and the head the other. It never quite falls.
            float lean = 0.2F * balance, x = Mth.cos(sway * 0.9F), z = Mth.sin(sway * 0.9F);
            Pose.Part last = now.pose.rod(rods.keeper());
            last.mix(new Pose(1, 1).rod(0).at(x * 1.2F, stick, z * 1.2F).lean((float) Mth.atan2(z, x), -lean), balance);
            now.pose.head().move(-x * 1.4F * balance, Mth.sin(sway * 1.3F) * 0.8F * balance, -z * 1.4F * balance).turn.premul(new Quaternionf().rotationAxis(lean * 1.2F, z, 0, -x));
        }
        float strength = loss * 0.4F;
        if (strength < 0.01F) return;
        float bob = Mth.sin(sway * 1.3F) * 2.2F * strength;
        Quaternionf list = new Quaternionf().rotationXYZ(Mth.sin(sway) * 0.34F * strength, 0, Mth.cos(sway * 0.8F + 0.8F) * 0.42F * strength);
        turn(now.pose, list, new Vector3f(0, height, 0), new Vector3f(Mth.sin(sway * 0.7F) * 1.4F * strength, bob, Mth.cos(sway * 0.9F) * 1.4F * strength));
        // The rods lose their places.
        for (int i = 0; i < now.pose.rods; i++) now.pose.rod(i).move(0, Mth.sin(sway * 1.6F + i * 2.4F) * 1.8F * strength, 0);
    }

    /** Turns all of it around one point, and moves it. */
    private static void turn(Pose pose, Quaternionf turn, Vector3f around, Vector3f move) {
        for (Pose.Part part : pose.parts) {
            turn.transform(part.at.sub(around)).add(around).add(move);
            part.turn.premul(turn);
        }
    }

    // The Flicker

    static void flicker(TinFlicker flicker, Moment now) {
        if (now.move == Move.TRANCE) {
            trance(now, SMALL);
            return;
        }
        switch (now.move) {
            case THROW -> hurl(flicker, now);
            case SCATTER -> scatter(flicker, now, SMALL);
            default -> {
            }
        }
        wobble(flicker, now, 10, 11);
    }

    /** One rod goes back behind the head and comes over the top like a javelin. The rest of it leans into the throw. */
    private static void hurl(TinFlicker flicker, Moment now) {
        float t = now.ticks, hit = TinFlicker.RELEASE, cocked = Ease.smooth(t, 0, hit - 2), whip = Ease.in(t, hit - 2.5F, hit), after = Ease.hit(t, hit, TinFlicker.END - hit + 3);
        int active = flicker.rods().active();
        Vector3f way = now.aimed(0, 0, -1), right = now.aimed(-1, 0, 0);
        float swing = -2.1F * (1 - whip) + 0.35F * whip;
        Vector3f at = new Vector3f(right.x * 2, 1, right.z * 2).add(new Vector3f(way.x, 0, way.z).mul(Mth.sin(swing) * 8.5F)).add(0, -Mth.cos(swing) * 8.5F, 0);
        Vector3f points = new Vector3f(way.x * Mth.cos(swing), Mth.sin(swing), way.z * Mth.cos(swing));
        Pose.Part rod = now.pose.rod(active).mix(new Pose(1, 1).rod(0).at(at.x, at.y, at.z).point(points.x, points.y, points.z), cocked);
        rod.stretch = 1 + 0.35F * whip;
        rod.heat = cocked * 0.5F;
        float lean = after * 3.4F - cocked * (1 - whip) * 2.6F;
        for (int i = 0; i < TinFlicker.RODS; i++) {
            if (i == active) continue;
            Pose.Part other = now.pose.rod(i);
            other.move(way.x * lean, 0, way.z * lean).lean((float) Mth.atan2(other.at.z, other.at.x), after * 0.3F);
        }
        now.pose.head().move(way.x * lean, after * 1.5F, way.z * lean).turn.mul(new Quaternionf().rotationX(after * 0.6F - cocked * (1 - whip) * 0.4F));
        now.blend = 2.5F;
    }

    // The blaze

    static void blaze(TinBlaze blaze, Moment now) {
        if (now.move == Move.TRANCE) {
            trance(now, 1);
            return;
        }
        switch (now.move) {
            case SLING -> sling(blaze, now);
            case SHRIEK -> shriek(blaze, now);
            case SCATTER -> scatter(blaze, now, 1);
            default -> {
            }
        }
        wobble(blaze, now, 8, 11);
    }

    /** Four rods whirl around its head like the spokes of a wheel, faster and faster, and each flies off at the top. */
    private static void sling(TinBlaze blaze, Moment now) {
        float t = now.ticks, up = Ease.smooth(t, 0, TinBlaze.RELEASE - 3) * (1 - Ease.smooth(t, TinBlaze.END - 6, TinBlaze.END)), kick = 0;
        Vector3f way = now.aimed(0, 0, -1);
        way = new Vector3f(way.x, 0, way.z).normalize();
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            int rank = blaze.rank(i);
            if (rank < 0) continue;
            float leaves = TinBlaze.RELEASE + rank * TinBlaze.INTERVAL, late = t - leaves;
            kick = Math.max(kick, Ease.hit(t, leaves, 4));
            // A quarter turn between one and the next, slower at first.
            float angle = Mth.HALF_PI / TinBlaze.INTERVAL * late + 0.05F * late * late * (late < 0 ? 0.35F : 0), radius = (float) TinBlaze.WHEEL * 16;
            Vector3f out = new Vector3f(way.x * Mth.sin(angle), -Mth.cos(angle), way.z * Mth.sin(angle));
            Pose.Part rod = now.pose.rod(i).mix(new Pose(1, -1).rod(0).at(out.x * radius, out.y * radius, out.z * radius).point(out.x, out.y, out.z), up);
            rod.heat = up * Ease.part(t, 3, leaves) * 0.7F;
            rod.stretch = 1 + 0.2F * up;
        }
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            if (blaze.rank(i) >= 0) continue;
            Pose.Part rod = now.pose.rod(i);
            rod.move(way.x * (kick * 2 - up), up * 1.5F, way.z * (kick * 2 - up)).lean((float) Mth.atan2(rod.at.z, rod.at.x), kick * 0.25F + up * 0.12F);
        }
        now.pose.head().move(way.x * (kick * 1.8F - up * 0.8F), kick, way.z * (kick * 1.8F - up * 0.8F)).turn.mul(new Quaternionf().rotationX(kick * 0.35F - up * 0.12F));
        now.blend = 4;
    }

    /** It draws all it has left in, and then the rods stand around its face like a horn and rattle. */
    private static void shriek(TinBlaze blaze, Moment now) {
        float t = now.ticks, in = Ease.smooth(t, 0, TinBlaze.SHRIEK - 2) * (1 - Ease.in(t, TinBlaze.SHRIEK - 2, TinBlaze.SHRIEK));
        float out = Ease.over(t, TinBlaze.SHRIEK - 1.5F, TinBlaze.SHRIEK + 3) * (1 - Ease.smooth(t, TinBlaze.HUSH, TinBlaze.SHRIEK_END)), loud = Mth.clamp(out, 0, 1);
        int left = Math.max(1, blaze.rods().left());
        for (int i = 0, place = 0; i < MetalBlaze.RODS; i++) {
            if (!blaze.rods().has(i)) continue;
            Pose.Part rod = now.pose.rod(i);
            float around = place * Mth.TWO_PI / left, x = Mth.cos(around), y = Mth.sin(around);
            // Waves run through the horn from the mouth to the rim.
            float wave = Mth.sin(now.age * 1.9F - place * 0.9F) * 1.1F * loud, flat = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.mix(new Pose(1, -1).rod(0).at(Mth.cos(flat) * 5.2F, 7 + (i / 4) * 2, Mth.sin(flat) * 5.2F).lean(flat, -0.12F), in);
            float radius = 7.4F + wave;
            Vector3f at = now.aimed(x * radius, y * radius, -6.5F - wave * 0.6F), way = now.aimed(x * 0.62F, y * 0.62F, -1);
            rod.mix(new Pose(1, -1).rod(0).at(at.x, at.y, at.z).point(way.x, way.y, way.z), out);
            rod.heat = Math.max(in * 0.35F, loud * (0.65F + 0.3F * Mth.sin(now.age * 2.6F + place)));
            rod.stretch = 1 + 0.25F * loud;
            place++;
        }
        Vector3f push = now.aimed(0, 0, in * 2.5F - loud * 2.2F);
        Pose.Part head = now.pose.head().move(push.x, push.y - in * 1.5F, push.z);
        head.turn.mul(new Quaternionf().rotationX(-0.38F * in + 0.1F * loud)).mul(new Quaternionf().rotationZ(Mth.sin(now.age * 2.9F) * 0.09F * loud));
        // Tall and narrow with its mouth open, so to speak.
        head.stretch = 1 + 0.2F * loud - 0.12F * in;
        head.size = 1 + 0.08F * in;
        head.heat = loud * 0.5F;
        if (loud > 0) now.shake(loud * 0.45F);
        now.blend = 3;
    }

    // Under a spell

    /** It goes stiff and stares while its rods slip away from it. After that there is only its head, which rocks along on its way over and under the blaze. */
    private static void trance(Moment now, float scale) {
        float t = now.ticks;
        Pose.Part head = now.pose.head();
        if (now.phase == Trance.STARES) {
            float stiff = Ease.smooth(t, 0, 5), slip = Ease.in(t, 5, Trance.STARE);
            for (int i = 0; i < now.pose.rods; i++) {
                Pose.Part rod = now.pose.rod(i);
                rod.move(0, slip * 6 + Mth.sin(now.age * 3.1F + i * 2.3F) * stiff * 0.5F, 0).lean((float) Mth.atan2(rod.at.z, rod.at.x), stiff * 0.12F + slip * 0.5F);
                rod.dull = slip * 0.5F;
            }
            head.move(Mth.sin(now.age * 4.3F) * stiff * 0.3F, -stiff * 1.5F - slip * 2, 0).turn.mul(new Quaternionf().rotationX(-0.2F * stiff));
            now.blend = 4;
            return;
        }
        float turn = now.phase == Trance.RISES ? Ease.smooth(t, 0, Trance.RISE) * Mth.TWO_PI : 0, rock = now.phase == Trance.RISES ? Ease.part(t, 0, Trance.RISE) : 1;
        head.at(0, FEET - 4 / scale, 0).turn.rotationY(turn).rotateZ(Mth.sin(now.age * 0.15F) * 0.3F * rock).rotateX(Mth.sin(now.age * 0.11F) * 0.14F * rock);
        // There is nothing in between: its feet have just moved up to where its head was.
        now.blend = 0;
    }

    // To pieces and back

    /** Its head tumbles through the air with one rod after it, lies there, and gets lifted by every rod that comes back. */
    private static void scatter(TinMob mob, Moment now, float scale) {
        Rods rods = mob.rods();
        float t = now.ticks, fall = now.phase == 0 ? Ease.smooth(now.total, 0, 9) : 1, rise = now.phase == 2 ? Ease.over(t, 0, TinMob.RISE - 2) : 0;
        float back = now.motion.follow(BACK, now.phase == 0 ? 0 : (rods.left() - 1) / (rods.count() - 1F), 0.2F), up = Mth.clamp(Math.max(back * 0.8F, rise), 0, 1.15F);
        float low = GROUND - 4.2F, tumble = now.phase == 0 ? now.total * 0.62F : 0;
        int keeper = rods.keeper();
        // Two and a half turns, and it comes to rest on its side.
        Quaternionf lying = new Quaternionf().rotationXYZ(-0.5F, 0.35F, 0.42F);
        Pose.Part head = now.pose.head(), down = new Pose(1, 1).head();
        down.at(0, Mth.lerp(fall, 2, low), 0).turn.set(now.phase == 0 ? new Quaternionf().rotationX(-tumble).mul(new Quaternionf().slerp(lying, fall)) : lying);
        if (now.phase == 1) {
            float shiver = 1 - up;
            down.move(0, -Mth.abs(Mth.sin(now.age * 0.25F)) * 0.6F * shiver, 0);
            down.turn.premul(new Quaternionf().rotationZ(Mth.sin(now.age * 0.35F) * 0.1F * shiver));
        }
        head.set(mixed(down, head, up));
        float pull = 1 - 0.35F * (1 - Mth.clamp(up, 0, 1));
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = (float) Mth.atan2(rod.at.z, rod.at.x);
            if (i == keeper && back < 0.05F && now.phase < 2) {
                Pose.Part behind = new Pose(1, 1).rod(0);
                if (now.phase == 0) {
                    // It is dragged along behind.
                    behind.at(Mth.sin(tumble) * 1.5F, Mth.lerp(fall, 8, low + 2), -7.5F).turn.rotationX(-tumble * 1.4F + 1);
                } else behind.at(6.5F, GROUND - 1.2F / scale, -2).turn.rotationXYZ(Mth.HALF_PI, 0, 0.7F);
                rod.set(behind);
                continue;
            }
            // Those that are back circle close to the ground at first, and lift it.
            Pose.Part near = new Pose(1, 1).rod(0).at(rod.at.x * pull, Mth.lerp(0.55F, rod.at.y, GROUND - 5), rod.at.z * pull).lean(around, 0.3F);
            rod.set(mixed(near, rod, up));
        }
        now.blend = now.phase == 0 ? 1.5F : now.phase == 1 ? 3 : 4;
    }

    private static Pose.Part mixed(Pose.Part from, Pose.Part to, float share) {
        return from.mix(to, share);
    }

    // Between the mob and the world

    /** Turns a direction in the model into one in the world. The model is upside down, and looks the other way. */
    private static Quaternionf intoWorld(float bodyYaw) {
        return new Quaternionf().rotationY(Mth.PI - bodyYaw).rotateZ(Mth.PI);
    }

    private static float size(LivingEntity mob) {
        return mob instanceof MetalFlicker ? SMALL : 1;
    }

    /** Leads a rod into its place from where it has just been on its own. */
    static void lead(Pose.Part rod, Rods.Arrival arrival, LivingEntity entity, Moment now) {
        float share = Ease.smooth((entity.tickCount - arrival.since() + now.partialTick) / Rods.ARRIVAL);
        Quaternionf intoModel = intoWorld(now.bodyYaw).conjugate();
        Vector3f off = arrival.at().subtract(entity.getPosition(now.partialTick)).toVector3f();
        intoModel.transform(off).mul(16 / size(entity)).add(0, FEET, 0);
        Quaternionf turn = new Quaternionf(intoModel).mul(arrival.turn());
        // Whichever way around is shorter.
        if (turn.dot(rod.turn) < 0) turn.mul(-1);
        rod.heat = Math.max(rod.heat, Ease.hit(share, 0.7F, 0.3F) * 0.8F);
        rod.at.set(off.lerp(rod.at, share));
        rod.turn.set(turn.slerp(rod.turn, share));
        rod.size = 1;
    }

    /** Hides the rods that are not there, and leads those that have just come back into their places. Nothing may change the pose after this. */
    static void finish(TinMob mob, LivingEntity entity, Moment now) {
        Rods rods = mob.rods();
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            Rods.Arrival arrival = rods.arrival(i);
            if (arrival != null) {
                lead(rod, arrival, entity, now);
            } else if (!rods.has(i)) rod.size = 0;
            else {
                float grown = rods.grown(i, now.partialTick);
                if (grown < 12) {
                    rod.size *= Math.max(0, Ease.over(grown, 0, 12));
                    rod.heat = Math.max(rod.heat, 1 - grown / 12);
                }
            }
        }
    }

    /** Where in the world this rod of the mob was drawn last, or would have been. */
    record Place(Vec3 at, Quaternionf turn) {
    }

    @Nullable
    static Place place(LivingEntity mob, int rod, float partialTick) {
        Pose.Part part = Motion.shown(mob, rod);
        if (part == null) return null;
        Quaternionf turn = intoWorld(Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot) * Mth.DEG_TO_RAD);
        Vector3f off = turn.transform(new Vector3f(part.at).sub(0, FEET, 0).mul(size(mob) / 16));
        return new Place(mob.getPosition(partialTick).add(off.x, off.y, off.z), turn.mul(part.turn));
    }
}

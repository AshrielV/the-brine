package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How those of zinc dart about, sit on somebody, bat things away and take people for a ride. Called after they have been put in their usual circles. */
final class ZincMotions {
    /** How much smaller than a blaze a Flicker is drawn. */
    private static final float SMALL = 0.875F;
    /** Where the head of a Flicker is while it sits on somebody. */
    private static final float PERCHED = Moment.FEET - 0.25F * 16 / SMALL;
    /** The point below its head that the cage of a blaze hangs from. */
    private static final float HOOK = 2.4F;
    // Where the motion keeps these.
    private static final int NERVES = 3;

    private ZincMotions() {
    }

    private static Pose.Part part(int hot) {
        return new Pose(1, hot).rod(0);
    }

    private static float around(Pose.Part rod) {
        return (float) Mth.atan2(rod.at.z, rod.at.x);
    }

    // The Flicker

    static void flicker(ZincFlicker flicker, Moment now) {
        LivingEntity ward = flicker.ward();
        if (ward != null) {
            ride(flicker, ward, now);
            return;
        }
        twitch(flicker, now);
        if (now.move == Move.ZIP) dart(now);
        else if (now.move == Move.MOUNT) leap(now);
    }

    /** It cannot keep still. Every now and then all of its rods flinch. */
    private static void twitch(ZincFlicker flicker, Moment now) {
        float beat = (now.age + flicker.getId() * 7) % 31, flinch = Math.max(Ease.hit(beat, 3, 6), Ease.hit(beat, 8, 5) * 0.7F);
        float nerves = now.motion.follow(NERVES, now.move == Move.NONE && !flicker.isDoused() ? 1 : 0, 0.3F) * flinch;
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            float around = around(rod);
            rod.move(-Mth.cos(around) * nerves * 2, (i & 1) == 0 ? nerves : -nerves, -Mth.sin(around) * nerves * 2).lean(around, -nerves * 0.35F);
        }
        now.pose.head().move(0, -nerves * 0.8F, 0).turn.mul(new Quaternionf().rotationZ(nerves * 0.12F * (beat > 7 ? -1 : 1)));
    }

    /** Pulls itself together, stretches out into a comet, and when it stops the rods still have to. */
    private static void dart(Moment now) {
        float t = now.ticks;
        Pose.Part head = now.pose.head();
        if (now.phase == 0) {
            float crouch = Ease.smooth(t, 0, ZincFlicker.CROUCH);
            for (int i = 0; i < now.pose.rods; i++) {
                Pose.Part rod = now.pose.rod(i);
                float around = around(rod);
                rod.mix(part(1).at(Mth.cos(around) * 3.4F, 13 + (i / 4) * 2, 2.5F + Mth.sin(around) * 3.4F).lean(around, -0.25F), crouch);
            }
            head.move(0, crouch * 3.5F, crouch * 2.5F).stretch = 1 - 0.2F * crouch;
            now.blend = 3;
            return;
        }
        if (now.phase == 1) {
            for (int i = 0; i < now.pose.rods; i++) {
                int ring = i / 4;
                float around = i * Mth.HALF_PI + ring * Mth.PI / 4 + now.age * 0.9F, radius = 3.6F - ring * 1.1F, wave = Mth.sin(now.age * 1.7F - i) * 0.6F;
                Pose.Part rod = now.pose.rod(i).at(Mth.cos(around) * radius, 8 + Mth.sin(around) * radius + wave, 3.5F + ring * 7.5F + (i & 1) * 2);
                rod.point(-Mth.cos(around) * 0.12F, -Mth.sin(around) * 0.12F, 1);
                rod.stretch = 1.25F;
                rod.heat = 0.55F - ring * 0.2F;
            }
            head.at(0, 7.5F, -2.5F).turn.set(new Quaternionf().rotationX(0.2F));
            head.stretch = 0.92F;
            now.blend = 2;
            return;
        }
        // The rods swing past it, all to the front, and then find their circles again.
        float rush = Ease.smooth(t, 0, 2) * (1 - Ease.smooth(t, 2, ZincFlicker.SKID + 1));
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            rod.move(0, -rush, -rush * (4 + (i / 4) * 2)).turn.premul(new Quaternionf().rotationX(-rush * (0.55F + 0.1F * (i & 3))));
        }
        head.move(0, rush, rush * 2).turn.mul(new Quaternionf().rotationX(-rush * 0.3F));
        now.blend = 3;
    }

    /** Opens its rods below it like a claw on the way. */
    private static void leap(Moment now) {
        float open = now.phase == 0 ? Ease.smooth(now.ticks, 0, ZincFlicker.GATHER) * 0.3F : 0.3F + 0.7F * Ease.out(now.ticks, 0, 4), crouch = now.phase == 0 ? Ease.smooth(now.ticks, 0, ZincFlicker.GATHER) : 0;
        for (int i = 0; i < now.pose.rods; i++) {
            Pose.Part rod = now.pose.rod(i);
            claw(rod, i, now, open);
            rod.heat = open * 0.5F;
        }
        now.pose.head().move(0, crouch * 4 - open * 2, 0).stretch = 1 - 0.15F * crouch + (now.phase == 1 ? 0.1F : 0);
        now.blend = 3;
    }

    private static void claw(Pose.Part rod, int i, Moment now, float open) {
        float around = i * Mth.PI / 4 + now.age * 0.25F;
        rod.mix(part(1).at(Mth.cos(around) * 9.5F, 16.5F, Mth.sin(around) * 9.5F).lean(around, -0.75F), open);
    }

    /** Its head floats above them, and its rods go around them like a fence that keeps moving. */
    private static void ride(ZincFlicker flicker, LivingEntity ward, Moment now) {
        Vector3f below = now.local(ward.getPosition(now.partialTick).subtract(flicker.getPosition(now.partialTick)), SMALL);
        float tall = ward.getBbHeight() * 16 / SMALL, wide = ward.getBbWidth() * 8 / SMALL, size = Mth.clamp(ward.getBbHeight() / 1.9F, 0.75F, 2);
        int storey = flicker.storey(), turn = (storey & 1) == 0 ? 1 : -1;
        boolean arriving = now.move == Move.MOUNT;
        float snort = now.move == Move.SNORT ? 1 : 0, in = snort * Ease.smooth(now.ticks, 0, ZincFlicker.PUFF - 1) * (1 - Ease.in(now.ticks, ZincFlicker.PUFF - 1, ZincFlicker.PUFF));
        float puff = snort * Ease.hit(now.ticks, ZincFlicker.PUFF, 8), gone = snort * Ease.smooth(now.ticks, ZincFlicker.SNORT - 4, ZincFlicker.SNORT);
        for (int i = 0; i < now.pose.rods; i++) {
            int ring = i / 4;
            // The two rings go against each other, and so do those of every other one in a stack.
            float around = now.inWorld((i * Mth.HALF_PI + ring * Mth.PI / 4 + now.spin * (ring == 0 ? 0.12F : -0.095F)) * turn + storey * 0.6F);
            float breath = Mth.sin(now.age * 0.12F + i * 0.8F), radius = wide + 4.2F * size + storey * 2.6F + breath * 0.5F;
            float height = (ring == 0 ? 0.3F : 0.7F) * tall + breath * 0.9F + (storey % 3) * 2.2F;
            // It takes the blow: they are driven inwards and ring.
            radius += -now.jolt * 2.4F * size + in * -1.5F + puff * 5.5F;
            float x = Mth.cos(around), z = Mth.sin(around), buzz = now.jolt * Mth.sin(now.age * 4.3F + i * 2);
            Pose.Part orbit = part(1).at(below.x + x * radius + now.lagX * 0.4F, below.y - height + Moment.FEET + buzz, below.z + z * radius + now.lagZ * 0.4F).lean(around, -0.1F + now.jolt * 0.35F + puff * 0.8F - in * 0.15F);
            // Leaning into the turn.
            orbit.turn.premul(new Quaternionf().rotationAxis((ring == 0 ? -0.16F : 0.16F) * turn, x, 0, z));
            orbit.size = size;
            float closed = arriving ? Ease.over(now.ticks, (i & 3) * 0.7F, ZincFlicker.WRAP - 3 + (i & 3)) : 1;
            Pose.Part rod = now.pose.rod(i);
            if (closed < 1 || arriving) {
                claw(rod, i, now, 1);
                rod.move(0, 5, 0);
                // Down and around them in a spiral.
                float left = 1 - Mth.clamp(closed, 0, 1);
                orbit.at.sub(below.x, 0, below.z).rotateY(left * 3 * turn).add(below.x, 0, below.z);
                rod.mix(orbit, closed);
                rod.size = Mth.lerp(Mth.clamp(closed, 0, 1), 1, size);
            } else rod.set(orbit);
            // They come up to it again when it is about to go.
            if (gone > 0) rod.mix(part(1).at(x * 6, PERCHED + 7, z * 6).lean(around, -0.3F), gone);
            rod.heat = Math.max(now.jolt * 0.9F, Math.max(puff, arriving ? 0.5F * (1 - closed) : 0));
        }
        Pose.Part head = now.pose.head();
        now.look(0, PERCHED + Mth.sin(now.age * 0.1F) * 0.7F + now.jolt * 1.6F, 0);
        if (snort > 0) {
            // Draws breath, blows it out, and shakes its head at them.
            float shake = Mth.sin((now.ticks - ZincFlicker.PUFF) * 1.15F) * Ease.part(now.ticks, ZincFlicker.PUFF, ZincFlicker.PUFF + 2) * (1 - gone);
            Vector3f push = now.aimed(0, 0, in * 1.5F - puff * 3);
            head.move(push.x, push.y - in * 1.5F + puff * 2.2F, push.z).turn.mul(new Quaternionf().rotationYXZ(shake * 0.4F, -in * 0.35F + puff * 0.45F, 0));
            head.size = 1 + in * 0.14F - puff * 0.06F;
            head.heat = in * 0.5F + puff * 0.4F;
            if (in > 0) now.shake(in * 0.35F);
        }
        Vector3f late = now.local(flicker.catchUp(now.partialTick), SMALL);
        for (Pose.Part each : now.pose.parts) each.at.add(late);
        now.blend = arriving ? 2 : 4;
    }

    /** Whoever it sits on would have the rods in front of their eyes. They see the ones at the edge of the screen instead. Nothing may change the pose after this. */
    static void finish(ZincFlicker flicker, Moment now) {
        if (isOnViewer(flicker)) for (int i = 0; i < now.pose.rods; i++) now.pose.rod(i).size = 0;
    }

    private static boolean isOnViewer(ZincFlicker flicker) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity viewer = minecraft.getCameraEntity();
        return viewer != null && minecraft.options.getCameraType().isFirstPerson() && flicker.ward() == viewer;
    }

    // The blaze

    static void blaze(ZincBlaze blaze, Moment now) {
        if (now.move == Move.SWAT) swat(blaze, now);
        else if (now.move == Move.CAGE) cage(blaze, now);
        bat(blaze, now);
    }

    /** Both hands on the bat, so to speak: far back, all the way around, and the others go along with it. */
    private static void swat(ZincBlaze blaze, Moment now) {
        float t = now.ticks, side = blaze.activeSide(), back = Ease.smooth(t, 0, ZincBlaze.SWAT - 3), hit = Ease.smooth(t, ZincBlaze.SWAT - 3, ZincBlaze.SWAT + 1.5F), home = Ease.smooth(t, ZincBlaze.SWAT + 3, ZincBlaze.SWAT_END);
        float up = Math.max(back, hit) * (1 - home), angle = side * Mth.lerp(hit, 2.1F, -1.5F), radius = 9 + 4.5F * Mth.sin(hit * Mth.PI);
        float x = Mth.sin(angle), z = -Mth.cos(angle);
        Vector3f at = now.aimed(x * radius, 4 - (1 - hit) * 5 * back, z * radius), way = now.aimed(-x, (1 - hit) * 0.9F, -z);
        int used = blaze.activeRod();
        Pose.Part rod = now.pose.rod(used).mix(part(-1).at(at.x, at.y, at.z).point(-way.x, -way.y, -way.z), Mth.clamp(up, 0, 1));
        rod.stretch = 1 + 0.5F * up;
        rod.size = 1 + 0.15F * up;
        rod.heat = Math.max(hit * (1 - home) * 0.7F, now.jolt);
        float twist = side * (back * (1 - hit) * 0.5F - hit * (1 - home) * 0.7F);
        for (int i = 0; i < MetalBlaze.RODS; i++) if (i != used) now.pose.rod(i).at.rotateY(-twist * (1.2F - 0.25F * (i / 4)));
        now.pose.head().turn.mul(new Quaternionf().rotationYXZ(-twist * 0.35F, 0, twist * 0.45F));
        now.blend = 3;
    }

    /** A rod is where something is about to hit, swings through it, and goes back as if nothing had happened. */
    private static void bat(ZincBlaze blaze, Moment now) {
        float busy = 0;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            ZincBlaze.Bat bat = blaze.bat(i);
            if (bat == null) continue;
            float t = blaze.tickCount - bat.since() + now.partialTick, out = Ease.out(t, 0, ZincBlaze.LEAD - 0.6F) * (1 - Ease.smooth(t, ZincBlaze.LEAD + 2, ZincBlaze.BATTING));
            Vector3f at = now.local(bat.at(), 1).add(0, Moment.FEET, 0);
            Vector3f way = new Vector3f(at.x, at.y - 8, at.z).normalize();
            // A flat blow, across the way that it came.
            Vector3f across = new Vector3f(-way.z, 0, way.x);
            if (across.lengthSquared() < 0.01F) across.set(1, 0, 0);
            across.normalize();
            float swing = Mth.lerp(Ease.smooth(t, ZincBlaze.LEAD - 2.2F, ZincBlaze.LEAD + 1.5F), -1.25F, 1.15F) * ((i & 1) == 0 ? 1 : -1);
            Vector3f along = new Vector3f(way).mul(Mth.cos(swing)).add(new Vector3f(across).mul(Mth.sin(swing)));
            // It is held at one end, further in.
            Pose.Part held = part(-1).at(at.x - way.x * 3 + along.x * 3, at.y - way.y * 3 + along.y * 3, at.z - way.z * 3 + along.z * 3).point(along.x, along.y, along.z);
            Pose.Part rod = now.pose.rod(i).mix(held, out);
            rod.stretch = 1 + 0.35F * out;
            rod.heat = Math.max(rod.heat, Math.max(Ease.hit(t, ZincBlaze.LEAD - 0.6F, 7), out * 0.4F));
            float kick = Ease.hit(t, ZincBlaze.LEAD - 0.6F, 6);
            busy = Math.max(busy, kick);
            now.pose.head().move(-way.x * kick, 0, -way.z * kick);
        }
        // The others flinch.
        for (int i = 0; busy > 0 && i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i);
            if (blaze.bat(i) == null && now.move == Move.NONE) rod.lean(around(rod), busy * 0.2F);
        }
    }

    /** Eight bars around somebody and a crown of four above them. */
    private static void cage(ZincBlaze blaze, Moment now) {
        Entity victim = blaze.getFirstPassenger();
        float tall = victim == null ? 1.8F : victim.getBbHeight(), wide = victim == null ? 0.6F : victim.getBbWidth(), t = now.ticks;
        // From its feet, where y points up.
        Vec3 lean = blaze.lean(now.partialTick);
        Vector3f hang = now.local(lean, 1);
        float angle = hang.length() / 16;
        Quaternionf swing = angle < 0.002F ? new Quaternionf() : new Quaternionf().rotationAxis(angle, new Vector3f(hang.z, 0, -hang.x).normalize());
        float middle = HOOK + (tall / 2 + 0.25F) * 16, radius = Math.max(wide * 8 + 3, 7), length = tall * 16 * 0.66F, turned = now.age * 0.045F;
        float open = now.phase == 0 ? Ease.out(t, 1, ZincBlaze.SNAP - 4) : 0, shut = now.phase == 0 ? Ease.in(t, ZincBlaze.SNAP - 3, ZincBlaze.SNAP) : 1;
        float burst = now.phase == 3 ? Ease.out(t, 0, 5) : 0, back = now.phase == 3 ? Ease.smooth(t, 8, ZincBlaze.SETTLE) : 0, slam = now.phase == 1 ? Ease.hit(now.ticks, 0, 6) : 0;
        for (int i = 0; i < MetalBlaze.RODS; i++) {
            Pose.Part rod = now.pose.rod(i), circle = part(-1);
            circle.set(rod);
            boolean crown = i < ZincBlaze.CROWN;
            float around = crown ? i * Mth.HALF_PI + turned * 2 : (i - ZincBlaze.CROWN) * Mth.PI / 4 + turned, x = Mth.cos(around), z = Mth.sin(around);
            Pose.Part bar = part(-1);
            if (crown) {
                // The arms that the bars hang from.
                bar.at(x * (radius * 0.55F + 1), HOOK + 0.5F, z * (radius * 0.55F + 1)).point(x, 0.35F, z);
            } else {
                bar.at(x * (radius + slam * 1.8F), middle + 1.5F, z * (radius + slam * 1.8F)).lean(around, -0.09F);
                bar.size = 1.2F;
                bar.stretch = length / 8 / bar.size;
            }
            bar.at.sub(0, HOOK, 0);
            swing.transform(bar.at).add(0, HOOK, 0);
            bar.turn.premul(swing);
            if (now.phase == 0) {
                Pose.Part wideOpen = crown ? part(-1).at(x * 6, -1.5F, z * 6).point(x, -0.6F, z) : part(-1).at(x * 14, 13, z * 14).lean(around, -0.95F);
                wideOpen.stretch = crown ? 1 : 1.3F;
                rod.mix(wideOpen, open).mix(bar, shut);
            } else rod.set(bar);
            if (burst > 0) {
                // All of them at once, out to all sides, those of the crown upwards.
                float far = crown ? 13 : 21 + (i & 1) * 3;
                Pose.Part flung = part(-1).at(x * far, crown ? -7 : 9 + (i & 1) * 3, z * far).point(x, crown ? -0.7F : 0.1F, z);
                flung.stretch = 1.4F;
                rod.mix(flung, burst).mix(circle, back);
            }
            rod.heat = Math.max(slam, Math.max(open * 0.4F * (1 - shut), now.phase == 3 ? (1 - back) * (1 - Ease.part(t, 3, 14)) : 0.2F + Math.min(angle * 0.55F, 0.6F)));
        }
        Pose.Part head = now.pose.head();
        Quaternionf along = new Quaternionf().slerp(swing, 0.35F);
        head.turn.premul(along);
        head.move(-hang.x / 16 * 1.5F, slam * 2 - burst * (1 - back) * 2.5F, -hang.z / 16 * 1.5F);
        if (now.phase == 3) head.turn.mul(new Quaternionf().rotationX(burst * (1 - back) * -0.4F));
        head.heat = slam * 0.6F + burst * (1 - back) * 0.5F;
        now.blend = now.phase == 0 ? 3 : now.phase == 1 ? 1.5F : 2;
    }
}

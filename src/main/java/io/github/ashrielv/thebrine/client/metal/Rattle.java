package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** The blaze in a pylon wants to get its cage open, but there is a block in front of that, so it bumps its head into the lid until everything rattles. All times are ticks since it has begun. */
final class Rattle {
    /** How far its head goes down before and up to the lid, in pixels, and how long both take. */
    private static final float DIP = 1.4F, JUMP = 1.9F, SINK = 6, RUSH = 2;
    /** How far the halves of the cage get, in degrees. After that they are at the block above. */
    private static final float GAP = 6.5F, TILT = 1.9F;

    private Rattle() {
    }

    static boolean isOver(float ticks) {
        return ticks >= Pylon.FIT;
    }

    /** What its head and rods do. The lid is at the top of the cage, wherever that is. */
    static void pose(Pose pose, Direction top, float ticks) {
        if (isOver(ticks)) return;
        float lift = 0, close = 0, hit = 0;
        for (int bump : Pylon.BUMPS) {
            float t = ticks - bump;
            close = Math.max(close, 1 - Math.abs(t) / 3);
            if (t < -SINK) continue;
            if (t < -RUSH) lift -= DIP * Ease.smooth(t, -SINK, -RUSH);
            else if (t < 0) lift += Mth.lerp(Ease.in(t, -RUSH, 0), -DIP, JUMP);
            else {
                float left = (float) Math.exp(-t * 0.55F);
                lift += JUMP * left * Mth.cos(t * 0.85F);
                hit += left;
            }
        }
        // It looks at what is in its way, unless that is right in front of its face, and shakes its head when it has had enough.
        float up = Ease.smooth(ticks, 1, 6) * (1 - Ease.smooth(ticks, 40, 45)) * (1 - close), no = Ease.smooth(ticks, 41, 44) * (1 - Ease.smooth(ticks, 49, Pylon.FIT));
        Pose.Part head = pose.head().move(no * Mth.sin(ticks * 1.7F) * 0.3F, -lift, 0);
        head.turn.rotateY(no * Mth.sin(ticks * 1.7F) * 0.35F).rotateX(-0.42F * up * top.getStepY());
        if (top.getAxis().isVertical()) head.stretch = 1 - 0.14F * Math.min(hit, 1);
        for (int i = 0; i < pose.rods; i++) {
            Pose.Part rod = pose.rod(i);
            float shake = Math.min(hit, 1) * Mth.sin(ticks * 2.3F + i * 1.9F), around = (float) Mth.atan2(rod.at.z, rod.at.x);
            rod.move(Mth.cos(around) * shake * 0.5F, -lift * 0.3F, Mth.sin(around) * shake * 0.5F).lean(around, shake * 0.16F);
        }
    }

    /** How far this half of the cage has been knocked open, in degrees. It falls shut again and bounces. */
    static float gap(float ticks, int side) {
        return isOver(ticks) ? 0 : GAP * Math.min(sum(ticks, side, 0.26F, true), 1);
    }

    /** How far this half leans to the front or to the back, in degrees. */
    static float tilt(float ticks, int side) {
        return isOver(ticks) ? 0 : TILT * Mth.clamp(sum(ticks, side, 0.2F, false), -1, 1);
    }

    private static float sum(float ticks, int side, float fade, boolean gap) {
        float sum = 0;
        for (int bump : Pylon.BUMPS) {
            float t = ticks - bump;
            if (t >= 0) sum += (float) Math.exp(-t * fade) * (gap ? Math.abs(Mth.cos(t * (1.25F + side * 0.2F))) : Mth.sin(t * 2.4F + side * 2));
        }
        return sum;
    }
}

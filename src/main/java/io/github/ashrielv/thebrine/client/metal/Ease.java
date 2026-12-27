package io.github.ashrielv.thebrine.client.metal;

import net.minecraft.util.Mth;

/** Curves that make things move like they weigh something. All of them go from 0 to 1 and take any number. */
public final class Ease {
    private Ease() {
    }

    /** How much of the time between these two has passed. */
    public static float part(float time, float from, float to) {
        return Mth.clamp((time - from) / (to - from), 0, 1);
    }

    public static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float smooth(float time, float from, float to) {
        return smooth(part(time, from, to));
    }

    /** Starts slowly and ends at full speed. */
    public static float in(float time, float from, float to) {
        float t = part(time, from, to);
        return t * t * t;
    }

    /** Starts at full speed and slows down. */
    public static float out(float time, float from, float to) {
        float t = 1 - part(time, from, to);
        return 1 - t * t * t;
    }

    /** Shoots a little beyond its goal and comes back. */
    public static float over(float time, float from, float to) {
        float t = part(time, from, to) - 1;
        return 1 + 2.7F * t * t * t + 1.7F * t * t;
    }

    /** From 1 at that time down to 0, and 0 before it. */
    public static float hit(float time, float at, float ticks) {
        if (time < at) return 0;
        float left = 1 - part(time, at, at + ticks);
        return left * left;
    }
}

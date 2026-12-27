package io.github.ashrielv.thebrine.client.metal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Remembers how a mob looked, so that nothing ever jumps: when it starts to do something else, the difference between the old pose and the
 * new one melts away over a few ticks.
 */
final class Motion {
    private static final Map<LivingEntity, Motion> ALL = new WeakHashMap<>();

    private final int rods;
    private final Pose shown, rest;
    private final float[] values = new float[48];
    private float time = Float.NaN, passed;
    private int serial;
    private float blendStart, blendTicks;
    private boolean fresh = true;

    private Motion(int rods) {
        this.rods = rods;
        this.shown = new Pose(rods, 1);
        this.rest = new Pose(rods, 1);
    }

    /** The game tells mobs apart by numbers only, and the next server starts to count anew. */
    static void forgetAll() {
        ALL.clear();
    }

    /** How a part of this mob was posed in the last frame, or null if it has not been drawn. */
    @Nullable
    static Pose.Part shown(LivingEntity mob, int part) {
        Motion motion = ALL.get(mob);
        return motion == null || motion.fresh || part >= motion.shown.parts.length ? null : motion.shown.parts[part];
    }

    /** One of its numbers in the last frame, or 0 if there is none. */
    static float value(LivingEntity mob, int slot) {
        Motion motion = ALL.get(mob);
        return motion == null || Float.isNaN(motion.values[slot]) ? 0 : motion.values[slot];
    }

    /** Call this once per frame, before anything else. */
    static Motion of(LivingEntity mob, int rods, float time) {
        Motion motion = ALL.get(mob);
        if (motion == null || motion.rods != rods) ALL.put(mob, motion = new Motion(rods));
        motion.passed = Float.isNaN(motion.time) ? 0 : time - motion.time;
        if (motion.passed < 0 || motion.passed > 20) {
            motion.fresh = true;
            motion.passed = 0;
        }
        if (motion.fresh) Arrays.fill(motion.values, Float.NaN);
        motion.time = time;
        return motion;
    }

    /** A number that moves towards its goal, by at most this much per tick. */
    float approach(int slot, float goal, float perTick) {
        float value = this.values[slot];
        return this.values[slot] = Float.isNaN(value) ? goal : Mth.approach(value, goal, perTick * this.passed);
    }

    /** A number that follows its goal, faster while it is far away. */
    float follow(int slot, float goal, float rate) {
        float value = this.values[slot];
        return this.values[slot] = Float.isNaN(value) ? goal : value + (goal - value) * (1 - (float) Math.exp(-rate * this.passed));
    }

    /** The same for an angle in radians. */
    float turn(int slot, float goal, float rate) {
        float value = this.values[slot];
        return this.values[slot] = Float.isNaN(value) ? goal : value + wrap(goal - value) * (1 - (float) Math.exp(-rate * this.passed));
    }

    /** A number that grows by this much per tick. */
    float run(int slot, float perTick) {
        float value = this.values[slot];
        return this.values[slot] = Float.isNaN(value) ? 0 : value + perTick * this.passed;
    }

    /** Ticks since this was last false. */
    float since(int slot, boolean active) {
        float value = this.values[slot];
        return this.values[slot] = active ? Float.isNaN(value) ? 1000 : value + this.passed : 0;
    }

    static float wrap(float angle) {
        return angle - Mth.TWO_PI * Math.round(angle / Mth.TWO_PI);
    }

    /** Smooths out the pose. The serial changes whenever the mob starts something new, and getting there takes this many ticks. */
    void settle(Pose pose, int serial, float ticks) {
        if (!this.fresh && serial != this.serial) {
            this.blendStart = this.time;
            this.blendTicks = ticks;
            for (int i = 0; i < pose.parts.length; i++) {
                Pose.Part old = this.shown.parts[i], now = pose.parts[i], rest = this.rest.parts[i];
                rest.at.set(old.at).sub(now.at);
                rest.turn.set(old.turn).mul(new Quaternionf(now.turn).conjugate());
                rest.size = old.size - now.size;
                rest.stretch = old.stretch - now.stretch;
                rest.heat = old.heat - now.heat;
                rest.dull = old.dull - now.dull;
            }
        }
        this.serial = serial;
        this.fresh = false;
        float left = this.blendTicks <= 0 ? 0 : 1 - Ease.smooth((this.time - this.blendStart) / this.blendTicks);
        for (int i = 0; i < pose.parts.length; i++) {
            Pose.Part part = pose.parts[i], rest = this.rest.parts[i];
            if (left > 0) {
                part.at.add(new Vector3f(rest.at).mul(left));
                part.turn.premul(new Quaternionf().slerp(rest.turn, left));
                part.size += rest.size * left;
                part.stretch += rest.stretch * left;
                part.heat += rest.heat * left;
                part.dull += rest.dull * left;
            }
            this.shown.parts[i].set(part);
        }
    }
}

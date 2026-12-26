package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.Mth;

/** A number that slides towards another one, tick by tick. */
public final class Fade {
    private final float step;
    private float value, old;

    Fade(float step, float value) {
        this.step = step;
        this.value = this.old = value;
    }

    void tick(float goal) {
        this.old = this.value;
        this.value = Mth.approach(this.value, goal, this.step);
    }

    void set(float value) {
        this.value = value;
    }

    public float get(float partialTick) {
        return Mth.lerp(partialTick, this.old, this.value);
    }
}

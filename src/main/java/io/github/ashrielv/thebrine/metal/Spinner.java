package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.Mth;

/** The whirl of a lead one, which takes its time to get going. Both sides work it out on their own from when it began. */
public final class Spinner {
    private final float acceleration, top;
    private float speed, angle, angleO;

    Spinner(float acceleration, float top) {
        this.acceleration = acceleration;
        this.top = top;
    }

    void tick(boolean spinning) {
        if (!spinning && this.speed == 0) this.angle = 0;
        this.speed = spinning ? Math.min(this.speed + this.acceleration, this.top) : Math.max(this.speed * 0.8F - 0.005F, 0);
        this.angleO = this.angle;
        this.angle += this.speed;
    }

    /** In radians, counted like atan2(z, x). */
    public float angle(float partialTick) {
        return Mth.lerp(partialTick, this.angleO, this.angle);
    }

    /** From 0 to 1. */
    public float pace() {
        return this.speed / this.top;
    }

    float from() {
        return this.angleO;
    }

    float speed() {
        return this.speed;
    }
}

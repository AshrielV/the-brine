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
        this.tick(spinning, 1);
    }

    /** @param way 1, or -1 for the other way round. If that changes, it slows down first and then gets going again. */
    void tick(boolean spinning, int way) {
        if (!spinning && this.speed == 0) this.angle = 0;
        if (spinning) this.speed = Mth.approach(this.speed, way * this.top, this.speed * way < 0 ? this.acceleration * 2 : this.acceleration);
        else this.speed = Mth.sign(this.speed) * Math.max(Math.abs(this.speed) * 0.8F - 0.005F, 0);
        this.angleO = this.angle;
        this.angle += this.speed;
    }

    /** In radians, counted like atan2(z, x). */
    public float angle(float partialTick) {
        return Mth.lerp(partialTick, this.angleO, this.angle);
    }

    /** From 0 to 1. */
    public float pace() {
        return Math.abs(this.speed) / this.top;
    }

    /** From -1 to 1. */
    public float drift() {
        return this.speed / this.top;
    }

    float from() {
        return this.angleO;
    }

    float speed() {
        return this.speed;
    }
}

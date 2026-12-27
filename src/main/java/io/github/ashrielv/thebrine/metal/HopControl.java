package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Gets around in series of a few quick hops, with a moment to look around after each of those. */
final class HopControl extends GlideControl {
    /** How fast it leaves the ground, and how fast it flies on for each point of its speed. */
    private static final double LIFT = 0.27, PACE = 1.12;
    private static final double STEERING = 0.3;
    private final BrassFlicker flicker;
    private int left = 3, pause;
    private boolean hopping;

    HopControl(BrassFlicker flicker) {
        super(flicker);
        this.flicker = flicker;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.flicker.moves().is(Move.ZIP)) {
            this.hopping = false;
            return;
        }
        if (this.mob.isInWater() || this.mob.isInLava() || this.mob.isInFluidType() || this.mob.isPassenger()) {
            this.hopping = false;
            return;
        }
        boolean grounded = this.mob.onGround();
        Vec3 way = this.wish();
        if (grounded && this.hopping) {
            this.hopping = false;
            if (--this.left <= 0) {
                this.left = 2 + this.mob.getRandom().nextInt(3);
                int least = this.flicker.isHurried() ? 2 : this.mob.getTarget() != null ? 4 : 6;
                this.pause = least + this.mob.getRandom().nextInt(least + 2);
            }
        }
        if (this.pause > 0) this.pause--;
        if (grounded && way.lengthSqr() > 1.0E-4 && this.pause <= 0) {
            Vec3 flight = way.scale(PACE);
            this.mob.setDeltaMovement(flight.x, LIFT + this.mob.getRandom().nextDouble() * 0.05, flight.z);
            this.mob.hasImpulse = true;
            this.hopping = true;
            this.flicker.hop();
        } else if (!grounded && this.hopping) {
            Vec3 movement = this.mob.getDeltaMovement(), flight = way.scale(PACE);
            // Flickers float down slowly, but there is no time for that between two hops.
            this.mob.setDeltaMovement(Mth.lerp(STEERING, movement.x, flight.x), movement.y < 0 ? movement.y * 1.6 - 0.02 : movement.y, Mth.lerp(STEERING, movement.z, flight.z));
        }
        // It never takes a step.
        this.mob.setZza(0);
        this.mob.setXxa(0);
    }

    /** Where the game would have it walk, in blocks per tick. */
    private Vec3 wish() {
        float yaw = this.mob.getYRot() * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw), side = this.mob.xxa, ahead = this.mob.zza;
        return new Vec3(side * cos - ahead * sin, 0, ahead * cos + side * sin);
    }
}

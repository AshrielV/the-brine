package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Gets around in straight lines. At the end of each of them it stops and turns on the spot, and nothing makes it turn before that. */
final class LineControl extends GlideControl {
    /** Blocks per tick for each point of its speed. */
    private static final double PACE = 0.62;
    /** Degrees per tick on the spot, and how exactly it has to face the way it is going to go. */
    private static final float TURN = 24, EXACT = 3;
    private static final int PATIENCE = 80;
    /** Where the line ends that it is on, and which way that is. */
    @Nullable
    private Vec3 end;
    private Vec3 heading = Vec3.ZERO;
    private int since;
    /** What it was told to do in this tick. */
    @Nullable
    private Vec3 dash;

    LineControl(ConstantanFlicker flicker) {
        super(flicker);
    }

    /** Goes exactly like this for a tick, in blocks per tick. */
    void dash(Vec3 movement) {
        this.dash = movement;
        this.end = null;
        this.mob.getNavigation().stop();
        this.operation = Operation.WAIT;
    }

    @Override
    public void tick() {
        if (this.dash != null) {
            this.go(this.dash);
            this.dash = null;
            return;
        }
        if (this.mob.isInWater() || this.mob.isPassenger()) {
            this.end = null;
            super.tick();
            return;
        }
        boolean wants = this.operation == Operation.MOVE_TO;
        this.operation = Operation.WAIT;
        if (!wants && this.mob.getNavigation().isDone()) this.end = null;
        else if (wants && this.end == null) {
            Vec3 way = new Vec3(this.wantedX - this.mob.getX(), 0, this.wantedZ - this.mob.getZ());
            if (way.lengthSqr() > 0.01) {
                this.end = new Vec3(this.wantedX, 0, this.wantedZ);
                this.heading = way.normalize();
                this.since = 0;
            }
        }
        if (this.end == null) {
            this.go(Vec3.ZERO);
            return;
        }
        float yaw = (float) (Mth.atan2(this.heading.z, this.heading.x) * Mth.RAD_TO_DEG) - 90;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, TURN));
        this.mob.yBodyRot = this.mob.getYRot();
        if (Math.abs(Mth.wrapDegrees(yaw - this.mob.getYRot())) > EXACT) {
            this.go(Vec3.ZERO);
            return;
        }
        double left = this.end.subtract(this.mob.getX(), 0, this.mob.getZ()).dot(this.heading), pace = this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier * PACE;
        // The game looks at this to see whether it is stuck.
        this.mob.setSpeed((float) (this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier));
        if (left <= 0.04 || ++this.since > PATIENCE || this.since > 4 && this.mob.horizontalCollision) {
            this.end = null;
            this.go(Vec3.ZERO);
            return;
        }
        this.go(this.heading.scale(Math.min(pace, left)));
    }

    private void go(Vec3 movement) {
        this.mob.setDeltaMovement(movement.x, this.mob.getDeltaMovement().y, movement.z);
        this.mob.setZza(0);
        this.mob.setXxa(0);
    }
}

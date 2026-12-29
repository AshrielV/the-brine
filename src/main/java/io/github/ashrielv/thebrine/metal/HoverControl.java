package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Floats above the ground at the height that the blaze prefers, or at the one it was told. */
class HoverControl extends MoveControl {
    /** Blocks per tick for each point of its speed, about as fast as it would walk. */
    private static final double PACE = 0.6;
    private static final int SEARCH_DEPTH = 10;
    private static final double CLEARANCE = 0.8;
    protected final MetalBlaze blaze;
    @Nullable
    private Vec3 direction;
    private double pace;
    private double altitude = Double.NaN;
    /** Where it is dragged, whatever its path or the ground is like. */
    @Nullable
    private Vec3 drive;
    private double grip;

    HoverControl(MetalBlaze blaze) {
        super(blaze);
        this.blaze = blaze;
    }

    /** How far above its path this one may float. */
    static double clearance(MetalBlaze blaze) {
        return Math.max(CLEARANCE, blaze.hoverHeight());
    }

    /** Drifts in this direction for a tick. */
    void glide(Vec3 direction, double speed) {
        this.direction = direction;
        this.pace = speed;
        this.blaze.getNavigation().stop();
        this.operation = Operation.WAIT;
    }

    /** Flies exactly like this for a tick, in blocks per tick. */
    void drive(Vec3 velocity) {
        this.drive(velocity, 0.3);
    }

    /** @param grip how much of the way to that speed it gets in this tick */
    void drive(Vec3 velocity, double grip) {
        this.drive = velocity;
        this.grip = grip;
        this.blaze.getNavigation().stop();
        this.operation = Operation.WAIT;
    }

    /** Whether somebody has told it how to fly in this tick. */
    protected boolean isDriven() {
        return this.drive != null;
    }

    /** Forgets all that it was told. */
    protected void forget() {
        this.drive = this.direction = null;
        this.altitude = Double.NaN;
        this.operation = Operation.WAIT;
    }

    /** Rises or sinks to this height for a tick, or as close to it as its path allows. */
    void setAltitude(double altitude) {
        this.altitude = altitude;
    }

    @Override
    public void tick() {
        if (this.drive != null) {
            this.blaze.setDeltaMovement(this.blaze.getDeltaMovement().lerp(this.drive, this.grip));
            this.forget();
            return;
        }
        Vec3 wish = Vec3.ZERO;
        double top = this.blaze.getAttributeValue(Attributes.MOVEMENT_SPEED) * PACE, y = this.altitude;
        double bob = Math.sin((this.blaze.tickCount + this.blaze.getId() * 13) * 0.09) * 0.12;
        LivingEntity target = this.blaze.getTarget();
        if (this.operation == Operation.MOVE_TO) {
            this.operation = Operation.WAIT;
            Vec3 way = new Vec3(this.wantedX - this.blaze.getX(), this.wantedY - this.blaze.getY(), this.wantedZ - this.blaze.getZ());
            double distance = way.horizontalDistance();
            if (distance > 0.1) wish = way.multiply(1, 0, 1).scale(Math.min(top * this.speedModifier, distance) / distance);
            if (this.blaze.horizontalCollision) {
                // A step, a doorway or a low ceiling: exactly along the path is the way through.
                y = this.wantedY + 0.1;
                bob = 0;
            } else y = Mth.clamp(Double.isNaN(y) ? this.wantedY + this.blaze.hoverHeight() : y, this.wantedY, this.wantedY + clearance(this.blaze));
            // The game looks at this to see whether it is stuck.
            this.blaze.setSpeed((float) (this.blaze.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier));
            if (target == null && distance > 0.3) this.face(way);
        } else if (this.direction != null) wish = this.direction.multiply(1, 0, 1).scale(top * this.pace);
        if (target != null) this.face(target.position().subtract(this.blaze.position()));
        this.direction = null;
        this.altitude = Double.NaN;

        boolean diving = this.blaze.isInWater() && this.blaze.dives();
        // Down there it stays at the depth it is at.
        if (Double.isNaN(y)) y = diving ? this.blaze.getY() : this.ground() + this.blaze.hoverHeight();
        double rise = Mth.clamp((y + bob - this.blaze.getY()) * 0.16, -0.16, 0.22);
        if (this.blaze.isInWater() && !diving) rise = 0.15;
        Vec3 movement = this.blaze.getDeltaMovement();
        // Slowly enough that it can still be knocked about.
        this.blaze.setDeltaMovement(Mth.lerp(0.14, movement.x, wish.x), Mth.lerp(0.2, movement.y, rise), Mth.lerp(0.14, movement.z, wish.z));
    }

    protected void face(Vec3 way) {
        this.blaze.setYRot(this.rotlerp(this.blaze.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, 20));
        this.blaze.yBodyRot = this.blaze.getYRot();
    }

    double ground() {
        return ground(this.blaze);
    }

    /** The height of what is below: ground, water or lava. */
    static double ground(Mob mob) {
        Vec3 from = mob.position().add(0, 0.3, 0);
        BlockHitResult hit = SubLevels.clip(mob.level(), new ClipContext(from, from.add(0, -SEARCH_DEPTH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mob));
        return hit.getType() == HitResult.Type.MISS ? from.y - SEARCH_DEPTH : hit.getLocation().y;
    }
}

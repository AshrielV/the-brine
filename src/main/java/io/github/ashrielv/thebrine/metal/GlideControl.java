package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Walks where it is told, and can also step sideways and backwards while it faces its target, without falling off anything. */
final class GlideControl extends MoveControl {
    private static final int LARGEST_DROP = 3;
    /** Blocks per tick for each point of its speed, under water. */
    private static final double SWIM_PACE = 0.6;
    @Nullable
    private Vec3 direction;
    private double pace;

    private final MetalFlicker flicker;

    GlideControl(MetalFlicker flicker) {
        super(flicker);
        this.flicker = flicker;
    }

    void glide(Vec3 direction, double speed) {
        this.direction = direction.multiply(1, 0, 1).normalize();
        this.pace = speed;
        this.mob.getNavigation().stop();
        this.operation = Operation.WAIT;
    }

    @Override
    public void tick() {
        Vec3 wanted = this.direction;
        this.direction = null;
        if (this.flicker.isInWater() && this.flicker.dives()) {
            this.swim(wanted);
            return;
        }
        if (wanted == null || this.operation == Operation.MOVE_TO) {
            // The game only looks after the way forward. Without this it would drift on to the side.
            this.mob.setXxa(0);
            super.tick();
            return;
        }
        LivingEntity target = this.mob.getTarget();
        if (target != null) {
            float yaw = (float) (Mth.atan2(target.getZ() - this.mob.getZ(), target.getX() - this.mob.getX()) * Mth.RAD_TO_DEG) - 90;
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 25));
        }
        float speed = (float) (this.pace * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
        this.mob.setSpeed(speed);
        this.mob.setZza(0);
        for (int turn : new int[]{0, 40, -40, 80, -80}) {
            Vec3 way = wanted.yRot(turn * Mth.DEG_TO_RAD);
            if (!this.isSafe(way)) continue;
            float yaw = this.mob.getYRot() * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
            this.mob.setZza((float) (way.z * cos - way.x * sin) * speed);
            this.mob.setXxa((float) (way.x * cos + way.z * sin) * speed);
            return;
        }
        this.mob.setXxa(0);
    }

    /** Goes wherever it wants, up and down as well. When it wants nothing it sinks slowly. */
    private void swim(@Nullable Vec3 wanted) {
        double top = this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * SWIM_PACE;
        LivingEntity target = this.mob.getTarget();
        Vec3 wish = new Vec3(0, -0.015 + Math.sin((this.mob.tickCount + this.mob.getId() * 13) * 0.08) * 0.012, 0);
        if (this.operation == Operation.MOVE_TO) {
            this.operation = Operation.WAIT;
            Vec3 way = new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
            if (way.lengthSqr() > 0.02) wish = way.normalize().scale(Math.min(top * this.speedModifier, way.length()));
            // Up a bank.
            if (this.mob.horizontalCollision && way.y > -0.2) wish = wish.add(0, 0.3, 0);
            if (target == null && way.horizontalDistance() > 0.2) this.face(way);
            // The game looks at this to see whether it is stuck.
            this.mob.setSpeed((float) (this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier));
        } else if (wanted != null) {
            double rise = target == null ? 0 : Mth.clamp((target.getY() - this.mob.getY()) * 0.1, -top, top);
            wish = wanted.scale(top * this.pace).add(0, rise, 0);
        }
        if (target != null) this.face(target.position().subtract(this.mob.position()));
        this.mob.setZza(0);
        this.mob.setXxa(0);
        Vec3 movement = this.mob.getDeltaMovement();
        this.mob.setDeltaMovement(movement.lerp(wish, 0.18));
    }

    private void face(Vec3 way) {
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, 20));
    }

    private boolean isSafe(Vec3 way) {
        return step(this.mob, BlockPos.containing(this.mob.position().add(way.scale(0.9)).add(0, 0.1, 0))) != null;
    }

    /** Where someone ends up who takes a step into this block, or null if they had better not. */
    @Nullable
    static BlockPos step(Mob mob, BlockPos pos) {
        PathType here = WalkNodeEvaluator.getPathTypeStatic(mob, pos);
        if (here == PathType.BLOCKED) return isGround(WalkNodeEvaluator.getPathTypeStatic(mob, pos.above())) ? pos.above() : null;
        for (int drop = 0; here == PathType.OPEN && drop < LARGEST_DROP; drop++) {
            pos = pos.below();
            here = WalkNodeEvaluator.getPathTypeStatic(mob, pos);
        }
        return isGround(here) ? pos : null;
    }

    private static boolean isGround(PathType type) {
        return type == PathType.WALKABLE || type == PathType.LAVA || type == PathType.DANGER_FIRE || type == PathType.DAMAGE_FIRE;
    }
}

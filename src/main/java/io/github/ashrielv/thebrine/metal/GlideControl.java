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
    @Nullable
    private Vec3 direction;
    private double pace;

    GlideControl(Mob mob) {
        super(mob);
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

    private boolean isSafe(Vec3 way) {
        BlockPos pos = BlockPos.containing(this.mob.position().add(way.scale(0.9)).add(0, 0.1, 0));
        PathType here = WalkNodeEvaluator.getPathTypeStatic(this.mob, pos);
        if (here == PathType.BLOCKED) return isGround(WalkNodeEvaluator.getPathTypeStatic(this.mob, pos.above()));
        for (int drop = 0; here == PathType.OPEN && drop < LARGEST_DROP; drop++) {
            pos = pos.below();
            here = WalkNodeEvaluator.getPathTypeStatic(this.mob, pos);
        }
        return isGround(here);
    }

    private static boolean isGround(PathType type) {
        return type == PathType.WALKABLE || type == PathType.LAVA || type == PathType.DANGER_FIRE || type == PathType.DAMAGE_FIRE;
    }
}

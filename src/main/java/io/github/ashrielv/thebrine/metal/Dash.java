package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/** How a zinc Flicker is somewhere else in no time. Those of brass can do that as well while one of those sits on them. */
final class Dash {
    private static final double PACE = 0.85;
    private static final double[] LENGTHS = {8, 6, 4}, ANGLES = {0, 0.45, -0.45, 0.9, -0.9, 1.35, -1.35};
    private final PathfinderMob mob;
    private final Moves moves;
    /** What to do when it is over. */
    private final Runnable end;
    private Vec3 goal = Vec3.ZERO;

    <T extends PathfinderMob & MetalMob> Dash(T mob, Runnable end) {
        this.mob = mob;
        this.moves = mob.moves();
        this.end = end;
    }

    /** Starts to dart there, if the way is clear. */
    boolean begin(Vec3 to) {
        Vec3 way = to.subtract(this.mob.position()).multiply(1, 0, 1);
        double length = way.length();
        if (length < 1.2 || !this.isClear(way.scale(1 / length), length)) return false;
        this.goal = to;
        this.mob.getNavigation().stop();
        this.moves.start(Move.ZIP);
        return true;
    }

    /** As far away from there as it gets. */
    boolean flee(Vec3 from) {
        Vec3 away = this.mob.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, this.mob.getYRot()) : away.normalize();
        int side = this.mob.getRandom().nextBoolean() ? 1 : -1;
        for (double length : LENGTHS) for (double angle : ANGLES) if (this.begin(this.mob.position().add(away.yRot((float) angle * side).scale(length)))) return true;
        return false;
    }

    private boolean isClear(Vec3 way, double length) {
        if (this.mob instanceof MetalBlaze) {
            for (double d = 0.5; d <= length; d += 0.5) if (!this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(way.scale(d)))) return false;
            return true;
        }
        BlockPos at = BlockPos.containing(this.mob.position().add(0, 0.1, 0));
        for (double d = 0.7; d < length + 0.7; d += 0.7) {
            Vec3 next = this.mob.position().add(way.scale(Math.min(d, length)));
            at = GlideControl.step(this.mob, BlockPos.containing(next.x, at.getY(), next.z));
            if (at == null) return false;
        }
        return true;
    }

    /** Runs in every tick of the move. */
    void perform(int ticks) {
        Vec3 way = this.goal.subtract(this.mob.position()).multiply(1, 0, 1);
        double left = way.length();
        Vec3 movement = this.mob.getDeltaMovement();
        switch (this.moves.phase()) {
            case 0 -> {
                this.face(way);
                this.mob.setDeltaMovement(movement.multiply(0.5, 1, 0.5));
                if (ticks < ZincFlicker.CROUCH) return;
                this.moves.nextPhase();
                this.mob.playSound(Content.ZINC_ZIP.get(), 0.6F, 0.9F + this.mob.getRandom().nextFloat() * 0.3F);
            }
            case 1 -> {
                if (left < 0.4 || ticks > 2 && this.mob.horizontalCollision || ticks > 14) {
                    this.moves.nextPhase();
                    this.mob.setDeltaMovement(movement.multiply(0.2, 1, 0.2));
                    return;
                }
                this.face(way);
                Vec3 step = way.scale(Math.min(PACE, left) / left);
                this.mob.setDeltaMovement(step.x, movement.y, step.z);
                this.mob.hasImpulse = true;
            }
            default -> {
                if (ticks >= ZincFlicker.SKID) this.end.run();
            }
        }
    }

    private void face(Vec3 way) {
        this.mob.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        this.mob.yBodyRot = this.mob.yHeadRot = this.mob.getYRot();
    }
}

package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** Finds the way for someone who floats above it, over walls and through doors. */
final class HoverNavigation extends FlyingPathNavigation {
    private static final int DETOUR = 64;
    /** How close to a point of the path it has to come, sideways and from below. */
    private static final double BESIDE = 0.45, BELOW = 0.2;
    /** How much higher than it wants to float above the path it may be, so that it does not have to sink onto each point. */
    private static final double SLACK = 0.5;

    private final MetalBlaze blaze;

    HoverNavigation(MetalBlaze blaze, Level level) {
        super(blaze, level);
        this.blaze = blaze;
        this.setCanOpenDoors(false);
        this.setCanFloat(false);
        this.setCanPassDoors(true);
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        return !this.level.getBlockState(pos.below()).isAir();
    }

    /** The game counts a detour as much longer than it is, so with the usual range it never finds the way over a high wall. */
    @Override
    @Nullable
    protected Path createPath(Set<BlockPos> targets, int margin, boolean above, int accuracy, float range) {
        return range < DETOUR ? super.createPath(targets, margin + (int) range - DETOUR, above, accuracy, DETOUR) : super.createPath(targets, margin, above, accuracy, range);
    }

    /** From one point to the next, without cutting corners: those of a wall are in the way. */
    @Override
    protected void followThePath() {
        Vec3 at = this.blaze.position(), off = at.subtract(this.path.getNextEntityPos(this.blaze));
        if (Math.abs(off.x) <= BESIDE && Math.abs(off.z) <= BESIDE && off.y > -BELOW && off.y < HoverControl.clearance(this.blaze) + SLACK) this.path.advance();
        this.doStuckDetection(at);
    }
}

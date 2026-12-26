package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** Walks on land and swims along the surface of lava and molten metal. */
public class LavaNavigation extends GroundPathNavigation {
    public LavaNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new WalkNodeEvaluator() {
            @Override
            public Node getStart() {
                BlockPos surface = LavaPools.surface(this.currentContext.level(), this.mob.blockPosition(), state -> state.is(Metal.MOLTEN));
                return surface != null ? this.getStartNode(surface) : super.getStart();
            }

            /** Lava has no floor, so a shore would look too high to climb. */
            @Override
            protected double getFloorLevel(BlockPos pos) {
                return this.currentContext.level().getFluidState(pos).is(Metal.MOLTEN) ? pos.getY() : super.getFloorLevel(pos);
            }
        };
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    protected boolean hasValidPathType(PathType type) {
        return type == PathType.LAVA || type == PathType.DAMAGE_FIRE || type == PathType.DANGER_FIRE || super.hasValidPathType(type);
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        return this.level.getFluidState(pos).is(Metal.MOLTEN) || super.isStableDestination(pos);
    }
}

package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;

/** Like {@link LavaNavigation}, but for one that also swims through water, up and down as well. */
public class DivingNavigation extends AmphibiousPathNavigation {
    public DivingNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new AmphibiousNodeEvaluator(false) {
            /** The animals of the game that can do this would rather swim. This one does not care. */
            @Override
            public void prepare(PathNavigationRegion region, Mob mob) {
                super.prepare(region, mob);
                mob.setPathfindingMalus(PathType.WALKABLE, 0);
                mob.setPathfindingMalus(PathType.WATER_BORDER, 0);
            }

            @Override
            public Node getStart() {
                BlockPos surface = LavaPools.surface(this.currentContext.level(), this.mob.blockPosition(), state -> state.is(Metal.MOLTEN));
                return surface != null ? this.getStartNode(surface) : super.getStart();
            }

            @Override
            protected double getFloorLevel(BlockPos pos) {
                return this.currentContext.level().getFluidState(pos).is(Metal.MOLTEN) ? pos.getY() : super.getFloorLevel(pos);
            }
        };
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        return this.level.getFluidState(pos).is(Metal.MOLTEN) || super.isStableDestination(pos);
    }
}

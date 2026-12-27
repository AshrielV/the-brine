package io.github.ashrielv.thebrine.kindle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** Finds ways for somebody who cannot jump: slabs and carpets are fine, whole blocks are not. They get down from anywhere, and through fire. */
class LowNavigation extends GroundPathNavigation {
    LowNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new WalkNodeEvaluator() {
            @Override
            protected Node findAcceptedNode(int x, int y, int z, int climb, double floor, Direction direction, BlockPathTypes from) {
                Node node = super.findAcceptedNode(x, y, z, climb, floor, direction, from);
                return node != null && this.getFloorLevel(new BlockPos(node.x, node.y, node.z)) - floor > this.mob.maxUpStep() + 0.01 ? null : node;
            }
        };
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    protected boolean hasValidPathType(BlockPathTypes type) {
        return type == BlockPathTypes.DAMAGE_FIRE || type == BlockPathTypes.DANGER_FIRE || super.hasValidPathType(type);
    }
}

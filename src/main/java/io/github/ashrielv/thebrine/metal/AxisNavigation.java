package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Finds a way through the air that only ever goes along the axes, with as few turns as possible, and keeps nothing but the turns of it. */
final class AxisNavigation extends FlyingPathNavigation {
    /** The game counts a detour as much longer than it is, so with the usual range it never finds the way over a high wall. */
    private static final int DETOUR = 64;
    private static final float EFFORT = 4;
    /** A turn is as bad as going this many blocks. */
    private static final float TURN = 1.5F;

    AxisNavigation(Mob mob, Level level) {
        super(mob, level);
        this.setCanOpenDoors(false);
        this.setCanFloat(false);
        this.setCanPassDoors(true);
        this.setMaxVisitedNodesMultiplier(EFFORT);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new FlyNodeEvaluator() {
            @Override
            public int getNeighbors(Node[] neighbors, Node node) {
                int count = 0;
                for (Direction way : Direction.values()) {
                    Node next = this.findAcceptedNode(node.x + way.getStepX(), node.y + way.getStepY(), node.z + way.getStepZ());
                    if (next != null && !next.closed) neighbors[count++] = next;
                }
                return count;
            }

            /** It does not mind the ground. The game makes others keep away from it. */
            @Override
            @Nullable
            protected Node findAcceptedNode(int x, int y, int z) {
                Node node = super.findAcceptedNode(x, y, z);
                if (node != null && node.type == PathType.WALKABLE) node.costMalus = 0;
                return node;
            }
        };
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes) {
            @Override
            protected float distance(Node from, Node to) {
                Node before = from.cameFrom;
                boolean turns = before != null && (from.x - before.x != to.x - from.x || from.y - before.y != to.y - from.y || from.z - before.z != to.z - from.z);
                return turns ? 1 + TURN : 1;
            }
        };
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        return !this.level.getBlockState(pos.below()).isAir();
    }

    @Override
    @Nullable
    protected Path createPath(Set<BlockPos> targets, int margin, boolean above, int accuracy, float range) {
        Path path = range < DETOUR ? super.createPath(targets, margin + (int) range - DETOUR, above, accuracy, DETOUR) : super.createPath(targets, margin, above, accuracy, range);
        if (path == null || path == this.path || path.getNodeCount() < 2) return path;
        List<Node> corners = new ArrayList<>();
        // It is there already, and would only go back to the middle of its block.
        for (int i = 1; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i), before = path.getNode(i - 1), next = i + 1 < path.getNodeCount() ? path.getNode(i + 1) : null;
            boolean straight = next != null && node.x - before.x == next.x - node.x && node.y - before.y == next.y - node.y && node.z - before.z == next.z - node.z;
            if (!straight) corners.add(node);
        }
        return new Path(corners, path.getTarget(), path.canReach());
    }

    @Override
    protected boolean canMoveDirectly(Vec3 from, Vec3 to) {
        return false;
    }

    /** From one turn to the next, exactly. */
    @Override
    protected void followThePath() {
        Vec3 at = this.mob.position(), off = this.path.getNextEntityPos(this.mob).subtract(at);
        if (Math.abs(off.x) < AxisControl.EXACT && Math.abs(off.y) < AxisControl.EXACT && Math.abs(off.z) < AxisControl.EXACT) this.path.advance();
        this.doStuckDetection(at);
    }
}

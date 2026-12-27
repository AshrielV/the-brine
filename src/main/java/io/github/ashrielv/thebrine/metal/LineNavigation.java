package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Finds the same way as any other Flicker, and then leaves out all the points between which it can go straight ahead. */
final class LineNavigation extends LavaNavigation {
    /** How many points of a path a line may skip at most. */
    private static final int LONGEST = 14;
    private static final double STEP = 0.25, SIDE = 0.32;

    LineNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    @Nullable
    protected Path createPath(Set<BlockPos> targets, int margin, boolean above, int accuracy, float range) {
        Path path = super.createPath(targets, margin, above, accuracy, range);
        if (path == null || path == this.path || path.getNodeCount() < 3) return path;
        List<Node> corners = new ArrayList<>();
        int at = 0, last = path.getNodeCount() - 1;
        corners.add(path.getNode(0));
        while (at < last) {
            int next = at + 1;
            while (next < last && next - at < LONGEST && isStraight(this.mob, middle(path.getNode(at)), middle(path.getNode(next + 1)))) next++;
            corners.add(path.getNode(next));
            at = next;
        }
        return new Path(corners, path.getTarget(), path.canReach());
    }

    private static Vec3 middle(Node node) {
        return new Vec3(node.x + 0.5, node.y, node.z + 0.5);
    }

    /** Forge measures from beside the middle of a block here, so that anybody this narrow would be done before the end of a line. */
    @Override
    protected void followThePath() {
        this.maxDistanceToWaypoint = 0.75F - this.mob.getBbWidth() / 2;
        Vec3 off = this.path.getNextEntityPos(this.mob).subtract(this.mob.position());
        if (Math.abs(off.x) <= this.maxDistanceToWaypoint && Math.abs(off.z) <= this.maxDistanceToWaypoint && Math.abs(off.y) < 1) this.path.advance();
        this.doStuckDetection(this.getTempMobPos());
    }

    @Override
    public boolean canCutCorner(BlockPathTypes type) {
        return false;
    }

    /** Whether it can go from here to there without a turn, and without falling off anything. */
    static boolean isStraight(Mob mob, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from).multiply(1, 0, 1);
        double length = way.length();
        if (length < 0.01) return true;
        way = way.scale(1 / length);
        Vec3 side = new Vec3(-way.z, 0, way.x).scale(SIDE);
        double y = from.y;
        for (double far = STEP; far < length + STEP; far += STEP) {
            Vec3 at = from.add(way.scale(Math.min(far, length)));
            double now = y;
            for (int i = -1; i <= 1; i++) {
                BlockPos ground = GlideControl.step(mob, BlockPos.containing(at.x + side.x * i, y + 0.1, at.z + side.z * i));
                if (ground == null) return false;
                if (i == 0) now = ground.getY();
            }
            y = now;
        }
        return Math.abs(y - to.y) < 1.1;
    }
}

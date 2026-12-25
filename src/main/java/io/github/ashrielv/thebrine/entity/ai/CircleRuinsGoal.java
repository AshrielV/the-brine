package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.ruin.GuardPost;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

/** Slowly swims around the ruins it guards, close to the sea floor. */
public class CircleRuinsGoal extends Goal {
    private static final double SPEED = 0.6;
    /** How far apart the points along the circle are, in blocks. */
    private static final double STRIDE = 5;
    private static final int HEIGHT_ABOVE_FLOOR = 2;
    /** A sea floor further above or below the ruins than this is not theirs: an island over them, or the ground below a drop. */
    private static final int REACH = 16;

    private final Brine brine;
    private boolean clockwise;
    private int restFor;

    public CircleRuinsGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.brine.isGuarding() && this.brine.isInWaterOrBubble();
    }

    @Override
    public void start() {
        this.clockwise = this.brine.getRandom().nextBoolean();
        this.restFor = 0;
    }

    @Override
    public void stop() {
        this.brine.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos heading = this.brine.getNavigation().getTargetPos();
        boolean arriving = heading != null && heading.closerToCenterThan(this.brine.position(), 2);
        if (!this.brine.getNavigation().isDone() && !arriving || --this.restFor > 0) return;
        GuardPost post = this.brine.guardPost();
        if (post == null) return;

        double angle = Math.atan2(this.brine.getZ() - post.center().getZ(), this.brine.getX() - post.center().getX());
        double step = (this.clockwise ? 1 : -1) * STRIDE / post.radius();
        for (int i = 1; i * Math.abs(step) < Mth.TWO_PI; i++) {
            BlockPos point = this.pointAt(post, angle + i * step);
            if (point != null && this.brine.getNavigation().moveTo(point.getX() + 0.5, point.getY(), point.getZ() + 0.5, SPEED)
                    && this.brine.getNavigation().getPath() != null && this.brine.getNavigation().getPath().getNodeCount() > 1) return;
        }
        this.restFor = this.adjustedTickDelay(40);
    }

    private BlockPos pointAt(GuardPost post, double angle) {
        Level level = this.brine.level();
        int x = Mth.floor(post.center().getX() + Math.cos(angle) * post.radius());
        int z = Mth.floor(post.center().getZ() + Math.sin(angle) * post.radius());
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        int floor = floorAt(level, x, post.center().getY(), z);
        for (int above = HEIGHT_ABOVE_FLOOR; above >= 0; above--) {
            BlockPos point = new BlockPos(x, floor + above, z);
            if (level.getFluidState(point).is(FluidTags.WATER) && level.getFluidState(point.above()).is(FluidTags.WATER)) return point;
        }
        return null;
    }

    /** The lowest free block over the sea floor that is closest to the height of the ruins, or that height if there is only water. */
    private static int floorAt(Level level, int x, int height, int z) {
        int highest = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        if (Math.abs(highest - height) <= REACH) return highest;
        for (int away = 0; away <= REACH; away++) {
            if (isFloor(level, x, height + away, z)) return height + away;
            if (isFloor(level, x, height - away, z)) return height - away;
        }
        return height;
    }

    private static boolean isFloor(Level level, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return level.getFluidState(pos).is(FluidTags.WATER) && level.getBlockState(pos.below()).blocksMotion();
    }
}

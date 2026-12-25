package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Goes back to the water after a chase over land. */
public class ReturnToWaterGoal extends Goal {
    private static final int OPEN_RANGE = 40, SAMPLES = 32;
    private static final int CAVE_RANGE = 14, CAVE_HEIGHT = 8;

    private final Brine brine;
    @Nullable
    private Path path;

    public ReturnToWaterGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.brine.isInWaterOrBubble() || this.brine.getRandom().nextInt(this.adjustedTickDelay(40)) != 0) return false;
        BlockPos water = this.findOpenWater();
        this.path = water == null ? null : this.brine.getNavigation().createPath(water, 0);
        if (this.path == null || !this.path.canReach()) {
            BlockPos shore = BlockPos.findClosestMatch(this.brine.blockPosition(), CAVE_RANGE, CAVE_HEIGHT, this::isShore).orElse(null);
            Path closer = shore == null ? null : this.brine.getNavigation().createPath(shore, 0);
            if (closer != null && (this.path == null || closer.canReach())) this.path = closer;
        }
        return this.path != null;
    }

    /** The closest it can find under the open sky. */
    @Nullable
    private BlockPos findOpenWater() {
        Level level = this.brine.level();
        RandomSource random = this.brine.getRandom();
        BlockPos home = this.brine.blockPosition(), best = null;
        for (int i = 0; i < SAMPLES; i++) {
            int x = home.getX() + random.nextInt(OPEN_RANGE * 2 + 1) - OPEN_RANGE, z = home.getZ() + random.nextInt(OPEN_RANGE * 2 + 1) - OPEN_RANGE;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos water = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)).below();
            if (!isDeep(level, water) || best != null && best.distSqr(home) < water.distSqr(home)) continue;
            best = water;
        }
        return best;
    }

    /** Water that it can get into from the air, as in a cave or in a flooded doorway. */
    private boolean isShore(BlockPos pos) {
        Level level = this.brine.level();
        if (!isDeep(level, pos)) return false;
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN && level.getBlockState(pos.relative(side)).isAir()) return true;
        }
        return false;
    }

    private static boolean isDeep(Level level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER) && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.brine.isInWaterOrBubble() && !this.brine.getNavigation().isDone();
    }

    @Override
    public void start() {
        this.brine.getNavigation().moveTo(this.path, 1.2);
    }
}

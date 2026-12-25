/*
 * Ported from SemiAquaticPathNavigator, DeepOneBaseEntity.PathNavigator and DeepOneMageEntity of Alex's Caves by
 * AlexModGuy, GPL-3.0. Changed in December 2026: rearranged.
 */
package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.AmphibiousNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BrineNavigation {
    private BrineNavigation() {
    }

    /** Through water, and out of it if the way leads there. */
    public static class Swimming extends WaterBoundPathNavigation {
        public Swimming(Brine brine, Level level) {
            super(brine, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new AmphibiousNodeEvaluator(false);
            return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        }

        @Override
        protected boolean canUpdatePath() {
            return true;
        }

        @Override
        protected boolean canMoveDirectly(Vec3 from, Vec3 to) {
            Vec3 middle = to.add(0, this.mob.getBbHeight() * 0.5, 0);
            return this.level.clip(new ClipContext(from, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob)).getType() == HitResult.Type.MISS;
        }

        @Override
        public boolean isStableDestination(BlockPos pos) {
            return !this.level.getBlockState(pos.below()).isAir();
        }
    }

    /** Through the air. */
    public static class Floating extends FlyingPathNavigation {
        public Floating(Brine brine, Level level) {
            super(brine, level);
            this.setCanOpenDoors(false);
            this.setCanFloat(false);
            this.setCanPassDoors(true);
            // There is a lot more air than ground to search.
            this.setMaxVisitedNodesMultiplier(3);
        }

        @Override
        public boolean isStableDestination(BlockPos pos) {
            return !this.level.getBlockState(pos.below()).isAir();
        }
    }
}

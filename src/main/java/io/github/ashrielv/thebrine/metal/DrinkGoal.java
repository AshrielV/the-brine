package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Looks for a fluid nearby, floats above it and takes it up, block by block, until there is no more room or no more fluid. */
final class DrinkGoal extends Goal {
    private static final int RANGE = 10, HEIGHT = 5, AGAIN = 40, NOTHING_THERE = 100, PATIENCE = 120;
    /** How far from its owner it goes for a drink. */
    private static final double LEASH = 12;

    private final CopperBlaze blaze;
    @Nullable
    private BlockPos source;
    private int nextSearch, nextPath, waited;

    DrinkGoal(CopperBlaze blaze) {
        this.blaze = blaze;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean isThirsty() {
        return this.blaze.getTarget() == null && !this.blaze.isStiff() && !this.blaze.loans().any() && this.blaze.tank().amount() <= Tank.FULL - Tank.BUCKET;
    }

    @Override
    public boolean canUse() {
        if (--this.nextSearch > 0 || !this.isThirsty() || !this.blaze.moves().idle()) return false;
        this.source = this.search();
        this.nextSearch = this.reducedTickDelay(this.source == null ? NOTHING_THERE : AGAIN);
        return this.source != null;
    }

    @Nullable
    private BlockPos search() {
        Bond bond = Bond.of(this.blaze);
        if (bond != null && bond.order() == Bond.Order.STAY) return null;
        Player owner = bond != null && bond.order() == Bond.Order.FOLLOW ? Bond.owner(this.blaze) : null;
        return BlockPos.findClosestMatch(this.blaze.blockPosition(), RANGE, HEIGHT, pos -> (owner == null || owner.distanceToSqr(pos.getCenter()) < LEASH * LEASH)
                && this.blaze.isWithinRestriction(pos) && this.isDrinkable(pos)).orElse(null);
    }

    /** A whole block of a fluid that it has room for, with room above to float in. */
    private boolean isDrinkable(BlockPos pos) {
        Level level = this.blaze.level();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LiquidBlock) || !state.getFluidState().isSource() || !this.blaze.tank().takes(state.getFluidState().getType())) return false;
        return level.getFluidState(pos.above()).isEmpty() && level.noCollision(this.blaze, this.blaze.getDimensions(this.blaze.getPose()).makeBoundingBox(CopperBlaze.above(pos)));
    }

    @Override
    public boolean canContinueToUse() {
        if (this.source == null || !this.isThirsty() || !this.isDrinkable(this.source)) return false;
        return this.blaze.moves().is(Move.DRINK) || this.blaze.moves().idle() && this.waited < PATIENCE;
    }

    @Override
    public void start() {
        this.nextPath = this.waited = 0;
    }

    @Override
    public void stop() {
        this.source = null;
        this.blaze.getNavigation().stop();
        if (this.blaze.moves().is(Move.DRINK)) this.blaze.moves().end();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.blaze.moves().is(Move.DRINK)) return;
        this.waited++;
        Vec3 to = CopperBlaze.above(this.source);
        double far = to.subtract(this.blaze.position()).horizontalDistance();
        this.blaze.getLookControl().setLookAt(this.source.getX() + 0.5, this.source.getY() + 1, this.source.getZ() + 0.5);
        if (far < 1.2) {
            // The last bit without a path, those end anywhere on a block.
            this.blaze.settleAbove(this.source);
            if (far < 0.12 && Math.abs(to.y - this.blaze.getY()) < 0.15) this.blaze.drink(this.source);
        } else if (--this.nextPath <= 0) {
            this.nextPath = 10;
            this.blaze.getNavigation().moveTo(to.x, this.source.getY() + 1, to.z, 1);
        }
    }
}

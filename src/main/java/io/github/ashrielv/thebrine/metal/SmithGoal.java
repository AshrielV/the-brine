package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** An invar blaze that nobody bothers makes forgelings, and Flickers of those. */
final class SmithGoal extends Goal {
    private final InvarBlaze blaze;
    private Move work = Move.NONE;

    SmithGoal(InvarBlaze blaze) {
        this.blaze = blaze;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        Move work = this.blaze.work();
        if (work == null) return false;
        this.work = work;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return this.blaze.isAtLeisure() && this.blaze.moves().is(this.work);
    }

    @Override
    public void start() {
        this.blaze.getNavigation().stop();
        this.blaze.begin(this.work);
    }

    @Override
    public void stop() {
        this.blaze.leaveWork();
        this.blaze.getNavigation().stop();
    }
}

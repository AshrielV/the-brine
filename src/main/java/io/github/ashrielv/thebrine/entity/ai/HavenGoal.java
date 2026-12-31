package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Swims to a conduit that it has found and dances there. Also keeps still while it does, or while it hangs its head. */
public class HavenGoal extends Goal {
    private final Brine brine;
    private int repathIn;

    public HavenGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.brine.haven().found() != null || this.brine.isMoved();
    }

    @Override
    public void start() {
        this.repathIn = 0;
    }

    @Override
    public void stop() {
        this.brine.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos conduit = this.brine.haven().found();
        if (conduit != null) this.brine.getLookControl().setLookAt(Vec3.atCenterOf(conduit));
        if (this.brine.isMoved()) {
            this.brine.getNavigation().stop();
            return;
        }
        if (conduit == null) return;
        if (this.brine.haven().isThere() && this.brine.getMove() == Brine.Move.NONE) {
            this.brine.getNavigation().stop();
            this.brine.haven().dance();
        } else if (--this.repathIn <= 0) {
            this.repathIn = this.adjustedTickDelay(20);
            this.brine.getNavigation().moveTo(this.brine.getNavigation().createPath(conduit, 3), 1.1);
        }
    }
}

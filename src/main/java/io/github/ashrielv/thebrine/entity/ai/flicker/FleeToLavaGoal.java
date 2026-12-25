package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Runs home when it is badly hurt. If there is no way there, it turns around and fights. */
public class FleeToLavaGoal extends Goal {
    /** Ticks without getting any closer after which it gives up. */
    private static final int PATIENCE = 80;
    private final Flicker flicker;
    private double nearest;
    private int stuckTicks, nextPath;

    public FleeToLavaGoal(Flicker flicker) {
        this.flicker = flicker;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.flicker.isFrightened() && this.flicker.isWild() && !this.flicker.isInLava() && this.flicker.getAttack() == Flicker.Attack.NONE
                && this.flicker.lava() != null;
    }

    @Override
    public void start() {
        this.nearest = Double.MAX_VALUE;
        this.stuckTicks = this.nextPath = 0;
    }

    @Override
    public void stop() {
        this.flicker.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        BlockPos lava = this.flicker.lava();
        if (lava == null) return;
        double distance = lava.getCenter().distanceTo(this.flicker.position());
        if (distance < this.nearest - 0.5) {
            this.nearest = distance;
            this.stuckTicks = 0;
        } else if (++this.stuckTicks > PATIENCE) {
            this.flicker.giveUpOnLava();
            return;
        }
        Vec3 center = lava.getCenter();
        if (--this.nextPath > 0) return;
        this.nextPath = 10;
        this.flicker.getNavigation().moveTo(center.x, lava.getY(), center.z, 1.6);
    }
}

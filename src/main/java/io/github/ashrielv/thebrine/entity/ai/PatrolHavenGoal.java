package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Swims from place to place around its conduit. */
public class PatrolHavenGoal extends Goal {
    private static final double NEAR = 5, FAR = 13, SPEED = 0.8;
    private static final int HEIGHT = 5, TRIES = 12;

    private final Brine brine;
    private int restFor;

    public PatrolHavenGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.brine.haven().isSettled() && this.brine.isInWaterOrBubble();
    }

    @Override
    public void stop() {
        this.brine.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos home = this.brine.haven().home();
        if (home == null || !this.brine.getNavigation().isDone() || --this.restFor > 0) return;
        RandomSource random = this.brine.getRandom();
        this.restFor = this.adjustedTickDelay(10 + random.nextInt(30));
        // On around it, and not to and fro.
        double from = Math.atan2(this.brine.getZ() - home.getZ() - 0.5, this.brine.getX() - home.getX() - 0.5);
        for (int i = 0; i < TRIES; i++) {
            double angle = from + 0.4 + random.nextDouble() * 1.4, away = Mth.lerp(random.nextDouble(), NEAR, FAR);
            BlockPos to = BlockPos.containing(home.getX() + 0.5 + Math.cos(angle) * away, home.getY() + random.nextInt(2 * HEIGHT + 1) - HEIGHT, home.getZ() + 0.5 + Math.sin(angle) * away);
            if (!this.brine.level().isLoaded(to) || !this.brine.level().isWaterAt(to) || !this.brine.level().isWaterAt(to.above())) continue;
            if (this.brine.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, SPEED)) return;
        }
    }
}

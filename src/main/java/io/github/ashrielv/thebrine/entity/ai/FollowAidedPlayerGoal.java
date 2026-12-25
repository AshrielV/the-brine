package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Stays close to the player it is helping whenever there is nothing to fight. */
public class FollowAidedPlayerGoal extends Goal {
    private static final double START = 6, STOP = 4;

    private final Brine brine;
    @Nullable
    private Player player;
    private int repathIn;

    public FollowAidedPlayerGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        this.player = this.brine.allegiance().player();
        return this.player != null;
    }

    @Override
    public void start() {
        this.repathIn = 0;
    }

    @Override
    public void stop() {
        this.brine.getNavigation().stop();
        this.player = null;
    }

    @Override
    public void tick() {
        if (this.player == null) return;
        this.brine.getLookControl().setLookAt(this.player, 30, 30);
        double distance = this.brine.distanceTo(this.player);
        if (distance < STOP) this.brine.getNavigation().stop();
        if (--this.repathIn > 0 || distance < START) return;
        this.repathIn = this.adjustedTickDelay(10);
        this.brine.getNavigation().moveTo(this.player, distance > 12 ? 1.5 : 1.1);
    }
}

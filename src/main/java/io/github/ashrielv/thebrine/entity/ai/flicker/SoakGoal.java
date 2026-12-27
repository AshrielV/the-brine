package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Goes home to its lava and sits in it, drifting to another spot of the pool now and then. */
public class SoakGoal extends Goal {
    private static final int DRIFT = 5;
    private final Flicker flicker;
    private int nextMove, tries;

    public SoakGoal(Flicker flicker) {
        this.flicker = flicker;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.flicker.isWild() && !this.flicker.isDoused() && this.flicker.lava() != null;
    }

    @Override
    public void start() {
        this.nextMove = this.tries = 0;
    }

    @Override
    public void stop() {
        this.flicker.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (--this.nextMove > 0) return;
        BlockPos lava = this.flicker.lava();
        if (lava == null) return;
        boolean home = this.flicker.isBathing();
        this.nextMove = this.adjustedTickDelay(home ? 120 + this.flicker.getRandom().nextInt(240) : 20);
        BlockPos to = home ? this.drift() : lava;
        if (to != null) this.flicker.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, home ? 0.5 : 1);
        if (home) this.tries = 0;
        else if (this.flicker.getNavigation().isDone() && ++this.tries > 5) this.flicker.giveUpOnLava();
    }

    @Nullable
    private BlockPos drift() {
        RandomSource random = this.flicker.getRandom();
        for (int i = 0; i < 8; i++) {
            BlockPos pos = this.flicker.blockPosition().offset(random.nextInt(DRIFT * 2 + 1) - DRIFT, 0, random.nextInt(DRIFT * 2 + 1) - DRIFT);
            if ((Object) LavaPools.surface(this.flicker.level(), pos, this.flicker::isHome) instanceof BlockPos surface) return surface;
        }
        return null;
    }
}

package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public class FightGoal extends Goal {
    private final Brine brine;

    public FightGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.brine.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void stop() {
        this.brine.combat().stop();
        this.brine.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.brine.getTarget();
        if (target != null) this.brine.combat().fight(target);
    }
}

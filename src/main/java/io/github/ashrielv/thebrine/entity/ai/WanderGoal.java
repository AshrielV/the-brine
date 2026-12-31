package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Drifts from place to place, but not toward guardians. */
public class WanderGoal extends RandomSwimmingGoal {
    private final Brine brine;

    public WanderGoal(Brine brine) {
        super(brine, 0.7, 40);
        this.brine = brine;
    }

    @Override
    public boolean canUse() {
        return !this.brine.isGuarding() && !this.brine.haven().isSettled() && this.brine.isInWaterOrBubble() && super.canUse();
    }

    @Nullable
    @Override
    protected Vec3 getPosition() {
        Vec3 pos = super.getPosition();
        return pos != null && AvoidGuardiansGoal.nearestGuardian(this.brine.level(), pos) == null ? pos : null;
    }
}

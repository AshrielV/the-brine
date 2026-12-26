package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Undead ones run from silver Flickers. Unlike the goal of the game for this, it always asks for the navigation that is in use: Drowned have two
 * of them, and riders use the one of their mount.
 */
final class ShunSilverGoal extends Goal {
    private static final double RANGE = 9, CLOSE = 7;
    private static final TargetingConditions IN_SIGHT = TargetingConditions.forCombat().range(RANGE);

    private final PathfinderMob mob;
    @Nullable
    private SilverFlicker feared;

    ShunSilverGoal(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.mob.getRandom().nextInt(reducedTickDelay(5)) != 0) return false;
        this.feared = this.mob.level().getNearestEntity(SilverFlicker.class, IN_SIGHT, this.mob, this.mob.getX(), this.mob.getY(), this.mob.getZ(), this.mob.getBoundingBox().inflate(RANGE, 3, RANGE));
        if (this.feared == null) return false;
        Vec3 refuge = DefaultRandomPos.getPosAway(this.mob, 16, 7, this.feared.position());
        return refuge != null && this.feared.distanceToSqr(refuge) > this.feared.distanceToSqr(this.mob) && this.mob.getNavigation().moveTo(refuge.x, refuge.y, refuge.z, 1);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        this.feared = null;
    }

    @Override
    public void tick() {
        if (this.feared != null) this.mob.getNavigation().setSpeedModifier(this.mob.distanceToSqr(this.feared) < CLOSE * CLOSE ? 1.25 : 1);
    }
}

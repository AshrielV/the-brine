package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Runs from one kind of creature. Like the one of the game, but it always asks for the way that the mob uses right now, as some of them swap theirs. */
class ShunGoal extends Goal {
    private static final double CLOSE = 7;

    protected final PathfinderMob mob;
    private final Class<? extends LivingEntity> kind;
    private final double range;
    private final TargetingConditions inSight;
    @Nullable
    private LivingEntity feared;

    ShunGoal(PathfinderMob mob, Class<? extends LivingEntity> kind, double range, TargetingConditions inSight) {
        this.mob = mob;
        this.kind = kind;
        this.range = range;
        this.inSight = inSight.range(range);
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.mob.getRandom().nextInt(reducedTickDelay(5)) != 0) return false;
        this.feared = this.mob.level().getNearestEntity(this.kind, this.inSight, this.mob, this.mob.getX(), this.mob.getY(), this.mob.getZ(), this.mob.getBoundingBox().inflate(this.range, this.height(), this.range));
        return this.feared != null && this.run();
    }

    /** How far up and down it looks for them. */
    protected double height() {
        return 3;
    }

    private boolean run() {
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

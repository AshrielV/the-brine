package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Keeps out of the reach of guardians as long as nobody needs help against them. */
public class AvoidGuardiansGoal extends Goal {
    /** A guardian's beam reaches 15 blocks. */
    static final double DISTANCE = 16;

    private final Brine brine;
    @Nullable
    private Path path;

    public AvoidGuardiansGoal(Brine brine) {
        this.brine = brine;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Nullable
    static Guardian nearestGuardian(Level level, Vec3 pos) {
        Guardian nearest = null;
        double best = DISTANCE * DISTANCE;
        for (Guardian guardian : level.getEntitiesOfClass(Guardian.class, AABB.ofSize(pos, DISTANCE * 2, DISTANCE * 2, DISTANCE * 2))) {
            double distance = guardian.distanceToSqr(pos);
            if (distance < best) {
                best = distance;
                nearest = guardian;
            }
        }
        return nearest;
    }

    @Override
    public boolean canUse() {
        if (this.brine.isGuarding() || this.brine.haven().isSettled() || this.brine.getRandom().nextInt(this.adjustedTickDelay(5)) != 0) return false;
        Guardian guardian = nearestGuardian(this.brine.level(), this.brine.position());
        if (guardian == null) return false;
        Vec3 away = DefaultRandomPos.getPosAway(this.brine, 16, 7, guardian.position());
        if (away == null || guardian.distanceToSqr(away) < guardian.distanceToSqr(this.brine)) return false;
        this.path = this.brine.getNavigation().createPath(away.x, away.y, away.z, 0);
        return this.path != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.brine.getNavigation().isDone();
    }

    @Override
    public void start() {
        this.brine.getNavigation().moveTo(this.path, 1.2);
    }
}

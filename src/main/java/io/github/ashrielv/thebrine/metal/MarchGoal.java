package io.github.ashrielv.thebrine.metal;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * A guard of a bronze pylon on its round. Each of them has a place in the line, and hurries or waits until it is there.
 * It goes straight from one place of the route to the next, wherever that is right now, which also works on a sub-level that moves. Only if something is in the way it looks for another one.
 */
final class MarchGoal extends Goal {
    /** How close to the route it has to be to get any further on it. */
    private static final double BESIDE = 1.3, HEIGHT = 4, AHEAD = 0.7, HURRY = 1.6;
    /** Ticks without getting anywhere until it looks for a way, and until it gives up. */
    private static final int BLOCKED = 30, LOST = 400;
    private final BoneBlaze guard;
    private double along;
    private int stuck;

    MarchGoal(BoneBlaze guard) {
        this.guard = guard;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    void start(double along) {
        this.along = along;
    }

    @Override
    public boolean canUse() {
        return this.guard.patrol() != null && this.guard.getTarget() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** Somebody may have lured it away. */
    @Override
    public void start() {
        this.stuck = 0;
        if (this.guard.patrol() != null && this.guard.level() instanceof ServerLevel level) this.along = this.guard.patrol().nearest(level, this.guard.position());
    }

    @Override
    public void stop() {
        this.guard.getNavigation().stop();
    }

    @Override
    public void tick() {
        Patrol patrol = this.guard.patrol();
        if (patrol == null || !(this.guard.level() instanceof ServerLevel level) || !patrol.commands(this.guard)) return;
        double length = patrol.route().length(), gap = Mth.positiveModulo(patrol.place(this.guard) - this.along, length);
        // Those who are a little too early wait for the others.
        if (gap > length * 0.8) gap = 0;
        Vec3 off = patrol.spot(level, this.along).subtract(this.guard.position());
        if (off.horizontalDistance() < BESIDE && Math.abs(off.y) < HEIGHT) {
            this.stuck = 0;
            this.guard.getNavigation().stop();
            this.along = Mth.positiveModulo(this.along + Math.min(gap, Patrol.PACE * (gap > 1 ? HURRY : 1)), length);
        } else if (++this.stuck > LOST) {
            // Another one takes its place.
            Raised.crumble(this.guard);
            return;
        }
        Vec3 to = patrol.spot(level, this.along + Math.min(gap, AHEAD));
        // Paths of the game do not know anything about sub-levels.
        if (this.stuck < BLOCKED || patrol.isAboard(level)) this.guard.getMoveControl().setWantedPosition(to.x, to.y, to.z, gap > 1 ? HURRY : 1);
        else if (this.stuck % 20 == BLOCKED % 20) this.guard.getNavigation().moveTo(to.x, to.y, to.z, HURRY);
        if (to.subtract(this.guard.position()).horizontalDistance() > 0.3) this.guard.getLookControl().setLookAt(to.x, this.guard.getEyeY(), to.z);
    }
}

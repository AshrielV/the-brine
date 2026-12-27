package io.github.ashrielv.thebrine.pet;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Keeps a pet at its post. It still defends itself, and goes back afterwards. */
public class StayGoal extends Goal {
    private static final double CLOSE_ENOUGH = 1.5;
    private final Mob mob;
    private int nextPath;

    public StayGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        Bond bond = Bond.of(this.mob);
        return bond != null && bond.order() == Bond.Order.STAY && this.mob.getTarget() == null;
    }

    @Override
    public void start() {
        this.mob.getNavigation().stop();
        this.nextPath = 0;
    }

    @Override
    public void tick() {
        Vec3 post = Vec3.atBottomCenterOf(Bond.of(this.mob).post());
        if (post.subtract(this.mob.position()).horizontalDistance() < CLOSE_ENOUGH) this.mob.getNavigation().stop();
        else if (--this.nextPath <= 0) {
            this.nextPath = this.adjustedTickDelay(20);
            this.mob.getNavigation().moveTo(post.x, post.y, post.z, 1);
        }
    }
}

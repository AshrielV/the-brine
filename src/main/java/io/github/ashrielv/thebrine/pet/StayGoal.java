package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.metal.MetalMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Keeps a pet at its post. Most of them still defend themselves, and go back afterwards. */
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
        return Bond.stays(this.mob) && (this.mob.getTarget() == null || this.mob instanceof MetalMob metal && metal.keepsPost());
    }

    @Override
    public void start() {
        this.mob.getNavigation().stop();
        this.nextPath = 0;
    }

    @Override
    public void tick() {
        Vec3 post = Bond.of(this.mob).post().getBottomCenter();
        if (post.subtract(this.mob.position()).horizontalDistance() < CLOSE_ENOUGH) this.mob.getNavigation().stop();
        else if (--this.nextPath <= 0) {
            this.nextPath = this.adjustedTickDelay(20);
            this.mob.getNavigation().moveTo(post.x, post.y, post.z, 1);
        }
    }
}

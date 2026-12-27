package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.phys.AABB;

/** Nobody likes to be near uranium. The uranium ones tell those around them to run, so that all others do not have to look out for them all the time. */
final class Dread extends Goal {
    /** How close somebody has to be to notice, and how far they run. */
    private static final double RANGE = 10, SAFE = 13;
    private static final int INTERVAL = 10;

    private final PathfinderMob mob;
    private Mob horror;
    private int until;

    private Dread(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    /** To be called in every tick of somebody who is that frightening. */
    static void spread(Mob horror) {
        if ((horror.tickCount + horror.getId()) % INTERVAL != 0) return;
        AABB near = horror.getBoundingBox().inflate(RANGE, RANGE / 2, RANGE);
        for (PathfinderMob mob : horror.level().getEntitiesOfClass(PathfinderMob.class, near, other -> other.distanceToSqr(horror) < RANGE * RANGE && isAfraid(other))) {
            Dread dread = mob.goalSelector.getAvailableGoals().stream().map(WrappedGoal::getGoal).filter(Dread.class::isInstance).map(Dread.class::cast).findAny().orElse(null);
            // It comes before everything else that this mob may want to do.
            if (dread == null) mob.goalSelector.addGoal(-1, dread = new Dread(mob));
            dread.horror = horror;
            dread.until = mob.tickCount + INTERVAL * 5;
        }
    }

    /** The natives of the Toxic Caves do not mind, and bosses are above that. An invar Flicker is too curious, and pets stay where they were told to. */
    static boolean isAfraid(LivingEntity entity) {
        if (entity.getType().is(Content.NOT_AFRAID_OF_RADIATION) || entity instanceof InvarFlicker || entity instanceof TamableAnimal pet && pet.isOrderedToSit()) return false;
        Bond bond = Bond.of(entity);
        return bond == null || bond.order() != Bond.Order.STAY;
    }

    @Override
    public boolean canUse() {
        return this.horror != null && this.horror.isAlive() && this.horror.level() == this.mob.level() && this.mob.tickCount < this.until && this.mob.distanceToSqr(this.horror) < SAFE * SAFE && isAfraid(this.mob);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Footwork.flee(this.mob, this.horror.position(), this.mob.distanceToSqr(this.horror) < 36 ? 1.3 : 1.1);
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        this.horror = null;
    }
}

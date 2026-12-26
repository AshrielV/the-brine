package io.github.ashrielv.thebrine.entity.ai.flicker;

import io.github.ashrielv.thebrine.entity.FlameWave;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.entity.Flicker.Attack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Gets close enough for its flames, and stands still while it heats up. */
public class ScorchGoal extends Goal {
    private static final double WAVE_RANGE = FlameWave.RANGE - 1, FOUNTAIN_RANGE = 5, COMFORTABLE = 4.5;
    private static final float FOUNTAIN_CHANCE = 0.3F;
    private final Flicker flicker;
    private int nextPath;

    public ScorchGoal(Flicker flicker) {
        this.flicker = flicker;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.flicker.getTarget();
        return target != null && target.isAlive() && this.flicker.canAttack(target);
    }

    @Override
    public void stop() {
        this.flicker.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.flicker.getTarget();
        if (target == null) return;
        this.flicker.getLookControl().setLookAt(target, 20, 40);
        if (this.flicker.getAttack() != Attack.NONE) {
            this.flicker.getNavigation().stop();
            return;
        }
        double distance = this.flicker.distanceTo(target);
        boolean sees = this.flicker.getSensing().hasLineOfSight(target);
        if (sees && distance < WAVE_RANGE && this.flicker.canStartAttack()) {
            boolean surrounded = this.flicker.level().getEntitiesOfClass(LivingEntity.class, this.flicker.getBoundingBox().inflate(4),
                    entity -> entity == target || entity.getLastHurtMob() == this.flicker).size() > 1;
            boolean fountain = distance < FOUNTAIN_RANGE && (surrounded || this.flicker.getRandom().nextFloat() < FOUNTAIN_CHANCE);
            this.flicker.startAttack(fountain ? Attack.FOUNTAIN : Attack.WAVE);
            return;
        }
        // While it licks its wounds it only fights from the pool.
        boolean hiding = this.flicker.isFrightened() && this.flicker.isBathing();
        if (hiding || sees && distance < COMFORTABLE) this.flicker.getNavigation().stop();
        else if (--this.nextPath <= 0) {
            this.nextPath = 10;
            this.flicker.getNavigation().moveTo(target, 1.15);
        }
    }
}

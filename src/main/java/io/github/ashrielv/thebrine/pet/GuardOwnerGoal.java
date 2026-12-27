package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.metal.CopperMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * The manners of a bodyguard: it goes for the enemy that is closest to its owner, whoever that owner is fighting, and changes its mind as soon as
 * another one is closer. The more enemies there are, the less it strays from its owner.
 */
public class GuardOwnerGoal extends TargetGoal {
    /** How far from the owner it counts enemies. */
    private static final double WATCH = 16, WATCH_HEIGHT = 8;
    /** How far from the owner an enemy may be for it to go there: with only that one around, and at least. */
    private static final double FAR = 12, NEAR = 3.5;
    /** How much each further enemy keeps it back. */
    private static final double CAUTION = 0.4;
    private static final int RECONSIDER = 5;
    /** Ticks for which a player who has hurt its owner is an enemy. */
    private static final int GRUDGE = 200;

    private int nextLook;

    public GuardOwnerGoal(Mob mob) {
        super(mob, false);
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    /** Going after whoever hurt it is for those that have nobody to guard. */
    public static Goal revenge(PathfinderMob mob) {
        return new HurtByTargetGoal(mob) {
            @Override
            public boolean canUse() {
                return !isGuarding(mob) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isGuarding(mob) && super.canContinueToUse();
            }
        };
    }

    private static boolean isGuarding(Mob mob) {
        Bond bond = Bond.of(mob);
        // Those of copper may have somebody of bronze to look after.
        return bond != null && bond.order() != Bond.Order.STAY && Bond.owner(mob) != null && !(mob instanceof CopperMob copper && copper.duty().isBusy());
    }

    @Override
    public boolean canUse() {
        if (--this.nextLook > 0) return false;
        this.nextLook = this.reducedTickDelay(RECONSIDER);
        this.targetMob = this.pick();
        return this.targetMob != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (--this.nextLook > 0) return isGuarding(this.mob) && this.targetMob != null && this.targetMob.isAlive();
        this.nextLook = this.reducedTickDelay(RECONSIDER);
        LivingEntity next = this.pick();
        if (next == null) return false;
        if (next != this.mob.getTarget()) this.mob.setTarget(next);
        this.targetMob = next;
        return true;
    }

    @Override
    public void start() {
        this.mob.setTarget(this.targetMob);
        super.start();
    }

    /** The enemy that is closest to the owner, if it is close enough to do something about it. */
    @Nullable
    private LivingEntity pick() {
        Player owner = Bond.owner(this.mob);
        if (owner == null || !owner.isAlive() || !isGuarding(this.mob)) return null;
        List<LivingEntity> enemies = this.mob.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(WATCH, WATCH_HEIGHT, WATCH), other -> this.isEnemy(owner, other));
        double leash = Math.max(NEAR, FAR / (1 + CAUTION * (enemies.size() - 1)));
        return enemies.stream().filter(enemy -> enemy.distanceTo(owner) - enemy.getBbWidth() / 2 <= leash)
                .sorted(Comparator.comparingDouble(owner::distanceToSqr))
                .filter(enemy -> this.mob.getSensing().hasLineOfSight(enemy) || owner.hasLineOfSight(enemy)).findFirst().orElse(null);
    }

    private boolean isEnemy(Player owner, LivingEntity other) {
        if (other == this.mob || !other.isAlive() || other.isInvulnerable() || !this.mob.canAttack(other) || Bond.protects(this.mob, other)) return false;
        if (other instanceof Player) return hasHurt(other, owner) || hasHurt(other, this.mob);
        if (!(other instanceof Mob mob)) return false;
        if (mob.getTarget() == owner || mob.getTarget() == this.mob) return true;
        // The pets of others and those who mind their own business are none of its.
        return other instanceof Enemy && !(other instanceof NeutralMob) && Bond.of(other) == null;
    }

    private static boolean hasHurt(LivingEntity enemy, LivingEntity friend) {
        return friend.getLastHurtByMob() == enemy && friend.tickCount - friend.getLastHurtByMobTimestamp() < GRUDGE;
    }
}

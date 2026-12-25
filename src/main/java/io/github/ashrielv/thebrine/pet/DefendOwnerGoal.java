package io.github.ashrielv.thebrine.pet;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Goes after whoever hurts its owner, and whoever its owner hurts. */
public class DefendOwnerGoal extends TargetGoal {
    @Nullable
    private LivingEntity enemy;
    private int attackedAt, attackAt;

    public DefendOwnerGoal(Mob mob) {
        super(mob, false);
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        Bond bond = Bond.of(this.mob);
        Player owner = Bond.owner(this.mob);
        if (owner == null || bond.order() == Bond.Order.STAY) return false;
        this.enemy = null;
        if (owner.getLastHurtByMobTimestamp() != this.attackedAt) this.enemy = this.pick(owner.getLastHurtByMob());
        if (this.enemy == null && owner.getLastHurtMobTimestamp() != this.attackAt) this.enemy = this.pick(owner.getLastHurtMob());
        return this.enemy != null;
    }

    @Nullable
    private LivingEntity pick(@Nullable LivingEntity enemy) {
        return this.canAttack(enemy, TargetingConditions.DEFAULT) && !(enemy instanceof ArmorStand) && !Bond.protects(this.mob, enemy) ? enemy : null;
    }

    @Override
    public void start() {
        Player owner = Bond.owner(this.mob);
        if (owner != null) {
            this.attackedAt = owner.getLastHurtByMobTimestamp();
            this.attackAt = owner.getLastHurtMobTimestamp();
        }
        this.mob.setTarget(this.enemy);
        super.start();
    }
}

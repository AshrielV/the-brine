package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** The fire charge of an ordinary blaze in a pylon. It is the one of the game in every way, only that it passes by those whom the blaze must not hurt. Clients, and worlds that have been saved, know it as that. */
final class PylonCharge extends SmallFireball {
    /** How fast they begin, and how much of that is left after each tick. */
    private static final double PUSH = 0.1, KEPT = 0.95;

    PylonCharge(Blaze owner, Vec3 from, Vec3 direction) {
        super(owner.level(), owner, direction);
        Bond.lend(owner, this);
        this.setPos(from);
    }

    /** Ticks that one of them needs for so many blocks. */
    static double flight(double distance) {
        double speed = PUSH;
        int ticks = 0;
        while (distance > 0 && ticks < 200) {
            distance -= speed;
            speed = (speed + PUSH) * KEPT;
            ticks++;
        }
        return ticks;
    }

    @Override
    public void tick() {
        // The game gets lost if there is a sub-level behind whoever it is about to hit.
        if (SubLevels.isLoaded() && !this.level().isClientSide) {
            HitResult hit = SubLevels.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit instanceof EntityHitResult && !EventHooks.onProjectileImpact(this, hit)) this.hitTargetOrDeflectSelf(hit);
            if (this.isRemoved()) return;
        }
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }
}

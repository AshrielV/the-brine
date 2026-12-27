package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A Flicker or blaze that throws its rods and gets them back, see {@link Rods}. */
public interface TinMob extends MetalMob, RodHome {
    /** Ticks until it gets up again after all its rods are back. */
    int RISE = 14;
    /** How far from its owner or its post it runs at most. */
    double LEASH = 6;

    Rods rods();

    /** What the bell of a bronze blaze does to it. */
    Trance trance();

    @Override
    default boolean rejoin(TinRod rod) {
        return this.rods().rejoin(rod);
    }

    @Override
    default void lose(TinRod rod) {
        this.rods().lose(rod);
    }

    @Override
    default void arrive(int rod, Vec3 at, Quaternionf turn) {
        this.rods().arrive(rod, at, turn);
    }

    /** Knocked to pieces, and waiting for them. */
    default boolean isApart() {
        return this.moves().is(Move.SCATTER);
    }

    @Override
    default boolean isTooBusyToFight() {
        return this.isApart() || this.trance().isOn();
    }

    /** It stays in pieces, whether there is still somebody to fight or not. */
    @Override
    default void standDown() {
        if (!this.isTooBusyToFight()) this.moves().end();
    }

    /** Runs away, but not from its owner or its post: it hides behind those. */
    static <T extends PathfinderMob & TinMob> void escape(T mob, LivingEntity enemy, double speed) {
        Bond bond = Bond.of(mob);
        Player owner = Bond.owner(mob);
        if (bond == null || bond.order() == Bond.Order.FOLLOW && (owner == null || !owner.isAlive())) {
            Footwork.flee(mob, enemy.position(), speed);
            return;
        }
        Vec3 refuge = bond.order() == Bond.Order.FOLLOW ? owner.position() : bond.post().getBottomCenter();
        if (mob.tickCount % 5 != 0) return;
        Vec3 behind = refuge.subtract(enemy.position()).multiply(1, 0, 1).normalize().scale(LEASH / 2);
        Vec3 to = refuge.add(behind.yRot((mob.getRandom().nextFloat() - 0.5F) * 1.6F));
        // If there is a wall behind them, right next to them is just as good.
        if (!mob.getNavigation().moveTo(to.x, to.y, to.z, speed)) mob.getNavigation().moveTo(refuge.x, refuge.y, refuge.z, speed);
    }
}

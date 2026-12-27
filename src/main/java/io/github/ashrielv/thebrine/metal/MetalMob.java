package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A Flicker or blaze that burns with the fire of a metal. */
public interface MetalMob {
    Metal metal();

    Moves moves();

    /** Runs every tick while it has a target it may attack. */
    void fight(LivingEntity target, double distance, boolean sees);

    /** There is nobody left to fight. */
    default void standDown() {
        this.moves().end();
    }

    /** Whether there are more important things than fighting. */
    default boolean isTooBusyToFight() {
        return false;
    }

    /** Whether it does not leave the place where it was told to stay, no matter who attacks it. */
    default boolean keepsPost() {
        return false;
    }

    /** Moves in this direction without turning away from the target. */
    void glide(Vec3 direction, double speed);

    /** How far its rods have turned. Only clients keep count. */
    float getSpin(float partialTick);

    /** From 1 just after it hit someone or got hit in a special way, down to 0. Only clients keep count. */
    float jolt(float partialTick);

    /** How well it can be seen, from 0 to 1. */
    default float presence(float partialTick) {
        return 1;
    }
}

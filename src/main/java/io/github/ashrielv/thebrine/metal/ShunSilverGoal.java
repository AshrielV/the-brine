package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;

/** Undead ones run from silver Flickers. Drowned have two ways to get about, and riders use the one of their mount. */
final class ShunSilverGoal extends ShunGoal {
    ShunSilverGoal(PathfinderMob mob) {
        super(mob, SilverFlicker.class, 9, TargetingConditions.forCombat());
    }
}

package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.phys.Vec3;

/** Somebody around whom forgelings can circle in a fight. */
interface Lifter {
    /** Where the one with this number belongs. */
    Vec3 orbit(int slot);
}

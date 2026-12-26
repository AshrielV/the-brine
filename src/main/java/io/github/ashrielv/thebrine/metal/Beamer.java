package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.phys.Vec3;

/** Someone with a beam of light. */
public interface Beamer {
    /** How strong the beam is right now, from 0 for none to 1. */
    float beamPower(float partialTick);

    /** Where it ends, seen from the feet of the mob. */
    Vec3 beamEnd(float partialTick);
}

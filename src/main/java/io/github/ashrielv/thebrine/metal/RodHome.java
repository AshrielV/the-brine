package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Somebody to whom a tin rod goes back after it has been thrown. */
public interface RodHome {
    /** One is back. Returns false if there is no place for it. */
    boolean rejoin(TinRod rod);

    /** This one will not come back. */
    void lose(TinRod rod);

    /** On clients: where it was when it stopped being on its own. */
    void arrive(int rod, Vec3 at, Quaternionf turn);
}

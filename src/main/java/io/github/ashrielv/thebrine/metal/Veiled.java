package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Someone who can fade from sight. */
public interface Veiled {
    /** How much their owner still sees of them. */
    float GHOST = 0.32F;

    /** How much of it this player sees, from 0 to 1. */
    float presence(float partialTick, @Nullable Player viewer);

    static float presence(Mob mob, float shown, @Nullable Player viewer) {
        Bond bond = Bond.of(mob);
        boolean own = viewer != null && (viewer.isSpectator() || bond != null && bond.owner().equals(viewer.getUUID()));
        return own ? GHOST + (1 - GHOST) * shown : shown;
    }
}

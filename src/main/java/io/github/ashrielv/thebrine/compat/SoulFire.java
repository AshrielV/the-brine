package io.github.ashrielv.thebrine.compat;

import it.crystalnest.soul_fire_d.api.FireManager;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

/** Blue fire on somebody: the real one of Soul Fire'd, which hurts more and looks like it, or the ordinary one if that mod is not there. */
public final class SoulFire {
    private static final boolean INSTALLED = ModList.get().isLoaded("soul_fire_d");

    private SoulFire() {
    }

    public static void ignite(Entity victim, int seconds) {
        if (INSTALLED) Real.ignite(victim, seconds);
        else victim.setSecondsOnFire(seconds);
    }

    /** Only loaded while that mod is there. */
    private static final class Real {
        static void ignite(Entity victim, int seconds) {
            FireManager.setOnFire(victim, seconds, FireManager.SOUL_FIRE_TYPE);
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import it.crystalnest.prometheus.api.FireManager;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

/** Blue fire on somebody: the real one of Soul Fire'd, which hurts more and looks like it, or the ordinary one if that mod is not there. */
public final class SoulFire {
    /** Since its version 6 the fires themselves come from another mod, Prometheus. */
    private static final boolean INSTALLED = ModList.get().isLoaded("soul_fire_d") && ModList.get().isLoaded("prometheus");

    private SoulFire() {
    }

    public static void ignite(Entity victim, int seconds) {
        if (INSTALLED) Prometheus.ignite(victim, seconds);
        else victim.igniteForSeconds(seconds);
    }

    /** Only loaded while that mod is there. */
    private static final class Prometheus {
        static void ignite(Entity victim, int seconds) {
            FireManager.setOnFire(victim, seconds, FireManager.SOUL_FIRE_TYPE);
        }
    }
}

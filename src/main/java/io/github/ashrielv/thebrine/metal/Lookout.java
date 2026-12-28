package io.github.ashrielv.thebrine.metal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Knows which mobs there are, for those who look very far. There is one list for all of them, up to a second old, so many of them cost hardly more than one. */
public final class Lookout {
    private static final int OLD = 20;
    private static final Map<ServerLevel, Lookout> LEVELS = new IdentityHashMap<>();

    private List<Mob> mobs = List.of();
    private long since = Long.MIN_VALUE;

    private Lookout() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
        });
    }

    static List<Mob> mobs(ServerLevel level) {
        Lookout lookout = LEVELS.computeIfAbsent(level, one -> new Lookout());
        long now = level.getGameTime();
        if (now < lookout.since || now - lookout.since >= OLD || lookout.since == Long.MIN_VALUE) {
            List<Mob> mobs = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) if (entity instanceof Mob mob && mob.isAlive()) mobs.add(mob);
            lookout.mobs = mobs;
            lookout.since = now;
        }
        return lookout.mobs;
    }
}

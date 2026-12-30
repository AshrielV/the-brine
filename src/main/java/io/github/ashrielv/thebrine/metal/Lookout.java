package io.github.ashrielv.thebrine.metal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Knows which mobs and players there are, for those who look very far. There is one list for all of them, up to a second old, so many of them cost hardly more than one. */
public final class Lookout {
    private static final int OLD = 20;
    private static final Map<ServerLevel, Lookout> LEVELS = new IdentityHashMap<>();

    private List<LivingEntity> everybody = List.of();
    private long since = Long.MIN_VALUE;

    private Lookout() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
        });
    }

    public static List<LivingEntity> everybody(ServerLevel level) {
        Lookout lookout = LEVELS.computeIfAbsent(level, one -> new Lookout());
        long now = level.getGameTime();
        if (now < lookout.since || now - lookout.since >= OLD || lookout.since == Long.MIN_VALUE) {
            List<LivingEntity> everybody = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) if (entity instanceof LivingEntity living && living.isAlive() && (living instanceof Mob || living instanceof Player)) everybody.add(living);
            lookout.everybody = everybody;
            lookout.since = now;
        }
        return lookout.everybody;
    }
}

package io.github.ashrielv.thebrine.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** The bubbles around ships, on both sides. Within them there is no water, and the air is good. */
public final class Bubbles {
    /** How much larger than the ship they are on each side. */
    private static final double MARGIN = 1;
    /** Blocks from which on it only is a box around the ship: everything in it is something that Sable has to keep in mind. */
    private static final double HUGE = 2.0E6;
    private static final Map<Level, Set<Bubble>> ALL = Collections.synchronizedMap(new WeakHashMap<>());

    private Bubbles() {
    }

    /** @param box in the space of the ship */
    public record Bubble(Level level, BlockPos core, @Nullable UUID ship, AABB box, Object region) {
        public void end() {
            Set<Bubble> all = ALL.get(this.level);
            if (all != null) all.remove(this);
            Aboard.flood(this.level, this.region);
        }

        boolean contains(Vec3 real) {
            return this.box.contains(SubLevels.inside(this.level, this.core, real));
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }

    /** A cube that is just large enough for all of this. */
    public static AABB around(AABB ship) {
        AABB room = ship.inflate(MARGIN);
        double most = Math.max(Math.max(room.getXsize(), room.getYsize()), room.getZsize());
        if (most * most * most > HUGE) return room;
        // Whole blocks, or it would not fit with the water.
        double x = Math.floor(room.minX - (most - room.getXsize()) / 2), y = Math.floor(room.minY - (most - room.getYsize()) / 2), z = Math.floor(room.minZ - (most - room.getZsize()) / 2);
        return new AABB(x, y, z, x + most, y + most, z + most);
    }

    public static Bubble begin(Level level, BlockPos core, AABB box) {
        Bubble bubble = new Bubble(level, core, Aboard.ship(level, core), box, Aboard.drain(level, box));
        ALL.computeIfAbsent(level, one -> ConcurrentHashMap.newKeySet()).add(bubble);
        return bubble;
    }

    /** Whether this place in the world is in one of them. */
    public static boolean isInside(Level level, Vec3 real) {
        for (Bubble bubble : ALL.getOrDefault(level, Set.of())) if (bubble.contains(real)) return true;
        return false;
    }

    /** Only for clients: whether there is one in the level of whoever plays. */
    public static boolean isAnyShown() {
        synchronized (ALL) {
            for (Map.Entry<Level, Set<Bubble>> all : ALL.entrySet()) if (all.getKey().isClientSide && !all.getValue().isEmpty()) return true;
        }
        return false;
    }

    /** Whether this ship has one. */
    public static boolean isAround(UUID ship) {
        synchronized (ALL) {
            for (Set<Bubble> all : ALL.values()) for (Bubble bubble : all) if (ship.equals(bubble.ship)) return true;
        }
        return false;
    }

    public static Iterable<Bubble> all(Level level) {
        return ALL.getOrDefault(level, Set.of());
    }
}

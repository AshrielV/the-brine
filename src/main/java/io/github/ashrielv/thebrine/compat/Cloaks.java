package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Hides the sub-levels of Sable from everybody who is not aboard. How that is drawn follows the Aero Cloaking Core, see licenses/aerocloakingcore.txt. */
public final class Cloaks {
    /** Whoever stands on the uppermost deck, or jumps there, is aboard as well. */
    private static final double DECK = 2.5, MARGIN = 0.5;
    /** How far around it looks for somebody who may have come through in the last tick. */
    private static final double AROUND = 8;
    /** How much of it fades in a tick when it goes and when it comes back, and for how many ticks clients believe what they have heard. */
    private static final float VANISH = 1 / 16F, APPEAR = 1 / 5F;
    private static final int BELIEVE = 3, CREW = 20;

    private Cloaks() {
    }

    private static AABB bounds(BoundingBox3dc box) {
        return new AABB(box.minX() - MARGIN, box.minY() - MARGIN, box.minZ() - MARGIN, box.maxX() + MARGIN, box.maxY() + DECK, box.maxZ() + MARGIN);
    }

    private static boolean isIn(Iterable<AABB> boxes, Vec3 at) {
        for (AABB box : boxes) if (box.contains(at)) return true;
        return false;
    }

    /** On servers: the sub-level that a pylon is on, whatever is attached to that, and everybody aboard. */
    public static final class Watch {
        private List<UUID> ships = List.of();
        private Map<UUID, AABB> before = Map.of();
        private Set<Integer> aboard = Set.of();
        private int again;

        public List<UUID> ships() {
            return this.ships;
        }

        /** Every tick. Returns where somebody has just come in or gone out, if somebody has. */
        @Nullable
        public Vec3 look(ServerLevel level, BlockPos pos) {
            return SubLevels.isLoaded() ? Sable.look(this, level, pos) : null;
        }

        public void forget() {
            this.ships = List.of();
            this.before = Map.of();
            this.aboard = Set.of();
            this.again = 0;
        }
    }

    // Clients

    private static final class Shade {
        /** From 0, which is as usual, to 1, which is not to be seen at all. */
        private float now, before;
        private int believed;
        private List<UUID> group = List.of();
        private volatile AABB box = new AABB(0, 0, 0, 0, 0, 0);
    }

    private static final Map<UUID, Shade> SHADES = new ConcurrentHashMap<>();
    @Nullable
    private static Level where;

    /** Every tick for each pylon that hides them. */
    public static void hide(List<UUID> ships) {
        for (UUID ship : ships) {
            Shade shade = SHADES.computeIfAbsent(ship, one -> new Shade());
            shade.believed = BELIEVE;
            shade.group = ships;
        }
    }

    /** Every tick. */
    public static void tick(@Nullable Level level, @Nullable Entity viewer) {
        if (level != where) SHADES.clear();
        where = level;
        if (level == null || viewer == null || SHADES.isEmpty()) return;
        for (Map.Entry<UUID, Shade> one : SHADES.entrySet()) {
            AABB box = Sable.box(level, one.getKey());
            if (box == null) SHADES.remove(one.getKey());
            else one.getValue().box = box;
        }
        Vec3 eyes = viewer.getBoundingBox().getCenter();
        SHADES.values().removeIf(shade -> {
            boolean aboard = shade.box.contains(eyes);
            for (UUID other : shade.group) aboard |= SHADES.containsKey(other) && SHADES.get(other).box.contains(eyes);
            boolean hidden = shade.believed > 0 && !aboard;
            if (shade.believed > 0) shade.believed--;
            shade.before = shade.now;
            shade.now = Mth.clamp(shade.now + (hidden ? VANISH : -APPEAR), 0, 1);
            return shade.believed <= 0 && shade.now <= 0 && shade.before <= 0;
        });
    }

    public static boolean isIdle() {
        return SHADES.isEmpty();
    }

    /** How much of a sub-level is gone for whoever plays here, from 0 to 1. */
    public static float strength(UUID ship, float partialTick) {
        Shade shade = SHADES.get(ship);
        return shade == null ? 0 : Mth.lerp(partialTick, shade.before, shade.now);
    }

    /** The same for somebody who is on one. */
    public static float strength(Entity entity, float partialTick) {
        return strength(entity.level(), entity.getBoundingBox().getCenter(), partialTick);
    }

    /** The same for a place, no matter whether that is where the blocks of the sub-level are or where everybody sees them. */
    public static float strength(Level level, Vec3 at, float partialTick) {
        if (SHADES.isEmpty()) return 0;
        UUID on = Sable.on(level, BlockPos.containing(at));
        if (on != null) return strength(on, partialTick);
        float most = 0;
        for (Shade shade : SHADES.values()) if (shade.box.contains(at)) most = Math.max(most, Mth.lerp(partialTick, shade.before, shade.now));
        return most;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        @Nullable
        static UUID on(Level level, BlockPos pos) {
            SubLevelAccess ship = SableCompanion.INSTANCE.getContaining(level, pos);
            return ship == null ? null : ship.getUniqueId();
        }

        @Nullable
        static AABB box(Level level, UUID id) {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            SubLevel ship = container == null ? null : container.getSubLevel(id);
            return ship == null || ship.isRemoved() ? null : bounds(ship.boundingBox());
        }

        @Nullable
        static Vec3 look(Watch watch, ServerLevel level, BlockPos pos) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof SubLevel home) || home.isRemoved()) {
                watch.forget();
                return null;
            }
            if (watch.ships.isEmpty() || --watch.again <= 0) {
                watch.again = CREW;
                Set<UUID> ships = new HashSet<>(Set.of(home.getUniqueId()));
                for (SubLevel ship : SubLevelHelper.getConnectedChain(home)) if (!ship.isRemoved()) ships.add(ship.getUniqueId());
                if (!ships.equals(Set.copyOf(watch.ships))) {
                    watch.ships = List.copyOf(ships);
                    // Nobody comes or goes because of that.
                    watch.before = Map.of();
                }
            }
            Map<UUID, AABB> now = new HashMap<>();
            for (UUID ship : watch.ships) {
                AABB box = box(level, ship);
                if (box != null) now.put(ship, box);
            }
            Map<UUID, AABB> before = watch.before.isEmpty() ? now : watch.before;
            boolean fresh = watch.before.isEmpty();
            Set<Integer> aboard = new HashSet<>(), seen = new HashSet<>();
            List<Entity> near = new ArrayList<>();
            for (AABB box : now.values()) near.addAll(level.getEntities((Entity) null, box.inflate(AROUND), one -> !one.isSpectator()));
            Vec3 crossed = null;
            for (Entity one : near) {
                if (!seen.add(one.getId())) continue;
                // What belongs to the blocks of a sub-level goes wherever that goes.
                if (on(level, one.blockPosition()) != null) {
                    if (watch.aboard.contains(one.getId())) aboard.add(one.getId());
                    continue;
                }
                Vec3 at = one.getBoundingBox().getCenter(), from = at.add(one.xo - one.getX(), one.yo - one.getY(), one.zo - one.getZ());
                boolean in = isIn(now.values(), at), was = watch.aboard.contains(one.getId()) || isIn(before.values(), from);
                if (in) aboard.add(one.getId());
                if (fresh || in == was && (in || at.distanceToSqr(from) < 1 || now.values().stream().noneMatch(box -> box.clip(from, at).isPresent()))) continue;
                if (on(level, BlockPos.containing(from)) == null) crossed = at;
            }
            if (!fresh) for (int id : watch.aboard) {
                // Too fast to be anywhere near by now. Those that are gone for good have not gone out.
                Entity one = seen.contains(id) ? null : level.getEntity(id);
                if (one != null && !one.isRemoved() && !one.isSpectator() && on(level, one.blockPosition()) == null) crossed = one.position();
            }
            watch.aboard = aboard;
            watch.before = now;
            return crossed;
        }
    }
}

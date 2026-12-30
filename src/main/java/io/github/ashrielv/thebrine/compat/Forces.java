package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Remembers what this mod pushes the sub-levels of Sable with, for whoever wants to see that: the contraption diagram of Create Aeronautics draws an arrow for each of them.
 * Sable only knows about forces that somebody notes in every step of its physics, of which there are several in a tick. All of ours push once in a tick.
 */
public final class Forces {
    private Forces() {
    }

    public static void listen(IEventBus bus) {
        if (SubLevels.isLoaded()) Sable.listen(bus);
    }

    /** Only ever loaded together with the mod. */
    static final class Sable {
        private static final double TICK = 0.05;
        private static final ResourceLocation THRUST = ResourceLocation.fromNamespaceAndPath("sable", "propulsion"), MAGNETIC = ResourceLocation.fromNamespaceAndPath("sable", "magnetic_force");
        private static final Map<ServerSubLevel, Log> LOGS = new WeakHashMap<>();

        /** What has pushed one of them in the last tick in which anything did. */
        private static final class Log {
            private final List<Push> pushes = new ArrayList<>();
            private long time;
        }

        /** @param force in pN. Like the place, it is as the blocks see it. */
        private record Push(ResourceLocation kind, Vector3dc at, Vector3dc force) {
        }

        static void listen(IEventBus bus) {
            bus.addListener(ForgeSablePrePhysicsTickEvent.class, event -> note(event.getPhysicsSystem().getLevel(), event.getTimeStep()));
        }

        /**
         * Something blows, pushes or drags it.
         *
         * @param at      where, as the blocks see it
         * @param impulse how hard in this tick, as the blocks see it as well, in pN for a second
         */
        static void thrust(ServerSubLevel ship, Vector3dc at, Vector3dc impulse) {
            add(ship, THRUST, at, impulse);
        }

        /** The same for something magnetic. */
        static void magnetic(ServerSubLevel ship, Vector3dc at, Vector3dc impulse) {
            add(ship, MAGNETIC, at, impulse);
        }

        private static void add(ServerSubLevel ship, ResourceLocation kind, Vector3dc at, Vector3dc impulse) {
            long now = ship.getLevel().getGameTime();
            Log log = LOGS.computeIfAbsent(ship, one -> new Log());
            if (log.time != now) log.pushes.clear();
            log.time = now;
            log.pushes.add(new Push(kind, aboard(ship, at), new Vector3d(impulse).div(TICK)));
        }

        /** The diagram leaves out whatever begins outside of the ship, and a nozzle may well be the end of that. So it begins in the middle of the outermost block then. */
        private static Vector3d aboard(ServerSubLevel ship, Vector3dc at) {
            BoundingBox3ic box = ship.getPlot().getBoundingBox();
            return new Vector3d(aboard(at.x(), box.minX(), box.maxX()), aboard(at.y(), box.minY(), box.maxY()), aboard(at.z(), box.minZ(), box.maxZ()));
        }

        private static double aboard(double at, int first, int last) {
            return first > last ? at : Math.clamp(at, first + 0.5, last + 0.5);
        }

        /** The physics of a tick may come before the blocks, and then what those did in the last one still counts. */
        private static void note(ServerLevel level, double step) {
            LOGS.forEach((ship, log) -> {
                if (ship.getLevel() != level || ship.isRemoved() || !ship.isTrackingIndividualQueuedForces() || level.getGameTime() - log.time > 1) return;
                for (Push push : log.pushes) {
                    ForceGroup group = ForceGroups.REGISTRY.get(push.kind);
                    if (group != null) ship.getOrCreateQueuedForceGroup(group).recordPointForce(push.at, new Vector3d(push.force).mul(step));
                }
            });
        }
    }
}

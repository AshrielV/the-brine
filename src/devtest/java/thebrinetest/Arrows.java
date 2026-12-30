package thebrinetest;

import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** What the contraption diagram of Create Aeronautics draws. That reads the same at the same moment, after a step of the physics. Refers to Sable, so it must not be loaded before a test needs it. */
final class Arrows {
    private static final Map<ServerSubLevel, List<Arrow>> SEEN = new WeakHashMap<>();
    private static boolean listens;

    private Arrows() {
    }

    /**
     * @param at    where it begins, as the blocks see it
     * @param force in pN, as the world sees it
     */
    record Arrow(String kind, Vec3 at, Vec3 force) {
    }

    /** Has to be called some ticks before anybody asks for its arrows. */
    static void watch(ServerSubLevel ship) {
        if (!listens) NeoForge.EVENT_BUS.addListener(ForgeSablePostPhysicsTickEvent.class, event -> SEEN.replaceAll((one, old) -> one.getLevel() == event.getPhysicsSystem().getLevel() && !one.isRemoved() ? look(one, event.getTimeStep()) : old));
        listens = true;
        ship.enableIndividualQueuedForcesTracking(true);
        SEEN.putIfAbsent(ship, List.of());
    }

    private static List<Arrow> look(ServerSubLevel ship, double step) {
        List<Arrow> arrows = new ArrayList<>();
        if (ship.getQueuedForceGroups() != null) ship.getQueuedForceGroups().forEach((group, forces) -> {
            for (QueuedForceGroup.PointForce one : forces.getRecordedPointForces()) {
                Vector3d force = ship.logicalPose().transformNormal(new Vector3d(one.force())).div(step);
                arrows.add(new Arrow(ForceGroups.REGISTRY.getKey(group).getPath(), new Vec3(one.point().x(), one.point().y(), one.point().z()), new Vec3(force.x, force.y, force.z)));
            }
        });
        return arrows;
    }

    static List<Arrow> of(ServerSubLevel ship) {
        return SEEN.getOrDefault(ship, List.of());
    }

    /** There is just this one, about here and about as strong. */
    static void expect(Sea sea, String what, ServerSubLevel ship, String kind, Vec3 at, Vec3 force, double tolerance) {
        List<Arrow> arrows = of(ship);
        DevTest.LOG.info("ARROWS of {}: {}, wanted {} at {}", what, arrows, force, at);
        sea.helper.assertTrue(arrows.size() == 1 && arrows.get(0).kind.equals(kind), what + " has the arrows " + arrows);
        sea.helper.assertTrue(arrows.get(0).at.distanceTo(at) < 0.05, what + " begins at " + arrows.get(0).at + " instead of " + at);
        sea.helper.assertTrue(arrows.get(0).force.distanceTo(force) < force.length() * tolerance, what + " is " + arrows.get(0).force + " instead of " + force);
    }

    /** The force that keeps it in the air. */
    static Vec3 weight(ServerSubLevel ship) {
        Vector3d gravity = DimensionPhysicsData.getGravity(ship.getLevel(), ship.logicalPose().position()).mul(-ship.getMassTracker().getMass(), new Vector3d());
        return new Vec3(gravity.x, gravity.y, gravity.z);
    }
}

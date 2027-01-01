package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Who is fixed to whom. Sable itself only knows that of the blocks that tell it, and not of rivets and the like, which are nothing but a joint between two sub-levels. */
public final class Joints {
    private record Joint(WeakReference<ServerSubLevel> other, PhysicsConstraintHandle handle) {
        boolean holds() {
            ServerSubLevel other = this.other.get();
            return other != null && !other.isRemoved() && this.handle.isValid();
        }
    }

    private static final Map<ServerSubLevel, List<Joint>> ALL = new WeakHashMap<>();

    private Joints() {
    }

    /** Somebody has just made this one. Those that hold something to the world do not count. */
    public static synchronized void add(Object one, Object other, PhysicsConstraintHandle handle) {
        if (handle == null || !(one instanceof ServerSubLevel first) || !(other instanceof ServerSubLevel second)) return;
        add(first, second, handle);
        add(second, first, handle);
    }

    private static void add(ServerSubLevel one, ServerSubLevel other, PhysicsConstraintHandle handle) {
        List<Joint> joints = ALL.computeIfAbsent(one, ship -> new ArrayList<>());
        // Some are made anew all the time.
        joints.removeIf(joint -> !joint.holds());
        joints.add(new Joint(new WeakReference<>(other), handle));
    }

    /** All that hang directly on this one. */
    static synchronized List<ServerSubLevel> of(ServerSubLevel ship) {
        List<Joint> joints = ALL.get(ship);
        if (joints == null || ship.isRemoved()) return List.of();
        joints.removeIf(joint -> !joint.holds());
        return joints.stream().map(joint -> joint.other.get()).distinct().toList();
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Something heavy that whirls on a sub-level of Sable keeps it from tilting. It does not bring it back, and it can turn around the axis of the whirl as it likes. */
public final class Gyro {
    private static final double TICK = 0.05;
    /** No more than this part of the tilt goes away in a tick, or several of them would shake a small ship to pieces. */
    private static final double MOST = 0.25;

    private Gyro() {
    }

    /**
     * Every tick.
     *
     * @param axis what it whirls around, as the blocks see it
     * @param strength how hard it holds against that: the torque for each radian per second
     */
    public static void steady(ServerLevel level, BlockPos pos, Vec3 axis, double strength) {
        if (strength > 0 && SubLevels.isLoaded()) Sable.steady(level, pos, axis, strength);
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        static void steady(ServerLevel level, BlockPos pos, Vec3 axis, double strength) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return;
            Vector3d tilt = ship.logicalPose().transformNormalInverse(handle.getAngularVelocity(new Vector3d())), around = new Vector3d(axis.x, axis.y, axis.z);
            tilt.sub(around.mul(tilt.dot(around)));
            double speed = tilt.length();
            // One that lies still may go to sleep.
            if (speed < 0.002) return;
            tilt.div(speed);
            double inertia = 1 / tilt.dot(mass.getInverseInertiaTensor().transform(tilt, new Vector3d())), hold = strength * TICK;
            if (!(inertia > 0) || Double.isInfinite(inertia)) return;
            handle.applyAngularImpulse(tilt.mul(-speed * inertia * Math.min(hold / (inertia + hold), MOST)));
        }
    }
}

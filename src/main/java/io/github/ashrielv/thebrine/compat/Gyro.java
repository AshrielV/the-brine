package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/** Something heavy that whirls on a sub-level of Sable keeps it from tilting, and turns it until the axis of the whirl points where it should. It can turn around that axis as it likes. */
public final class Gyro {
    private static final double TICK = 0.05;
    /** No more than this part of the tilt goes away in a tick, or several of them would shake a small ship to pieces. */
    private static final double MOST = 0.25;
    /** How fast it brings the ship back, in radians per second: for each radian that is left, and at most. */
    private static final double RETURN = 1.5, FASTEST = 1.2;
    /** Less than this is as good as straight. */
    private static final double STRAIGHT = 0.004;

    private Gyro() {
    }

    /**
     * Where the axis should point in the world: up if it does so on the ship, down if it does that, and if it points to a side, to any side, but neither up nor down.
     *
     * @param axis what it whirls around, as the blocks see it
     * @param now  where that points in the world
     * @return null if there is no telling
     */
    @Nullable
    private static Vec3 goal(Vec3 axis, Vec3 now) {
        if (Math.abs(axis.y) > 0.5) return new Vec3(0, Math.signum(axis.y), 0);
        Vec3 flat = now.multiply(1, 0, 1);
        return flat.lengthSqr() < 1.0E-4 ? null : flat.normalize();
    }

    /** On clients: where the axis wants to be in this frame, as the blocks see it, or the axis itself if it is there. */
    public static Vec3 wish(Level level, BlockPos pos, Vec3 axis, float partialTick) {
        if (!SubLevels.isOn(level, pos)) return axis;
        Vec3 here = Vec3.atCenterOf(pos), now = SubLevels.outsideShown(level, pos, here.add(axis), partialTick).subtract(SubLevels.outsideShown(level, pos, here, partialTick));
        Vec3 goal = goal(axis, now.normalize());
        if (goal == null) return axis;
        Vec3 there = SubLevels.outsideShown(level, pos, here, partialTick);
        return SubLevels.insideShown(level, pos, there.add(goal), partialTick).subtract(here).normalize();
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
        /** How the ship should turn right now, as the blocks see it. */
        private static Vector3d back(ServerSubLevel ship, Vec3 axis) {
            Vec3 now = ship.logicalPose().transformNormal(axis).normalize(), goal = goal(axis, now);
            if (goal == null) return new Vector3d();
            Vec3 there = ship.logicalPose().transformNormalInverse(goal).normalize(), around = axis.cross(there);
            double angle = Math.atan2(around.length(), axis.dot(there));
            // Upside down, every way is as good as the others.
            if (around.lengthSqr() < 1.0E-6) around = angle < 1 ? Vec3.ZERO : Math.abs(axis.x) > 0.5 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
            around = around.normalize().scale(Math.min(angle * RETURN, FASTEST));
            return new Vector3d(around.x, around.y, around.z);
        }

        static void steady(ServerLevel level, BlockPos pos, Vec3 axis, double strength) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return;
            Vector3d tilt = ship.logicalPose().transformNormalInverse(handle.getAngularVelocity(new Vector3d())), around = new Vector3d(axis.x, axis.y, axis.z);
            tilt.sub(new Vector3d(around).mul(tilt.dot(around)));
            Vector3d back = back(ship, axis);
            // One that lies still may go to sleep.
            if (tilt.length() < 0.002 && back.length() < STRAIGHT * RETURN) return;
            tilt.sub(back);
            double speed = tilt.length();
            if (speed < 1.0E-5) return;
            tilt.div(speed);
            double inertia = 1 / tilt.dot(mass.getInverseInertiaTensor().transform(tilt, new Vector3d())), hold = strength * TICK;
            if (!(inertia > 0) || Double.isInfinite(inertia)) return;
            handle.applyAngularImpulse(tilt.mul(-speed * inertia * Math.min(hold / (inertia + hold), MOST)));
        }
    }
}

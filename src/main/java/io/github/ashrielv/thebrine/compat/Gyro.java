package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
    /** Closer than this to where the face should point, the rods no longer care which way the last bit is. */
    private static final double THERE = 0.05;

    private Gyro() {
    }

    /** On clients: where the axis wants to be in this frame, as the blocks see it, or the axis itself if it is there. That is where it was when the ship was put together. */
    public static Vec3 wish(Level level, BlockPos pos, Vec3 axis, float partialTick) {
        if (!SubLevels.isOn(level, pos)) return axis;
        Vec3 here = Vec3.atCenterOf(pos), there = SubLevels.outsideShown(level, pos, here, partialTick);
        return SubLevels.insideShown(level, pos, there.add(axis), partialTick).subtract(here).normalize();
    }

    /**
     * Every tick. Keeps the axis of the pylon where it was when the ship was put together. The blocks of a ship never turn, so that is what they say.
     *
     * @param toward   where its face should point in the world, which takes a turn around that axis, or null if that does not matter
     * @param last     which way it has turned the ship before, for when both are just as far
     * @param strength how hard it holds against tilting: the torque for each radian per second. It turns the ship twice as hard.
     * @return which way it turns the ship around its axis: 1 like a right hand whose thumb points along that, -1 the other way round, or 0 if it does not have to
     */
    public static int steady(ServerLevel level, BlockPos pos, Mount mount, @Nullable Direction toward, int last, double strength) {
        return strength > 0 && SubLevels.isLoaded() ? Sable.steady(level, pos, mount, toward, last, strength) : 0;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        private static Vec3 vector(Direction way) {
            return Vec3.atLowerCornerOf(way.getNormal());
        }

        /** How the ship should turn right now so that the axis gets back, as the blocks see it. */
        private static Vector3d back(ServerSubLevel ship, Vec3 axis) {
            Vec3 there = ship.logicalPose().transformNormalInverse(axis).normalize(), around = axis.cross(there);
            double angle = Math.atan2(around.length(), axis.dot(there));
            // Upside down, every way is as good as the others.
            if (around.lengthSqr() < 1.0E-6) around = angle < 1 ? Vec3.ZERO : Math.abs(axis.x) > 0.5 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
            around = around.normalize().scale(Math.min(angle * RETURN, FASTEST));
            return new Vector3d(around.x, around.y, around.z);
        }

        static int steady(ServerLevel level, BlockPos pos, Mount mount, @Nullable Direction toward, int last, double strength) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return 0;
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return 0;
            Vec3 axis = vector(mount.top());
            Vector3d spin = ship.logicalPose().transformNormalInverse(handle.getAngularVelocity(new Vector3d())), around = new Vector3d(axis.x, axis.y, axis.z);
            double turn = spin.dot(around);
            Vector3d tilt = new Vector3d(spin).sub(new Vector3d(around).mul(turn)), back = back(ship, axis);
            // One that lies still may go to sleep.
            if (tilt.length() >= 0.002 || back.length() >= STRAIGHT * RETURN) push(mass, handle, tilt.sub(back), strength);
            if (toward == null) return 0;
            Vec3 face = vector(mount.face()), wish = ship.logicalPose().transformNormalInverse(vector(toward));
            wish = wish.subtract(axis.scale(wish.dot(axis)));
            // It points along the axis at the moment, and no turn around that could help.
            if (wish.length() < 0.1) return 0;
            double angle = Math.atan2(axis.dot(face.cross(wish)), face.dot(wish));
            if (Math.abs(angle) > Math.PI - 0.1) angle = Math.abs(angle) * last;
            if (Math.abs(turn) >= 0.002 || Math.abs(angle) >= STRAIGHT) push(mass, handle, around.mul(turn - Math.clamp(angle * RETURN, -FASTEST, FASTEST)), strength * 2);
            return Math.abs(angle) < THERE ? 0 : angle > 0 ? 1 : -1;
        }

        /** Takes some of this movement away from the ship. */
        private static void push(MassData mass, RigidBodyHandle handle, Vector3d movement, double strength) {
            double speed = movement.length();
            if (speed < 1.0E-5) return;
            movement.div(speed);
            double inertia = 1 / movement.dot(mass.getInverseInertiaTensor().transform(movement, new Vector3d())), hold = strength * TICK;
            if (!(inertia > 0) || Double.isInfinite(inertia)) return;
            handle.applyAngularImpulse(movement.mul(-speed * inertia * Math.min(hold / (inertia + hold), MOST)));
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Pushes the sub-levels of Sable around. A block weighs 1 kpg there, and with 1 pN that gets 1 m/s faster every second. */
public final class Thrust {
    /** The length of a tick in seconds. */
    private static final double TICK = 0.05;

    private Thrust() {
    }

    /**
     * Once. Does nothing if this block is not on a sub-level.
     *
     * @param at      where it is pushed, as the blocks see it
     * @param impulse how hard and which way, as the blocks see it as well, in pN for a second
     */
    public static void strike(ServerLevel level, BlockPos pos, Vec3 at, Vec3 impulse) {
        if (SubLevels.isLoaded()) Sable.strike(level, pos, at, impulse, true);
    }

    /** Every tick. The force is in pN. */
    public static void push(ServerLevel level, BlockPos pos, Vec3 at, Vec3 force) {
        strike(level, pos, at, force.scale(TICK));
    }

    /**
     * Every tick, for something that moves air. The faster it goes that way already, the less that helps.
     *
     * @param flow how fast that air is, in blocks per second
     */
    public static void blow(ServerLevel level, BlockPos pos, Vec3 at, Vec3 force, double flow) {
        if (SubLevels.isLoaded()) push(level, pos, at, force.scale(Sable.grip(level, pos, force, flow)));
    }

    /** Every tick. Pulls it down there as something would that is this heavy, in kpg. */
    public static void weigh(ServerLevel level, BlockPos pos, Vec3 at, double mass) {
        if (SubLevels.isLoaded()) Sable.weigh(level, pos, at, mass);
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        /** @param shown whether that is something that gives thrust */
        static void strike(ServerLevel level, BlockPos pos, Vec3 at, Vec3 impulse, boolean shown) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) return;
            Vector3d where = new Vector3d(at.x, at.y, at.z), much = new Vector3d(impulse.x, impulse.y, impulse.z);
            handle.applyImpulseAtPoint(where, much);
            if (shown) Forces.Sable.thrust(ship, where, much);
        }

        static double grip(ServerLevel level, BlockPos pos, Vec3 force, double flow) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return 0;
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid() || flow <= 0) return 0;
            Vector3d way = ship.logicalPose().transformNormal(new Vector3d(force.x, force.y, force.z)).normalize();
            return Math.clamp((flow - handle.getLinearVelocity(new Vector3d()).dot(way)) / flow, 0, 1);
        }

        static void weigh(ServerLevel level, BlockPos pos, Vec3 at, double mass) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship)) return;
            Vector3d down = ship.logicalPose().transformNormalInverse(DimensionPhysicsData.getGravity(level)).mul(mass * TICK);
            strike(level, pos, at, new Vec3(down.x, down.y, down.z), false);
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** Keeps a sub-level of Sable just where it is in front of something, no matter how that moves and turns, without weighing that down. */
public final class Hold {
    private static final double TICK = 0.05;
    /** How much of the way that is left it goes in one tick, and how fast at most, on top of how fast the other one moves: in blocks and in radians per second. */
    private static final double SHARE = 0.4, FASTEST = 10, FASTEST_TURN = 2;

    /** What it holds, by a place on that, and how that is turned as the other one sees it. */
    private final Pull.Spot spot;
    private final Quaterniondc turn;
    @Nullable
    private Vec3 speed;
    /** How much faster it gets every second, in blocks per second, on average. */
    private double haste;

    private Hold(Pull.Spot spot, Quaterniondc turn) {
        this.spot = spot;
        this.turn = turn;
    }

    /** Null if this place is not on a sub-level, or on the same one as the block that wants to hold it. */
    @Nullable
    public static Hold take(ServerLevel level, BlockPos holder, Pull.Spot spot) {
        return SubLevels.isLoaded() ? Sable.take(level, holder, spot) : null;
    }

    public Pull.Spot spot() {
        return this.spot;
    }

    /** From 0, if it always moves at the same pace. */
    public double haste() {
        return this.haste;
    }

    /**
     * Every tick.
     *
     * @param goal where the place on it that it is held by should really be
     * @return false if it is gone
     */
    public boolean steer(ServerLevel level, BlockPos holder, Vec3 goal) {
        Vec3 now = Sable.steer(level, holder, this.spot, this.turn, goal);
        if (now == null) return false;
        if (this.speed != null) this.haste += (now.distanceTo(this.speed) / TICK - this.haste) * 0.1;
        this.speed = now;
        return true;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        @Nullable
        private static ServerSubLevel at(ServerLevel level, BlockPos block) {
            return SableCompanion.INSTANCE.getContaining(level, block) instanceof ServerSubLevel ship && !ship.isRemoved() ? ship : null;
        }

        private static Quaterniond turned(@Nullable ServerSubLevel ship) {
            return ship == null ? new Quaterniond() : new Quaterniond(ship.logicalPose().orientation());
        }

        @Nullable
        static Hold take(ServerLevel level, BlockPos holder, Pull.Spot spot) {
            ServerSubLevel ship = at(level, spot.block()), home = at(level, holder);
            return ship == null || ship == home ? null : new Hold(spot, turned(home).conjugate().mul(turned(ship)));
        }

        /** Returns how fast it has to be from now on, or null if it is gone. */
        @Nullable
        static Vec3 steer(ServerLevel level, BlockPos holder, Pull.Spot spot, Quaterniondc turn, Vec3 goal) {
            ServerSubLevel ship = at(level, spot.block()), home = at(level, holder);
            if (ship == null) return null;
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return null;
            Quaterniond wish = turned(home).mul(turn), left = new Quaterniond(wish).mul(turned(ship).conjugate()).normalize();
            if (left.w < 0) left.set(-left.x, -left.y, -left.z, -left.w);
            Vector3d spin = new Vector3d(left.x, left.y, left.z);
            double angle = 2 * Math.atan2(spin.length(), left.w);
            if (angle > 1.0E-5) spin.normalize(Math.min(angle * SHARE / TICK, FASTEST_TURN));
            // It is steered by its middle, which is somewhere else than the place that it is held by.
            Vector3d heart = ship.logicalPose().transformPosition(new Vector3d(mass.getCenterOfMass())), arm = wish.transform(new Vector3d(mass.getCenterOfMass()).sub(spot.at().x, spot.at().y, spot.at().z));
            Vector3d speed = new Vector3d(goal.x, goal.y, goal.z).add(arm).sub(heart).mul(SHARE / TICK);
            if (speed.length() > FASTEST) speed.normalize(FASTEST);
            MassData homeMass = home == null ? null : home.getMassTracker();
            RigidBodyHandle homeHandle = home == null ? null : RigidBodyHandle.of(home);
            if (homeMass != null && !homeMass.isInvalid() && homeHandle != null && homeHandle.isValid()) {
                // Whatever the other one does, it does as well.
                Vector3d around = homeHandle.getAngularVelocity(new Vector3d()), from = home.logicalPose().transformPosition(new Vector3d(homeMass.getCenterOfMass()));
                speed.add(homeHandle.getLinearVelocity(new Vector3d())).add(new Vector3d(around).cross(new Vector3d(heart).sub(from)));
                spin.add(around);
            }
            Vec3 pace = new Vec3(speed.x, speed.y, speed.z);
            // It falls again until the next tick, first too slowly and then too fast.
            speed.sub(DimensionPhysicsData.getGravity(level).mul(TICK / 2, new Vector3d()));
            handle.addLinearAndAngularVelocity(speed.sub(handle.getLinearVelocity(new Vector3d())), spin.sub(handle.getAngularVelocity(new Vector3d())));
            return pace;
        }
    }
}

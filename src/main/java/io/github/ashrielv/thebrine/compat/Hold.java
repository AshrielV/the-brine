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
import org.joml.Vector3dc;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Keeps a sub-level of Sable just where it is in front of something, no matter how that moves and turns, without weighing that down. Or the other way round, if there is only the ground in front of that: then it is the holder that stays where it is to the ground. */
public final class Hold {
    private static final double TICK = 0.05;
    /** How much of the way that is left it goes in one tick, and how fast at most, on top of how fast the other one moves: in blocks and in radians per second. */
    private static final double SHARE = 0.4, FASTEST = 10, FASTEST_TURN = 2;

    /** What it holds, by a place on that, and how that is turned as the other one sees it. */
    private final Pull.Spot spot;
    private final Quaterniondc turn;
    /** Whether it holds on to the world, and moves everything that the holder is on instead. */
    private final boolean grounded;
    @Nullable
    private Vec3 speed;
    /** How much faster it gets every second, in blocks per second, on average. */
    private double haste;

    private Hold(Pull.Spot spot, Quaterniondc turn, boolean grounded) {
        this.spot = spot;
        this.turn = turn;
        this.grounded = grounded;
    }

    /** Null if this place is on the same sub-level as the block that wants to hold it, or if neither of them is on one that could move. */
    @Nullable
    public static Hold take(ServerLevel level, BlockPos holder, Pull.Spot spot) {
        return SubLevels.isLoaded() ? Sable.take(level, holder, spot) : null;
    }

    public boolean isGrounded() {
        return this.grounded;
    }

    /** What all of that weighs that it moves, in kpg. */
    public double mass(ServerLevel level, BlockPos holder) {
        return Leap.mass(level, this.grounded ? holder : this.spot.block());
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
     * @param holder what holds it, and where the beam comes out of that
     * @param goal   where the place on it that it is held by should really be
     * @return false if it is gone
     */
    public boolean steer(ServerLevel level, Pull.Spot holder, Vec3 goal) {
        Vec3 now = this.grounded ? Sable.lever(level, holder, this.spot, this.turn, goal) : Sable.steer(level, holder.block(), this.spot, this.turn, goal);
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
            if (ship == home) return null;
            if (ship != null) return new Hold(spot, turned(home).conjugate().mul(turned(ship)), false);
            // The hull keeps its heading, and not a turret on that, which may go on turning.
            ServerSubLevel hull = heaviest(Leap.Sable.fleet(level, List.of(holder)));
            return hull == null ? null : new Hold(spot, turned(hull), true);
        }

        @Nullable
        private static ServerSubLevel heaviest(Collection<ServerSubLevel> fleet) {
            ServerSubLevel best = null;
            double most = 0;
            for (ServerSubLevel ship : fleet) {
                MassData mass = ship.getMassTracker();
                if (mass == null || mass.isInvalid() || mass.getMass() <= most) continue;
                most = mass.getMass();
                best = ship;
            }
            return best;
        }

        /** Moves everything that the holder is on as if it was one piece, so whatever is mounted there can still turn. Returns how fast that has to be from now on, or null if it can not move, or if there is nothing to hold on to. */
        @Nullable
        static Vec3 lever(ServerLevel level, Pull.Spot holder, Pull.Spot spot, Quaterniondc turn, Vec3 goal) {
            Set<ServerSubLevel> fleet = Leap.Sable.fleet(level, List.of(holder.block()));
            ServerSubLevel hull = heaviest(fleet), home = at(level, holder.block());
            RigidBodyHandle handle = hull == null ? null : RigidBodyHandle.of(hull);
            if (handle == null || !handle.isValid() || !level.isLoaded(spot.block()) || level.getBlockState(spot.block()).isAir()) return null;
            Vector3d heart = hull.logicalPose().transformPosition(new Vector3d(hull.getMassTracker().getCenterOfMass()));
            Vector3d spin = spin(turned(hull), turn);
            // It turns around its own middle, so where that has to be depends on where the place in front of the nozzle is then.
            Quaterniond left = new Quaterniond(turn).mul(turned(hull).conjugate()).normalize();
            Vector3d arm = left.transform(new Vector3d(goal.x, goal.y, goal.z).sub(heart));
            Vector3d speed = new Vector3d(spot.at().x, spot.at().y, spot.at().z).sub(arm).sub(heart).mul(SHARE / TICK);
            if (speed.length() > FASTEST) speed.normalize(FASTEST);
            Vec3 pace = new Vec3(speed.x, speed.y, speed.z);
            speed.sub(DimensionPhysicsData.getGravity(level).mul(TICK / 2, new Vector3d())).sub(handle.getLinearVelocity(new Vector3d()));
            spin.sub(handle.getAngularVelocity(new Vector3d()));
            for (ServerSubLevel ship : fleet) {
                MassData mass = ship.getMassTracker();
                RigidBodyHandle one = RigidBodyHandle.of(ship);
                if (mass == null || mass.isInvalid() || one == null || !one.isValid()) continue;
                Vector3d from = ship.logicalPose().transformPosition(new Vector3d(mass.getCenterOfMass())).sub(heart);
                Vector3d gain = new Vector3d(spin).cross(from).add(speed);
                one.addLinearAndAngularVelocity(gain, new Vector3d(spin));
                note(ship, mass, ship == home ? vector(holder.at()) : mass.getCenterOfMass(), gain);
            }
            return pace;
        }

        private static Vector3d vector(Vec3 of) {
            return new Vector3d(of.x, of.y, of.z);
        }

        /** @param gain how much faster it gets by that, as the world sees it */
        private static void note(ServerSubLevel ship, MassData mass, Vector3dc at, Vector3d gain) {
            Forces.Sable.thrust(ship, at, ship.logicalPose().transformNormalInverse(new Vector3d(gain).mul(mass.getMass())));
        }

        /** How fast it has to turn to get from the one to the other, in radians per second. */
        private static Vector3d spin(Quaterniondc now, Quaterniondc wish) {
            Quaterniond left = new Quaterniond(wish).mul(new Quaterniond(now).conjugate()).normalize();
            if (left.w < 0) left.set(-left.x, -left.y, -left.z, -left.w);
            Vector3d spin = new Vector3d(left.x, left.y, left.z);
            double angle = 2 * Math.atan2(spin.length(), left.w);
            return angle > 1.0E-5 ? spin.normalize(Math.min(angle * SHARE / TICK, FASTEST_TURN)) : spin;
        }

        /** Returns how fast it has to be from now on, or null if it is gone. */
        @Nullable
        static Vec3 steer(ServerLevel level, BlockPos holder, Pull.Spot spot, Quaterniondc turn, Vec3 goal) {
            ServerSubLevel ship = at(level, spot.block()), home = at(level, holder);
            if (ship == null) return null;
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return null;
            Quaterniond wish = turned(home).mul(turn);
            Vector3d spin = spin(turned(ship), wish);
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
            note(ship, mass, vector(spot.at()), speed.sub(handle.getLinearVelocity(new Vector3d())));
            handle.addLinearAndAngularVelocity(speed, spin.sub(handle.getAngularVelocity(new Vector3d())));
            return pace;
        }
    }
}

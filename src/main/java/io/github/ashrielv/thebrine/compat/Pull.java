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

/** Forces between two things of which each may be a sub-level of Sable, or the world, which does not give way. */
public final class Pull {
    private static final double TICK = 0.05;
    /** How much of what is missing they get back in one tick. There may be several of these forces at the same time. */
    private static final double SHARE = 0.35;

    private Pull() {
    }

    /**
     * A place on one of them.
     *
     * @param block a block of it
     * @param at    the place, as the blocks there see it
     */
    public record Spot(BlockPos block, Vec3 at) {
        public Vec3 real(Level level) {
            return SubLevels.outside(level, this.block, this.at);
        }
    }

    /** Whether these two blocks always stay where they are to each other. */
    public static boolean isOne(Level level, BlockPos one, BlockPos other) {
        return !SubLevels.isLoaded() || Sable.isOne(level, one, other);
    }

    /**
     * Every tick. Pushes both of them until one moves away from the other as fast as it should.
     *
     * @param way   in which direction the first one gets pushed. The other one goes the opposite way.
     * @param speed how fast, in blocks per second. If this is negative, the first one comes closer.
     * @param most  the largest force for that, in pN
     * @return the force, which is negative if it pulls
     */
    public static double hold(ServerLevel level, Spot one, Spot other, Vec3 way, double speed, double most) {
        return SubLevels.isLoaded() && most > 0 ? Sable.hold(level, one, other, way, speed, most) : 0;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        private record Body(ServerSubLevel ship, MassData mass, RigidBodyHandle handle) {
            /** Null for the world, and for one that is about to go away. */
            @Nullable
            static Body of(ServerLevel level, BlockPos block) {
                if (!(SableCompanion.INSTANCE.getContaining(level, block) instanceof ServerSubLevel ship) || ship.isRemoved()) return null;
                MassData mass = ship.getMassTracker();
                RigidBodyHandle handle = RigidBodyHandle.of(ship);
                return mass == null || mass.isInvalid() || handle == null || !handle.isValid() ? null : new Body(ship, mass, handle);
            }

            Vector3d turn(Vec3 way) {
                return this.ship.logicalPose().transformNormalInverse(new Vector3d(way.x, way.y, way.z));
            }

            /** How easily this place on it gives way. */
            double ease(Vec3 at, Vec3 way) {
                return this.mass.getInverseNormalMass(new Vector3d(at.x, at.y, at.z), this.turn(way));
            }

            /** How fast this place on it moves that way, in blocks per second. */
            double speed(Vec3 at, Vec3 way) {
                Vector3d arm = this.ship.logicalPose().transformNormal(new Vector3d(at.x, at.y, at.z).sub(this.mass.getCenterOfMass()));
                return this.handle.getAngularVelocity(new Vector3d()).cross(arm).add(this.handle.getLinearVelocity(new Vector3d())).dot(way.x, way.y, way.z);
            }

            void push(Vec3 at, Vec3 impulse) {
                this.handle.applyImpulseAtPoint(new Vector3d(at.x, at.y, at.z), this.turn(impulse));
            }
        }

        static boolean isOne(Level level, BlockPos one, BlockPos other) {
            return SableCompanion.INSTANCE.getContaining(level, one) == SableCompanion.INSTANCE.getContaining(level, other);
        }

        static double hold(ServerLevel level, Spot one, Spot other, Vec3 way, double speed, double most) {
            if (isOne(level, one.block, other.block)) return 0;
            Body first = Body.of(level, one.block), second = Body.of(level, other.block);
            double ease = (first == null ? 0 : first.ease(one.at, way)) + (second == null ? 0 : second.ease(other.at, way));
            if (!(ease > 0) || Double.isInfinite(ease)) return 0;
            double now = (first == null ? 0 : first.speed(one.at, way)) - (second == null ? 0 : second.speed(other.at, way));
            double impulse = Math.clamp((speed - now) * SHARE / ease, -most * TICK, most * TICK);
            // One that lies still may go to sleep.
            if (Math.abs(impulse * ease) > 1.0E-4) {
                if (first != null) first.push(one.at, way.scale(impulse));
                if (second != null) second.push(other.at, way.scale(-impulse));
            }
            return impulse / TICK;
        }
    }
}

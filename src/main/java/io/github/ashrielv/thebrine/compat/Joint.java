package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.List;

/**
 * A stiff arm between two things of which each may be a sub-level of Sable, or the world, which does not give way.
 * All that it holds is worked out at once: whatever hangs on the end of it would turn as soon as that is lifted, and the arm keeps it from doing that.
 */
public final class Joint {
    private static final double TICK = 0.05;
    /** How much of what is missing it gets back in one tick, for moving and for turning. */
    private static final double SHARE = 0.35, TURN_SHARE = 0.6;

    private Joint() {
    }

    /** It moves the first one away from the second one, in blocks per second, or turns it like that, in radians per second around this axis. All of that is as the world sees it. */
    public record Drive(Vec3 way, double speed) {
    }

    /**
     * Every tick.
     *
     * @param tip    where the arm holds the first one
     * @param base   where it sticks to the second one
     * @param force  the largest one for each of the pushes, in pN
     * @param torque the largest one for all of the turns together, in pN times blocks
     * @return for each of the pushes, and then for each of the turns, which share of that it needs. It is negative if that goes the other way.
     */
    public static double[] hold(ServerLevel level, Pull.Spot tip, Pull.Spot base, List<Drive> pushes, List<Drive> turns, double force, double torque) {
        return SubLevels.isLoaded() && force > 0 && torque > 0 && !Pull.isOne(level, tip.block(), base.block()) ? Sable.hold(level, tip, base, pushes, turns, force, torque) : new double[pushes.size() + turns.size()];
    }

    /**
     * How the first one has to turn so that these two directions on it are the same as two others, as an axis that is as long as the angle.
     *
     * @param one   two directions at a right angle, and the same two as they should be
     * @param rails how many of them matter: with only the first one it may still turn around that, and with none of them it only must not twist around the third axis
     */
    public static Vec3 astray(Vec3 one, Vec3 other, Vec3 oneWish, Vec3 otherWish, int rails) {
        Quaterniond turn = rails == 1 ? new Quaterniond().rotationTo(vector(one), vector(oneWish)) : new Quaterniond().setFromNormalized(frame(oneWish, otherWish).mul(frame(one, other).transpose())).normalize();
        if (turn.w < 0) turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
        if (rails == 0) {
            Vec3 third = one.cross(other), half = third.add(oneWish.cross(otherWish));
            // It is upside down, so that nobody can tell how far it is twisted.
            if (half.length() < 0.2) return Vec3.ZERO;
            double twist = 2 * Math.atan2(turn.x * third.x + turn.y * third.y + turn.z * third.z, turn.w);
            return half.normalize().scale(twist > Math.PI ? twist - 2 * Math.PI : twist < -Math.PI ? twist + 2 * Math.PI : twist);
        }
        double sine = Math.sqrt(turn.x * turn.x + turn.y * turn.y + turn.z * turn.z);
        return sine < 1.0E-7 ? Vec3.ZERO : new Vec3(turn.x, turn.y, turn.z).scale(2 * Math.atan2(sine, turn.w) / sine);
    }

    private static Matrix3d frame(Vec3 one, Vec3 other) {
        return new Matrix3d(vector(one), vector(other), vector(one.cross(other)));
    }

    private static Vector3d vector(Vec3 of) {
        return new Vector3d(of.x, of.y, of.z);
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        /** One of the two, with everything as the world sees it. */
        private record Body(ServerSubLevel ship, Pull.Spot held, RigidBodyHandle handle, double mass, Matrix3d inverse, Vector3d arm, int sign) {
            /** Null for the world, and for one that is about to go away. */
            @Nullable
            static Body of(ServerLevel level, Pull.Spot held, Vec3 tip, int sign) {
                if (!(SableCompanion.INSTANCE.getContaining(level, held.block()) instanceof ServerSubLevel ship) || ship.isRemoved()) return null;
                MassData mass = ship.getMassTracker();
                RigidBodyHandle handle = RigidBodyHandle.of(ship);
                if (mass == null || mass.isInvalid() || handle == null || !handle.isValid()) return null;
                Matrix3d turn = new Matrix3d().set(ship.logicalPose().orientation());
                Matrix3d inverse = new Matrix3d(turn).mul(mass.getInverseInertiaTensor()).mul(new Matrix3d(turn).transpose());
                return new Body(ship, held, handle, mass.getMass(), inverse, vector(tip).sub(ship.logicalPose().transformPosition(new Vector3d(mass.getCenterOfMass()))), sign);
            }

            /** What a push or a turn along this way does to it. */
            Vector3d turn(Vector3d way, boolean push) {
                return push ? new Vector3d(this.arm).cross(way) : new Vector3d(way);
            }
        }

        static double[] hold(ServerLevel level, Pull.Spot tip, Pull.Spot base, List<Drive> pushes, List<Drive> turns, double force, double torque) {
            int first = pushes.size(), all = first + turns.size();
            double[] needs = new double[all];
            Vec3 at = tip.real(level);
            Body[] bodies = Arrays.stream(new Body[]{Body.of(level, tip, at, 1), Body.of(level, base, at, -1)}).filter(body -> body != null).toArray(Body[]::new);
            if (bodies.length == 0) return needs;
            Vector3d[] ways = new Vector3d[all];
            double[] missing = new double[all];
            double[][] ease = new double[all][all];
            for (int i = 0; i < all; i++) {
                Drive drive = i < first ? pushes.get(i) : turns.get(i - first);
                ways[i] = vector(drive.way());
                missing[i] = drive.speed();
            }
            for (Body body : bodies) {
                Vector3d speed = body.handle.getLinearVelocity(new Vector3d()), spin = body.handle.getAngularVelocity(new Vector3d());
                Vector3d[] around = new Vector3d[all];
                for (int i = 0; i < all; i++) {
                    around[i] = body.turn(ways[i], i < first);
                    missing[i] -= body.sign * ((i < first ? speed.dot(ways[i]) : 0) + spin.dot(around[i]));
                }
                for (int i = 0; i < all; i++) {
                    Vector3d spun = body.inverse.transform(around[i], new Vector3d());
                    for (int j = 0; j < all; j++) ease[i][j] += spun.dot(around[j]) + (i < first && j < first ? ways[i].dot(ways[j]) / body.mass : 0);
                }
            }
            for (int i = 0; i < all; i++) {
                missing[i] *= i < first ? SHARE : TURN_SHARE;
                // Two of them may want nearly the same.
                ease[i][i] *= 1.0001;
            }
            double[] impulses = new double[all];
            boolean[] fixed = new boolean[all];
            // Whatever is not strong enough gives all that it has, and the others have to do with that.
            for (int round = 0; round <= first; round++) {
                if (!solve(ease, missing, impulses, fixed)) return needs;
                int weakest = -1;
                for (int i = 0; i < first; i++) if (!fixed[i] && Math.abs(impulses[i]) > force * TICK && (weakest < 0 || Math.abs(impulses[i]) > Math.abs(impulses[weakest]))) weakest = i;
                if (weakest < 0) break;
                fixed[weakest] = true;
                impulses[weakest] = Math.copySign(force * TICK, impulses[weakest]);
            }
            double twist = 0, most = 0;
            for (int i = first; i < all; i++) twist += impulses[i] * impulses[i];
            double left = Math.min(1, torque * TICK / Math.max(Math.sqrt(twist), 1.0E-9));
            for (int i = 0; i < all; i++) {
                if (i >= first) impulses[i] *= left;
                needs[i] = impulses[i] / TICK / (i < first ? force : torque);
                most = Math.max(most, Math.abs(impulses[i] * ease[i][i]));
            }
            // One that lies still may go to sleep.
            if (most > 1.0E-4) for (Body body : bodies) {
                Vector3d push = new Vector3d(), turn = new Vector3d();
                for (int i = 0; i < all; i++) {
                    if (i < first) push.fma(impulses[i] * body.sign, ways[i]);
                    turn.fma(impulses[i] * body.sign, body.turn(ways[i], i < first));
                }
                body.handle.addLinearAndAngularVelocity(new Vector3d(push).div(body.mass), body.inverse.transform(turn));
                Forces.Sable.magnetic(body.ship, vector(body.held.at()), body.ship.logicalPose().transformNormalInverse(push));
            }
            return needs;
        }

        /** Finds the impulses that together do what is missing, next to those that are fixed already. Returns false if there are none. */
        private static boolean solve(double[][] ease, double[] missing, double[] impulses, boolean[] fixed) {
            int[] open = java.util.stream.IntStream.range(0, missing.length).filter(i -> !fixed[i]).toArray();
            int size = open.length;
            double[][] rows = new double[size][size + 1];
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) rows[i][j] = ease[open[i]][open[j]];
                rows[i][size] = missing[open[i]];
                for (int j = 0; j < missing.length; j++) if (fixed[j]) rows[i][size] -= ease[open[i]][j] * impulses[j];
            }
            for (int i = 0; i < size; i++) {
                int best = i;
                for (int j = i + 1; j < size; j++) if (Math.abs(rows[j][i]) > Math.abs(rows[best][i])) best = j;
                double[] row = rows[best];
                rows[best] = rows[i];
                rows[i] = row;
                if (!(Math.abs(row[i]) > 1.0E-12) || Double.isInfinite(row[i])) return false;
                for (int j = i + 1; j < size; j++) {
                    double times = rows[j][i] / row[i];
                    for (int k = i; k <= size; k++) rows[j][k] -= times * row[k];
                }
            }
            for (int i = size - 1; i >= 0; i--) {
                double value = rows[i][size];
                for (int j = i + 1; j < size; j++) value -= rows[i][j] * impulses[open[j]];
                impulses[open[i]] = value / rows[i][i];
            }
            return true;
        }
    }
}

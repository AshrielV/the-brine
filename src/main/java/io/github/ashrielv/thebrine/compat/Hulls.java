package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Cube;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lets the sub-levels of Sable bounce off the walls of force around a pylon. Those that weigh more than a wall can take break it. */
public final class Hulls {
    /** How much of its speed something keeps, and how fast it is at least afterwards, in blocks per second: next to nothing, and as heavy as the strongest wall can take. */
    private static final double BOUNCE = 0.5, HARD_BOUNCE = 0.9, LEAST = 1.2, HARD_LEAST = 3;
    /** It also slips sideways, by this part of that speed and that much more. */
    private static final double SLIP = 0.2, LEAST_SLIP = 0.4;
    /** How far apart the places are at which it looks for blocks, and for how many ticks it looks ahead. */
    private static final double STEP = 0.5, TICK = 0.05;

    /** Those that were in the place of a wall when that sprang up. Nothing happens to them until they are out of there. */
    private final Map<Direction, Set<UUID>> passing = new EnumMap<>(Direction.class);
    private final Set<Direction> fresh = EnumSet.noneOf(Direction.class);

    /** This wall has just sprung up. */
    public void letPass(Direction side) {
        this.fresh.add(side);
    }

    /** Every tick for a pylon that is not on a sub-level itself. */
    public void meet(ServerLevel level, Bastion bastion) {
        if (SubLevels.isLoaded()) Sable.meet(this, level, bastion);
        this.fresh.clear();
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        static void meet(Hulls hulls, ServerLevel level, Bastion bastion) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return;
            Cube cube = bastion.cube();
            Vec3 middle = cube.middle();
            double half = cube.half() + 3;
            List<ServerSubLevel> near = new ArrayList<>();
            for (SubLevel one : container.queryIntersecting(new BoundingBox3d(middle.x - half, middle.y - half, middle.z - half, middle.x + half, middle.y + half, middle.z + half))) {
                if (one instanceof ServerSubLevel ship && !ship.isRemoved()) near.add(ship);
            }
            for (Direction side : Direction.values()) {
                Set<UUID> passing = hulls.passing.computeIfAbsent(side, one -> new HashSet<>()), still = new HashSet<>();
                for (ServerSubLevel ship : near) {
                    if (!bastion.stands(side)) break;
                    if (meet(level, bastion, side, ship, hulls.fresh.contains(side) || passing.contains(ship.getUniqueId()))) still.add(ship.getUniqueId());
                }
                hulls.passing.put(side, still);
            }
        }

        /** Returns whether there is something of it in the wall that has been there from the beginning. */
        private static boolean meet(ServerLevel level, Bastion bastion, Direction side, ServerSubLevel ship, boolean passes) {
            MassData mass = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (mass == null || mass.isInvalid() || mass.getCenterOfMass() == null || handle == null || !handle.isValid()) return false;
            Vector3d heart = ship.logicalPose().transformPosition(new Vector3d(mass.getCenterOfMass())), speed = handle.getLinearVelocity(new Vector3d()), spin = handle.getAngularVelocity(new Vector3d());
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), at = contact(level, bastion.cube(), side, ship, heart, speed, spin);
            if (at == null) return false;
            if (passes) return true;
            // Whichever side it comes from.
            double from = Math.signum((heart.x - at.x) * out.x + (heart.y - at.y) * out.y + (heart.z - at.z) * out.z), pace = velocity(at, heart, speed, spin).dot(out) * from;
            if (from == 0 || pace >= -0.01) return false;
            Vector3d there = ship.logicalPose().transformPositionInverse(new Vector3d(at.x, at.y, at.z)), way = ship.logicalPose().transformNormalInverse(new Vector3d(out.x, out.y, out.z).mul(from));
            double heavy = Math.min(mass.getMass() / (Bastion.HEALTH + Bastion.BUFF), 1), rebound = Math.max(-pace * Mth.lerp(heavy, BOUNCE, HARD_BOUNCE), Mth.lerp(heavy, LEAST, HARD_LEAST));
            handle.applyImpulseAtPoint(there, way.mul((rebound - pace) / mass.getInverseNormalMass(there, way), new Vector3d()));
            Vec3 slip = slip(level.random, new Vec3(heart.x, heart.y, heart.z).subtract(bastion.cube().middle()), out).scale((rebound * SLIP + LEAST_SLIP) * (0.5 + level.random.nextDouble()) * mass.getMass());
            handle.applyImpulseAtPoint(new Vector3d(mass.getCenterOfMass()), ship.logicalPose().transformNormalInverse(new Vector3d(slip.x, slip.y, slip.z)));
            bastion.bump(level, side, mass.getMass(), at);
            return false;
        }

        /** Any way along the wall, but rather towards its edge than back to its middle. Otherwise something could bounce on top of it forever. */
        private static Vec3 slip(RandomSource random, Vec3 from, Vec3 out) {
            Vec3 edge = from.subtract(out.scale(from.dot(out))), any = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            any = any.subtract(out.scale(any.dot(out))).normalize();
            return edge.lengthSqr() < 0.01 ? any : edge.normalize().add(any.scale(0.8)).normalize();
        }

        /** How fast this place on it moves, in blocks per second. */
        private static Vec3 velocity(Vec3 at, Vector3d heart, Vector3d speed, Vector3d spin) {
            Vector3d turned = spin.cross(at.x - heart.x, at.y - heart.y, at.z - heart.z, new Vector3d());
            return new Vec3(speed.x + turned.x, speed.y + turned.y, speed.z + turned.z);
        }

        /** The middle of all places on the wall in which there is a block of it, or will be before the next tick is over. */
        private static Vec3 contact(ServerLevel level, Cube cube, Direction side, ServerSubLevel ship, Vector3d heart, Vector3d speed, Vector3d spin) {
            BoundingBox3dc bounds = ship.boundingBox();
            BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
            double ahead = Math.abs(speed.x * out.x + speed.y * out.y + speed.z * out.z) * TICK + 0.1;
            AABB box = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()).inflate(ahead);
            Direction.Axis across = Cube.across(side), along = Cube.along(side), axis = side.getAxis();
            double plane = cube.middle().get(axis) + cube.half() * side.getAxisDirection().getStep();
            if (plane < box.min(axis) || plane > box.max(axis)) return null;
            double half = cube.half() - STEP / 2, u = cube.middle().get(across), v = cube.middle().get(along);
            int layers = Math.min(Mth.ceil(ahead / STEP), 8), found = 0;
            Vec3 sum = Vec3.ZERO;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            Vector3d local = new Vector3d();
            for (double i = -half; i <= half + 0.01; i += STEP) {
                if (u + i < box.min(across) || u + i > box.max(across)) continue;
                for (double j = -half; j <= half + 0.01; j += STEP) {
                    if (v + j < box.min(along) || v + j > box.max(along)) continue;
                    if (!cube.isThere(side, Mth.floor(i + Cube.CELLS / 2.0), Mth.floor(j + Cube.CELLS / 2.0))) continue;
                    Vec3 at = Vec3.ZERO.with(axis, plane).with(across, u + i).with(along, v + j), way = velocity(at, heart, speed, spin).scale(TICK);
                    for (int layer = 0; layer <= layers; layer++) {
                        // What gets here within this tick is still a bit behind.
                        Vec3 now = at.subtract(way.scale(layer / (double) layers));
                        ship.logicalPose().transformPositionInverse(local.set(now.x, now.y, now.z));
                        pos.set(Mth.floor(local.x), Mth.floor(local.y), Mth.floor(local.z));
                        if (pos.getX() < blocks.minX() || pos.getY() < blocks.minY() || pos.getZ() < blocks.minZ() || pos.getX() > blocks.maxX() || pos.getY() > blocks.maxY() || pos.getZ() > blocks.maxZ()) continue;
                        if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                        sum = sum.add(at);
                        found++;
                        break;
                    }
                }
            }
            return found == 0 ? null : sum.scale(1.0 / found);
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Puts a sub-level of Sable somewhere else at once, together with everything that it is attached to, and everybody on it. */
public final class Leap {
    /** How much room is left in front of whatever is in the way. */
    private static final double GAP = 0.3;

    private Leap() {
    }

    /** One block of each sub-level that reaches into this part of the world. */
    public static List<BlockPos> touching(ServerLevel level, AABB box) {
        return SubLevels.isLoaded() ? Sable.touching(level, box) : List.of();
    }

    /** What all of it weighs, in kpg, or 0 if this block is not on a sub-level. */
    public static double mass(ServerLevel level, BlockPos pos) {
        return mass(level, List.of(pos));
    }

    /** The same for all that these blocks are on. */
    public static double mass(ServerLevel level, List<BlockPos> ships) {
        return SubLevels.isLoaded() && !ships.isEmpty() ? Sable.mass(Sable.fleet(level, ships)) : 0;
    }

    /** How far it can go in this direction. It stops in front of the blocks of the world, and flies through other sub-levels, but never ends up in one. */
    public static double reach(ServerLevel level, BlockPos pos, Vec3 aim, double most) {
        return reach(level, List.of(pos), aim, most);
    }

    /** The same for several that go together. */
    public static double reach(ServerLevel level, List<BlockPos> ships, Vec3 aim, double most) {
        return SubLevels.isLoaded() ? Sable.reach(level, Sable.fleet(level, ships), aim, most) : 0;
    }

    /** Where all of it is, as boxes of the world. */
    public static List<AABB> bounds(ServerLevel level, BlockPos pos) {
        return bounds(level, List.of(pos));
    }

    public static List<AABB> bounds(ServerLevel level, List<BlockPos> ships) {
        return SubLevels.isLoaded() ? Sable.fleet(level, ships).stream().map(Sable::box).toList() : List.of();
    }

    public static void go(ServerLevel level, BlockPos pos, Vec3 shift) {
        go(level, List.of(pos), shift);
    }

    public static void go(ServerLevel level, List<BlockPos> ships, Vec3 shift) {
        if (SubLevels.isLoaded()) Sable.go(level, Sable.fleet(level, ships), shift);
    }

    /** Only ever loaded together with the mod. */
    static final class Sable {
        /** Those that these blocks are on, whatever they are mounted on, and all that is mounted on them. What a blaze tether on the ground holds does not go anywhere. */
        static Set<ServerSubLevel> fleet(ServerLevel level, List<BlockPos> blocks) {
            Set<ServerSubLevel> fleet = new LinkedHashSet<>();
            for (BlockPos pos : blocks) {
                if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel home) || home.isRemoved() || fleet.contains(home)) continue;
                Set<ServerSubLevel> all = all(level, home);
                if (all != null) fleet.addAll(all);
            }
            return fleet;
        }

        /** Sable itself only knows what is mounted on something, and not the other way round, and nothing about what is riveted to it. Null if some of it is held by the ground. */
        @Nullable
        private static Set<ServerSubLevel> all(ServerLevel level, ServerSubLevel first) {
            Set<ServerSubLevel> all = new LinkedHashSet<>();
            Deque<ServerSubLevel> open = new ArrayDeque<>(List.of(first));
            while (!open.isEmpty()) {
                ServerSubLevel ship = open.poll();
                if (!all.add(ship)) continue;
                for (SubLevel one : SubLevelHelper.getConnectedChain(ship)) if (one instanceof ServerSubLevel next && !next.isRemoved()) open.add(next);
                open.addAll(Joints.of(ship));
                BlockPos tether = Tethers.holder(level, ship.getUniqueId());
                if (tether == null) continue;
                if (!(SableCompanion.INSTANCE.getContaining(level, tether) instanceof ServerSubLevel below) || below.isRemoved()) return null;
                open.add(below);
            }
            return all;
        }

        static List<BlockPos> touching(ServerLevel level, AABB box) {
            List<BlockPos> found = new ArrayList<>();
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return found;
            for (ServerSubLevel ship : container.getAllSubLevels()) {
                if (ship.isRemoved() || !box(ship).intersects(box)) continue;
                BlockPos block = touching(level, ship, box);
                if (block != null) found.add(block);
            }
            return found;
        }

        /** The first block of this one that is in there, or null if only its corners would be, where it has none. */
        @Nullable
        private static BlockPos touching(ServerLevel level, ServerSubLevel ship, AABB box) {
            Vector3d at = new Vector3d(), low = new Vector3d(Double.MAX_VALUE), high = new Vector3d(-Double.MAX_VALUE);
            for (int i = 0; i < 8; i++) {
                ship.logicalPose().transformPositionInverse(at.set((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
                low.min(at);
                high.max(at);
            }
            BoundingBox3ic all = ship.getPlot().getBoundingBox();
            // Blocks that only touch it from outside do not count.
            AABB near = box.inflate(0.45);
            for (BlockPos pos : BlockPos.betweenClosed(Math.max(Mth.floor(low.x), all.minX()), Math.max(Mth.floor(low.y), all.minY()), Math.max(Mth.floor(low.z), all.minZ()), Math.min(Mth.floor(high.x), all.maxX()), Math.min(Mth.floor(high.y), all.maxY()), Math.min(Mth.floor(high.z), all.maxZ()))) {
                if (level.getBlockState(pos).isAir()) continue;
                ship.logicalPose().transformPosition(at.set(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                if (near.contains(at.x, at.y, at.z)) return pos.immutable();
            }
            return null;
        }

        static double mass(Set<ServerSubLevel> fleet) {
            double sum = 0;
            for (ServerSubLevel ship : fleet) {
                MassData mass = ship.getMassTracker();
                if (mass != null && !mass.isInvalid()) sum += mass.getMass();
            }
            return sum;
        }

        static AABB box(ServerSubLevel ship) {
            BoundingBox3dc box = ship.boundingBox();
            return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }

        private static boolean isSolid(ServerLevel level, BlockPos pos) {
            return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
        }

        /** Real places of the blocks of this one, or only of those that would run into something first. */
        private static List<Vec3> blocks(ServerLevel level, ServerSubLevel ship, Vec3 aim, boolean front) {
            List<Vec3> found = new ArrayList<>();
            BoundingBox3ic box = ship.getPlot().getBoundingBox();
            Vector3d way = ship.logicalPose().transformNormalInverse(new Vector3d(aim.x, aim.y, aim.z)), at = new Vector3d();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!isSolid(level, pos)) continue;
                boolean free = !front;
                if (front) for (Direction side : Direction.values()) free |= way.dot(side.getStepX(), side.getStepY(), side.getStepZ()) > 0.3 && !isSolid(level, pos.relative(side));
                if (!free) continue;
                ship.logicalPose().transformPosition(at.set(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                found.add(new Vec3(at.x, at.y, at.z));
            }
            return found;
        }

        static double reach(ServerLevel level, Set<ServerSubLevel> fleet, Vec3 aim, double most) {
            if (fleet.isEmpty()) return 0;
            // It does not go where nobody knows what is there.
            double best = Road.loaded(level, fleet.stream().map(Sable::box).toList(), aim, most);
            Vec3 side = (Math.abs(aim.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(aim).normalize(), up = side.cross(aim);
            for (ServerSubLevel ship : fleet) {
                List<Vec3> front = blocks(level, ship, aim, true);
                // The more there are, the less each of them matters.
                int rays = front.size() > 1500 ? 1 : 5;
                for (Vec3 block : front) for (int i = 0; i < rays && best > 0; i++) {
                    Vec3 from = i == 0 ? block : block.add(side.scale((i & 1) == 0 ? 0.35 : -0.35)).add(up.scale(i > 2 ? 0.35 : -0.35));
                    ClipContext context = new ClipContext(from, from.add(aim.scale(best + 0.5 + GAP)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
                    ((ClipContextExtension) context).sable$setSubLevelIgnoring(any -> true);
                    HitResult hit = level.clip(context);
                    if (hit.getType() != HitResult.Type.MISS) best = Math.min(best, hit.getLocation().distanceTo(from) - 0.5 - GAP);
                }
            }
            return best <= 0 ? 0 : free(level, fleet, aim, best);
        }

        /** Goes back until it is not in another sub-level any more. */
        private static double free(ServerLevel level, Set<ServerSubLevel> fleet, Vec3 aim, double most) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return most;
            List<ServerSubLevel> others = new ArrayList<>();
            for (ServerSubLevel other : container.getAllSubLevels()) {
                if (!other.isRemoved() && !fleet.contains(other) && fleet.stream().anyMatch(ship -> box(ship).expandTowards(aim.scale(most)).intersects(box(other)))) others.add(other);
            }
            if (others.isEmpty()) return most;
            List<Vec3> blocks = new ArrayList<>();
            for (ServerSubLevel ship : fleet) blocks.addAll(blocks(level, ship, aim, false));
            for (double far = most; far > 0; far -= 0.5) if (!overlaps(level, blocks, others, aim.scale(far))) return far;
            return 0;
        }

        private static boolean overlaps(ServerLevel level, List<Vec3> blocks, List<ServerSubLevel> others, Vec3 shift) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            Vector3d there = new Vector3d();
            for (ServerSubLevel other : others) {
                AABB box = box(other).inflate(0.5);
                for (Vec3 block : blocks) {
                    Vec3 now = block.add(shift);
                    if (!box.contains(now)) continue;
                    // The middle, and the corners.
                    for (int i = 0; i < 9; i++) {
                        double x = i == 8 ? 0 : (i & 1) * 0.9 - 0.45, y = i == 8 ? 0 : (i >> 1 & 1) * 0.9 - 0.45, z = i == 8 ? 0 : (i >> 2) * 0.9 - 0.45;
                        other.logicalPose().transformPositionInverse(there.set(now.x + x, now.y + y, now.z + z));
                        if (isSolid(level, pos.set(Mth.floor(there.x), Mth.floor(there.y), Mth.floor(there.z)))) return true;
                    }
                }
            }
            return false;
        }

        static void go(ServerLevel level, Set<ServerSubLevel> fleet, Vec3 shift) {
            Set<Entity> crew = new LinkedHashSet<>(), seated = new LinkedHashSet<>();
            for (ServerSubLevel ship : fleet) {
                // Those that are a part of it come along anyway, and whatever hangs on a wall stays there.
                crew.addAll(level.getEntities((Entity) null, box(ship).inflate(0.5, 1, 0.5), one -> !one.isPassenger() && !one.isSpectator() && !(one instanceof BlockAttachedEntity) && !SubLevels.isOn(level, one.blockPosition())));
                seated.addAll(level.getEntities((Entity) null, box(ship).inflate(1, 2, 1), one -> one.isPassenger() && SableCompanion.INSTANCE.getContaining(level, one.getRootVehicle().blockPosition()) instanceof ServerSubLevel home && fleet.contains(home)));
            }
            for (ServerSubLevel ship : fleet) {
                RigidBodyHandle handle = RigidBodyHandle.of(ship);
                if (handle == null || !handle.isValid()) continue;
                handle.teleport(new Vector3d(ship.logicalPose().position()).add(shift.x, shift.y, shift.z), new Quaterniond(ship.logicalPose().orientation()));
            }
            for (Entity one : crew) {
                one.teleportTo(one.getX() + shift.x, one.getY() + shift.y, one.getZ() + shift.z);
                one.fallDistance = 0;
            }
            // A seat is a part of the ship, but whoever sits on it is not there before the next tick. Until then there would be nobody on board, and Sable puts such ships away.
            for (Entity one : seated) {
                if (one.getVehicle() == null) continue;
                one.getVehicle().positionRider(one);
                one.fallDistance = 0;
                if (!(one instanceof ServerPlayer player)) continue;
                player.connection.resetPosition();
                level.getChunkSource().move(player);
            }
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionRegion;
import dev.ryanhcode.sable.util.BoundedBitVolume3i;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What the blocks for ships want to know about the one that they are on, and what they do to it. */
public final class Aboard {
    private Aboard() {
    }

    /** All blocks of the sub-level that this one is on, in the space of those, or null on the ground. */
    @Nullable
    public static AABB bounds(Level level, BlockPos pos) {
        return SubLevels.isLoaded() ? Sable.bounds(level, pos) : null;
    }

    /** Takes this share of its speed away from it. */
    public static void slow(ServerLevel level, BlockPos pos, double share) {
        if (SubLevels.isLoaded()) Sable.slow(level, pos, share);
    }

    /** Which sub-level this block is on, or null on the ground. */
    @Nullable
    public static UUID ship(Level level, BlockPos pos) {
        return SubLevels.isLoaded() ? Sable.ship(level, pos) : null;
    }

    /** Whether there is nothing but an enchanted bubble on the sub-level there. */
    public static boolean isBubble(Level level, BlockPos pos) {
        return SubLevels.isLoaded() && Sable.isBubble(level, pos);
    }

    /** Every tick. Water pushes a bubble up that is this large. */
    public static void lift(ServerLevel level, BlockPos pos, AABB box) {
        if (SubLevels.isLoaded()) Sable.lift(level, pos, box);
    }

    /** From now on there is no water in here, on this side. */
    static Object drain(Level level, AABB box) {
        return SubLevels.isLoaded() ? Sable.drain(level, box) : box;
    }

    static void flood(Level level, Object region) {
        if (SubLevels.isLoaded()) Sable.flood(level, region);
    }

    /** Whatever falls out of the world comes back up a bit. */
    public static void keepAboveVoid(ServerLevel level, BlockPos pos) {
        if (SubLevels.isLoaded()) Sable.keepAboveVoid(level, pos);
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        private static final double TICK = 0.05;
        /** How much faster it gets in the water in a second, in blocks, and how fast it gets at most. */
        private static final double BUOYANCY = 7, FASTEST = 12;
        private static final double[] SPOTS = {1 / 6.0, 0.5, 5 / 6.0};

        @Nullable
        static UUID ship(Level level, BlockPos pos) {
            return SableCompanion.INSTANCE.getContaining(level, pos) instanceof SubLevel ship ? ship.getUniqueId() : null;
        }

        static boolean isBubble(Level level, BlockPos pos) {
            return SableCompanion.INSTANCE.getContaining(level, pos) instanceof SubLevel ship && level.getBlockState(ship.getPlot().getCenterBlock()).is(Content.ENCHANTED_BUBBLE);
        }

        static void lift(ServerLevel level, BlockPos pos, AABB box) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            if (body == null || !body.isValid()) return;
            List<Vector3d> wet = new ArrayList<>();
            Vector3d real = new Vector3d();
            for (double x : SPOTS) for (double y : SPOTS) for (double z : SPOTS) {
                Vector3d at = new Vector3d(box.minX + box.getXsize() * x, box.minY + box.getYsize() * y, box.minZ + box.getZsize() * z);
                ship.logicalPose().transformPosition(real.set(at));
                if (level.getFluidState(BlockPos.containing(real.x, real.y, real.z)).is(FluidTags.WATER)) wet.add(at);
            }
            if (wet.isEmpty()) return;
            Vector3d gravity = DimensionPhysicsData.getGravity(level), up = new Vector3d(gravity).negate();
            double pull = up.length();
            if (pull < 1.0E-6) up.set(0, 1, 0);
            else up.div(pull);
            double calm = Math.clamp(1 - body.getLinearVelocity(new Vector3d()).dot(up) / FASTEST, 0, 1);
            double each = Leap.Sable.mass(Leap.Sable.fleet(level, List.of(pos))) * (pull + BUOYANCY) * calm * TICK / Math.pow(SPOTS.length, 3);
            if (each <= 0) return;
            Vector3d push = ship.logicalPose().transformNormalInverse(up).mul(each);
            for (Vector3d at : wet) {
                body.applyImpulseAtPoint(at, push);
                Forces.Sable.thrust(ship, at, push);
            }
        }

        static Object drain(Level level, AABB box) {
            BoundedBitVolume3i room = new BoundedBitVolume3i((int) box.minX, (int) box.minY, (int) box.minZ, (int) box.maxX - 1, (int) box.maxY - 1, (int) box.maxZ - 1);
            for (int x = (int) box.minX; x < box.maxX; x++) for (int y = (int) box.minY; y < box.maxY; y++) for (int z = (int) box.minZ; z < box.maxZ; z++) room.setOccupied(x, y, z, true);
            WaterOcclusionContainer<?> container = WaterOcclusionContainer.getContainer(level);
            return container == null ? box : container.addRegion(room);
        }

        static void flood(Level level, Object region) {
            WaterOcclusionContainer<?> container = WaterOcclusionContainer.getContainer(level);
            if (container != null && region instanceof WaterOcclusionRegion one) container.removeRegion(one);
        }

        static void keepAboveVoid(ServerLevel level, BlockPos pos) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.logicalPose().position().y() > level.getMinBuildHeight() - 16) return;
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            if (body == null || !body.isValid()) return;
            Vector3d speed = body.getLinearVelocity(new Vector3d());
            body.addLinearAndAngularVelocity(new Vector3d(-speed.x, 4 - speed.y, -speed.z), new Vector3d());
        }

        @Nullable
        static AABB bounds(Level level, BlockPos pos) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof SubLevel ship)) return null;
            BoundingBox3ic box = ship.getPlot().getBoundingBox();
            return box.maxX() < box.minX() ? null : new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
        }

        static void slow(ServerLevel level, BlockPos pos, double share) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            if (body == null || !body.isValid()) return;
            body.addLinearAndAngularVelocity(body.getLinearVelocity(new Vector3d()).mul(-share), body.getAngularVelocity(new Vector3d()).mul(-share));
        }
    }
}

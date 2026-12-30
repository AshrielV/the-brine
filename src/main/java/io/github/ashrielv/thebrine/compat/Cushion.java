package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.pet.Mount;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3d;

/**
 * The wind of an aluminum pylon carries the sub-level of Sable that it is on, as that of a nozzle does: it goes up to the ground, water or another sub-level, and pushes off from there.
 * It is as strong and reaches as far as a nozzle on a fan at 256 RPM.
 */
public final class Cushion {
    /** How far from the middle of the block the rays begin, how long they are, and how strong all of them are together. */
    private static final double START = 0.8, LENGTH = 6.4, FORCE = 800, TICK = 0.05;
    /** One straight ahead, six to the sides, and six in between. */
    private static final List<Vec3> RAYS = new ArrayList<>(List.of(new Vec3(0, 1, 0)));

    static {
        for (int i = 0; i < 6; i++) {
            float around = i * Mth.TWO_PI / 6, half = Mth.SQRT_OF_TWO / 2;
            Vec3 way = new Vec3(Mth.sin(around), 0, -Mth.cos(around));
            RAYS.add(way);
            RAYS.add(way.scale(half).add(0, half, 0));
        }
    }

    private Cushion() {
    }

    /**
     * Every tick on servers.
     *
     * @param strength how far it reaches, and how hard it can blow there
     * @param force    how much of that it does, between 0 and 1. If there is less air, it is less.
     */
    public static void blow(ServerLevel level, BlockPos pos, Mount mount, int strength, float force, boolean pulls) {
        if (force > 0 && SubLevels.isOn(level, pos)) Sable.blow(level, pos, mount, strength, force, pulls);
    }

    /** On clients: stirs up what the wind blows at. */
    public static void raise(Level level, BlockPos pos, Mount mount, int strength, boolean pulls) {
        if (pulls || !SubLevels.isOn(level, pos)) return;
        Vec3 way = mount.way(RAYS.get(level.random.nextInt(RAYS.size()))), start = Vec3.atCenterOf(pos).add(way.scale(START));
        BlockHitResult hit = clip(level, start, way, strength);
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) return;
        BlockHitResult real = SubLevels.real(level, hit);
        Vec3 up = Vec3.atLowerCornerOf(real.getDirection().getNormal()), from = SubLevels.outside(level, pos, start), at = real.getLocation(), along = at.subtract(from);
        // Along the surface, away from below it.
        along = along.subtract(up.scale(along.dot(up)));
        Vec3 any = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian());
        any = any.subtract(up.scale(any.dot(up))).scale(0.5);
        Vec3 pace = along.add(any).normalize().scale(0.35).add(up.scale(0.12));
        at = at.add(any).add(up.scale(0.1));
        BlockState ground = level.getBlockState(hit.getBlockPos());
        level.addParticle(ParticleTypes.DUST_PLUME, at.x, at.y, at.z, pace.x, pace.y, pace.z);
        if (level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) level.addParticle(ParticleTypes.SPLASH, at.x, at.y, at.z, pace.x, 0, pace.z);
        else if (level.getFluidState(hit.getBlockPos()).is(FluidTags.LAVA)) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, pace.x, 0, pace.z);
        else if (ground.is(BlockTags.MINEABLE_WITH_SHOVEL)) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, pace.x, pace.y, pace.z);
    }

    private static BlockHitResult clip(Level level, Vec3 start, Vec3 way, int strength) {
        return level.clip(new ClipContext(start, start.add(way.scale(LENGTH * strength)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, CollisionContext.empty()));
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        static void blow(ServerLevel level, BlockPos pos, Mount mount, int strength, float force, boolean pulls) {
            if (!(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel ship) || ship.isRemoved()) return;
            RigidBodyHandle handle = handle(ship);
            if (handle == null) return;
            Vec3 middle = Vec3.atCenterOf(pos), sum = Vec3.ZERO;
            double most = FORCE * strength * force * TICK / RAYS.size();
            if (pulls) most = -most;
            for (Vec3 ray : RAYS) {
                Vec3 way = mount.way(ray), start = middle.add(way.scale(START));
                BlockHitResult hit = clip(level, start, way, strength);
                if (hit.getType() == HitResult.Type.MISS) continue;
                SubLevelAccess other = SableCompanion.INSTANCE.getContaining(level, hit.getBlockPos());
                if (other == ship) continue;
                Vec3 there = SubLevels.real(level, hit).getLocation().subtract(ship.logicalPose().transformPosition(start));
                // All of it as far as halfway, and less and less from there on.
                double part = hit.isInside() ? 1 : Mth.clamp(2 - there.length() / (LENGTH * strength) * 2, 0, 1);
                Vec3 push = ship.logicalPose().transformNormal(way).normalize().scale(part * most);
                sum = sum.subtract(push);
                RigidBodyHandle pushed = other instanceof ServerSubLevel floating && !floating.isRemoved() ? handle(floating) : null;
                if (pushed != null) push((ServerSubLevel) other, pushed, hit.getLocation(), push);
            }
            if (sum.lengthSqr() > 1.0E-8) push(ship, handle, middle, sum);
        }

        private static void push(ServerSubLevel ship, RigidBodyHandle handle, Vec3 at, Vec3 impulse) {
            Vec3 inside = ship.logicalPose().transformNormalInverse(impulse);
            handle.applyImpulseAtPoint(at, inside);
            Forces.Sable.thrust(ship, new Vector3d(at.x, at.y, at.z), new Vector3d(inside.x, inside.y, inside.z));
        }

        private static RigidBodyHandle handle(ServerSubLevel ship) {
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            return handle != null && handle.isValid() && ship.getMassTracker() != null && !ship.getMassTracker().isInvalid() ? handle : null;
        }
    }
}

package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The blocks of the sub-levels of Sable are far away from where everybody sees them, while the mobs that stand on them are really there. This goes back and forth between the two. */
public final class SubLevels {
    private static final boolean LOADED = ModList.get().isLoaded("sable");

    private SubLevels() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /** Whether this block is on one of them. */
    public static boolean isOn(Level level, BlockPos block) {
        return LOADED && Sable.at(level, block) != null;
    }

    /** Whether these two blocks belong to the same one, or both to none, so that nothing ever moves them apart. */
    public static boolean areTogether(Level level, BlockPos one, BlockPos other) {
        return !LOADED || Sable.at(level, one) == Sable.at(level, other);
    }

    /** How far apart the middles of two blocks really are, squared. */
    public static double distanceSqr(Level level, BlockPos one, BlockPos other) {
        return areTogether(level, one, other) ? one.distSqr(other) : outside(level, one, Vec3.atCenterOf(one)).distanceToSqr(outside(level, other, Vec3.atCenterOf(other)));
    }

    /** Where this place next to a block really is. */
    public static Vec3 outside(Level level, BlockPos block, Vec3 at) {
        return LOADED ? Sable.outside(level, block, at) : at;
    }

    /** Where a real place would be next to that block. */
    public static Vec3 inside(Level level, BlockPos block, Vec3 at) {
        return LOADED ? Sable.inside(level, block, at) : at;
    }

    /** The same for clients, where it is drawn in this frame. */
    public static Vec3 insideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
        return LOADED ? Sable.insideShown(level, block, at, partialTick) : at;
    }

    /** The same as {@link #outside} for clients, where it is drawn in this frame. */
    public static Vec3 outsideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
        return LOADED ? Sable.outsideShown(level, block, at, partialTick) : at;
    }

    /** Everywhere that this real place would be: in the world itself, and on each sub-level that is not further away than this. */
    public static List<Vec3> everywhere(Level level, Vec3 at, double range) {
        List<Vec3> places = new ArrayList<>(List.of(at));
        if (LOADED) Sable.addPlaces(level, at, range, places);
        return places;
    }

    /** The same for a direction. */
    public static Vec3 turnInside(Level level, BlockPos block, Vec3 direction) {
        return LOADED ? Sable.turnInside(level, block, direction) : direction;
    }

    /** Like {@link Level#clip}, but the place that has been hit is where everybody sees it, and so is the side. Only the position of the block is still that on the sub-level. */
    public static BlockHitResult clip(Level level, ClipContext context) {
        return real(level, level.clip(context));
    }

    /** This way through the world, and through each sub-level that it crosses, as the blocks of those see it. All of them are as long as the real one. */
    public static List<Vec3[]> ways(Level level, Vec3 from, Vec3 to) {
        List<Vec3[]> ways = new ArrayList<>();
        ways.add(new Vec3[]{from, to});
        if (LOADED) Sable.addWays(level, from, to, ways);
        return ways;
    }

    /** The same for something that has been hit already. */
    public static BlockHitResult real(Level level, BlockHitResult hit) {
        return LOADED && hit.getType() != HitResult.Type.MISS ? Sable.real(level, hit) : hit;
    }

    /** Like the method with this name in {@link ProjectileUtil}, which would look for entities on the way to a place far away. What it hits is for the game, so a block is where it is on the sub-level. */
    public static HitResult getHitResultOnMoveVector(Projectile shot, Predicate<Entity> filter) {
        return getHitResultOnMoveVector(shot, filter, 1);
    }

    /** @param bulk how much larger than usual it is, so that it also touches those next to its way */
    public static HitResult getHitResultOnMoveVector(Projectile shot, Predicate<Entity> filter, float bulk) {
        if (!LOADED && bulk <= 1) return ProjectileUtil.getHitResultOnMoveVector(shot, filter);
        Vec3 from = shot.position(), movement = shot.getDeltaMovement();
        BlockHitResult wall = shot.level().clip(new ClipContext(from, from.add(movement), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot));
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(shot.level(), shot, from, real(shot.level(), wall).getLocation(), shot.getBoundingBox().expandTowards(movement).inflate(bulk), filter, 0.3F * bulk);
        return entity != null ? entity : wall;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        @Nullable
        private static SubLevelAccess at(Level level, BlockPos block) {
            return SableCompanion.INSTANCE.getContaining(level, block);
        }

        static Vec3 outside(Level level, BlockPos block, Vec3 at) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : sub.logicalPose().transformPosition(at);
        }

        static Vec3 inside(Level level, BlockPos block, Vec3 at) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : sub.logicalPose().transformPositionInverse(at);
        }

        static Vec3 insideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : (sub instanceof ClientSubLevelAccess shown ? shown.renderPose(partialTick) : sub.logicalPose()).transformPositionInverse(at);
        }

        static Vec3 outsideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : (sub instanceof ClientSubLevelAccess shown ? shown.renderPose(partialTick) : sub.logicalPose()).transformPosition(at);
        }

        static void addPlaces(Level level, Vec3 at, double range, List<Vec3> places) {
            for (SubLevelAccess sub : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(AABB.ofSize(at, range * 2, range * 2, range * 2)))) places.add(sub.logicalPose().transformPositionInverse(at));
        }

        static void addWays(Level level, Vec3 from, Vec3 to, List<Vec3[]> ways) {
            for (SubLevelAccess sub : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(from, to)))) {
                Vec3 start = sub.logicalPose().transformPositionInverse(from), end = sub.logicalPose().transformPositionInverse(to);
                // Not into the space of another one.
                if (at(level, BlockPos.containing(start)) == sub && at(level, BlockPos.containing(end)) == sub) ways.add(new Vec3[]{start, end});
            }
        }

        static BlockHitResult real(Level level, BlockHitResult hit) {
            SubLevelAccess sub = at(level, hit.getBlockPos());
            if (sub == null) return hit;
            Vec3 out = sub.logicalPose().transformNormal(Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
            return new BlockHitResult(sub.logicalPose().transformPosition(hit.getLocation()), Direction.getNearest(out.x, out.y, out.z), hit.getBlockPos(), hit.isInside());
        }

        static Vec3 turnInside(Level level, BlockPos block, Vec3 direction) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? direction : sub.logicalPose().transformNormalInverse(direction);
        }
    }
}

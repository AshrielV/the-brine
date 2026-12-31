package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

/** What somebody looks at who aims with a tether. */
final class Gaze {
    private Gaze() {
    }

    /** @param through all turrets that turn with them, which they look past */
    static Vec3 of(Level level, Player player, Predicate<SubLevel> through, double range) {
        Vec3 from = player.getEyePosition(), way = player.getLookAngle();
        double far = 0;
        while (far < range && level.hasChunkAt(BlockPos.containing(from.add(way.scale(far + 8))))) far = Math.min(far + 8, range);
        ClipContext context = new ClipContext(from, from.add(way.scale(Math.max(far, 1))), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
        ((ClipContextExtension) context).sable$setSubLevelIgnoring(through::test);
        HitResult wall = SubLevels.clip(level, context);
        Vec3 best = wall.getType() == HitResult.Type.MISS ? from.add(way.scale(range)) : wall.getLocation();
        double least = best.distanceTo(from);
        for (Entity one : level.getEntities(player, new AABB(from, best).inflate(1), one -> one instanceof LivingEntity && one.isAlive() && one.isPickable())) {
            Optional<Vec3> hit = one.getBoundingBox().inflate(0.3).clip(from, best);
            if (hit.isEmpty() || hit.get().distanceTo(from) >= least) continue;
            least = hit.get().distanceTo(from);
            best = one.getBoundingBox().getCenter();
        }
        return best;
    }
}

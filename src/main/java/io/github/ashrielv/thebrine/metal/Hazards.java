package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Looks for a place around a zinc blaze where nobody wants to be thrown: a pool of anything molten, or a long way down.
 * It only follows a few lines through the world, two directions per tick, and never looks at chunks that are not loaded.
 */
final class Hazards {
    /** @param at the surface of a pool, or a point in the air above a drop */
    record Spot(Vec3 at, boolean pool) {
    }

    private static final int DIRECTIONS = 14, PER_TICK = 2;
    private static final double[] DISTANCES = {7, 11, 16, 22};
    /** How much deeper than where it is now counts as a drop, and how far down it looks. */
    private static final double DROP = 9, DEPTH = 32;

    private final ServerLevel level;
    private final ZincBlaze blaze;
    private final Vec3 from;
    /** Lava does nothing to some. */
    private final boolean fireproof;
    private final double turn;
    private int searched;
    @Nullable
    private Spot pool, drop;
    private double deepest = DROP;

    Hazards(ServerLevel level, ZincBlaze blaze, LivingEntity victim) {
        this.level = level;
        this.blaze = blaze;
        this.from = victim.position().add(0, 2.2, 0);
        this.fireproof = victim.fireImmune() || victim.hasEffect(MobEffects.FIRE_RESISTANCE);
        this.turn = blaze.getRandom().nextDouble();
        BlockPos nearest = this.fireproof ? null : LavaPools.nearest(level, victim.blockPosition(), state -> state.is(Metal.MOLTEN));
        if (nearest != null) {
            Vec3 at = nearest.getBottomCenter().add(0, 0.9, 0);
            if (Combat.isClear(blaze, this.from, at.add(0, 2, 0)) || Combat.isClear(blaze, this.from.add(0, 4, 0), at.add(0, 4, 0))) this.pool = new Spot(at, true);
        }
    }

    /** Call this in a few ticks in a row. */
    void search() {
        for (int i = 0; i < PER_TICK && this.searched < DIRECTIONS; i++) this.look((this.turn + this.searched++) / DIRECTIONS * Mth.TWO_PI);
    }

    private void look(double around) {
        Vec3 way = new Vec3(Math.cos(around), 0, Math.sin(around));
        double free = DISTANCES[DISTANCES.length - 1];
        if (!this.level.isLoaded(BlockPos.containing(this.from.add(way.scale(free))))) return;
        BlockHitResult wall = SubLevels.clip(this.level, new ClipContext(this.from, this.from.add(way.scale(free)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.blaze));
        if (wall.getType() != HitResult.Type.MISS) free = wall.getLocation().distanceTo(this.from) - 1.5;
        for (double distance : DISTANCES) {
            if (distance > free) return;
            Vec3 top = this.from.add(way.scale(distance));
            BlockHitResult ground = SubLevels.clip(this.level, new ClipContext(top, top.add(0, -DEPTH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this.blaze));
            var fluid = this.level.getFluidState(ground.getBlockPos());
            boolean missed = ground.getType() == HitResult.Type.MISS;
            if (!missed && fluid.is(Metal.MOLTEN)) {
                // The nearest pool was behind something, but this one is not.
                if (this.pool == null && !this.fireproof) this.pool = new Spot(ground.getLocation(), true);
                continue;
            }
            // Water breaks a fall.
            if (!missed && !fluid.isEmpty()) continue;
            double depth = missed ? DEPTH : top.y - ground.getLocation().y;
            // Among those that are about as deep, the closest one.
            if (depth - 2.2 < this.deepest + 1) continue;
            this.deepest = depth - 2.2;
            this.drop = new Spot(top, false);
        }
    }

    /** The best place so far, or null if there is nothing around but solid ground. */
    @Nullable
    Spot best() {
        return this.pool != null ? this.pool : this.drop;
    }

    /** Where to let go of somebody so that they fly into it, or null if there is no room for that. */
    @Nullable
    static Vec3 stand(ServerLevel level, ZincBlaze blaze, Spot spot) {
        Vec3 back = blaze.position().subtract(spot.at).multiply(1, 0, 1);
        double distance = back.length();
        back = distance < 0.1 ? Vec3.directionFromRotation(0, blaze.getYRot()).reverse() : back.scale(1 / distance);
        for (double away : new double[]{Mth.clamp(distance, 5, 7.5), 4, 2.5}) {
            Vec3 ground = spot.at.add(back.scale(away)).add(0, spot.pool ? 0.8 : 0, 0);
            double height = spot.pool ? 4 : 1.5;
            BlockHitResult ceiling = SubLevels.clip(level, new ClipContext(ground, ground.add(0, height + 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, blaze));
            if (ceiling.getType() != HitResult.Type.MISS) height = ceiling.getLocation().y - ground.y - 2;
            Vec3 stand = ground.add(0, height, 0);
            if (height > 0.4 && Combat.isClear(blaze, stand.add(0, 0.5, 0), spot.at.add(0, 0.6, 0))) return stand;
        }
        return null;
    }
}

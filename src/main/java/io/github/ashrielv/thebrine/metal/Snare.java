package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where an electrum blaze puts its rods around somebody: one behind them, two in front and one above, if there is a ceiling or a wall to hold
 * that one, so that they are the corners of a tetrahedron. If not, all four stand on the ground in a square. It takes what it can get.
 * Spikes of silver always go into the ground.
 *
 * @param corners points on the surfaces of blocks
 * @param tall    whether the last one is above all others
 */
record Snare(List<Vec3> corners, boolean tall) {
    static final int CORNERS = 4;
    /** How far away the corners are, how much all of them turn together so that nobody is in the way, and each of them alone. */
    private static final double[] RADII = {3.6, 2.9, 4.5, 2.3, 5.4}, TURNS = {0, 18, -18, 34, -34}, NUDGES = {0, 14, -14};
    private static final double[] TRIANGLE = {0, 122, -122}, SQUARE = {45, 135, -135, -45};
    private static final double DROP = 14, CEILING = 9, LOWEST = 2.4, SLANT = 8;

    static Snare around(Mob mob, Vec3 muzzle, LivingEntity target, boolean ground) {
        Vec3 middle = Combat.center(target), away = middle.subtract(muzzle).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
        AABB body = target.getBoundingBox().inflate(0.35);
        Vec3 top = ground ? null : above(mob, muzzle, target, away);
        double wide = Math.max(0, target.getBbWidth() - 0.6);
        double[] shape = top != null ? TRIANGLE : SQUARE;
        List<Vec3> best = List.of();
        int most = -1;
        for (double turn : TURNS) {
            List<Vec3> corners = new ArrayList<>();
            int worth = 0;
            for (double angle : shape) {
                Vec3 corner = corner(mob, muzzle, middle, away.yRot((float) ((angle + turn) * Mth.DEG_TO_RAD)), wide, body, ground);
                if (corner == null) continue;
                corners.add(corner);
                worth += passes(body, muzzle, corner) ? 3 : 2;
            }
            if (worth > most) best = corners;
            most = Math.max(most, worth);
            if (most == shape.length * 3) break;
        }
        if (top != null) best.add(top);
        return new Snare(best, top != null);
    }

    /** Whether there is lightning between these two. That of a square does not run through its middle. */
    boolean ties(int a, int b) {
        int apart = Math.abs(a - b);
        return this.tall || this.corners.size() < CORNERS || apart == 1 || apart == CORNERS - 1;
    }

    @Nullable
    private static BlockHitResult hit(Mob mob, Vec3 from, Vec3 to) {
        BlockHitResult hit = SubLevels.clip(mob.level(), new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit;
    }

    /** Whether a rod gets there from here. */
    private static boolean isOpen(Mob mob, Vec3 muzzle, BlockHitResult spot) {
        return Combat.isClear(mob, muzzle, spot.getLocation().add(Vec3.atLowerCornerOf(spot.getDirection().getNormal()).scale(0.05)));
    }

    /** Whether a rod flies past them on its way there, and not right through them. */
    private static boolean passes(AABB body, Vec3 muzzle, Vec3 corner) {
        return body.clip(muzzle, corner).isEmpty();
    }

    /** On the ground this way from them, or on a wall that is in between. */
    @Nullable
    private static Vec3 corner(Mob mob, Vec3 muzzle, Vec3 middle, Vec3 way, double wide, AABB body, boolean ground) {
        Vec3 second = null;
        for (double radius : RADII) {
            for (double nudge : NUDGES) {
                Vec3 out = middle.add(way.yRot((float) (nudge * Mth.DEG_TO_RAD)).scale(radius + wide));
                BlockHitResult spot = hit(mob, middle, out);
                if (spot != null && spot.getLocation().distanceToSqr(middle) < 1.4 * 1.4) continue;
                // Not into the wall, but at its foot.
                if (spot != null && ground) out = spot.getLocation().add(middle.subtract(spot.getLocation()).normalize().scale(0.35));
                if (spot == null || ground) spot = hit(mob, out, out.add(0, -DROP, 0));
                if (spot == null || !isOpen(mob, muzzle, spot)) continue;
                if (passes(body, muzzle, spot.getLocation())) return spot.getLocation();
                if (second == null) second = spot.getLocation();
            }
        }
        return second;
    }

    /** The ceiling above them, or else a wall that is close enough and high enough. */
    @Nullable
    private static Vec3 above(Mob mob, Vec3 muzzle, LivingEntity target, Vec3 away) {
        Vec3 head = target.getEyePosition();
        for (double aside : new double[]{0, 1, 2}) {
            for (int i = 0; i < (aside == 0 ? 1 : 6); i++) {
                Vec3 from = head.add(away.yRot(i * Mth.PI / 3).scale(aside));
                if (aside > 0 && !Combat.isClear(mob, head, from)) continue;
                BlockHitResult spot = hit(mob, from, from.add(0, CEILING, 0));
                if (spot != null && spot.getLocation().y > target.getY() + LOWEST && isOpen(mob, muzzle, spot)) return spot.getLocation();
            }
        }
        Vec3 best = null;
        double closest = Double.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            for (double slope : new double[]{1.6, 1}) {
                Vec3 way = away.yRot(i * Mth.PI / 6).add(0, slope, 0).normalize().scale(SLANT);
                BlockHitResult spot = hit(mob, head, head.add(way));
                if (spot == null || spot.getLocation().y < target.getY() + LOWEST + 0.6 || !isOpen(mob, muzzle, spot)) continue;
                double distance = spot.getLocation().subtract(head).horizontalDistance();
                if (distance >= closest) continue;
                closest = distance;
                best = spot.getLocation();
            }
        }
        return best;
    }
}

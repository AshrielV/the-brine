package io.github.ashrielv.thebrine.metal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ways to move around someone. */
final class Footwork {
    private static final int REPATH = 10;

    private Footwork() {
    }

    static void approach(PathfinderMob mob, LivingEntity target, double speed) {
        PathNavigation navigation = mob.getNavigation();
        Path path = navigation.getPath();
        // At the end of a path that does not get there, a new one would not help, so it only looks again now and then.
        boolean arrived = path != null && path.isDone() && path.canReach() && path.getTarget().distManhattan(target.blockPosition()) > 1;
        if (path == null || arrived || mob.tickCount % REPATH == 0) navigation.moveTo(target, speed);
    }

    /**
     * Keeps its distance and its eyes on the target.
     *
     * @param near closer than this it backs off
     * @param far  farther than this it comes closer, as it does if it cannot see the target
     * @param side how much it circles around the target, and which way
     */
    static <T extends PathfinderMob & MetalMob> void hold(T mob, LivingEntity target, double distance, boolean sees, double near, double far, double speed, double side) {
        if (!sees || distance > far) {
            approach(mob, target, speed);
            return;
        }
        Vec3 away = mob.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        Vec3 way = new Vec3(-away.z, 0, away.x).scale(side).add(away.scale(distance < near ? 1 : 0));
        if (way.lengthSqr() < 0.01) mob.getNavigation().stop();
        else mob.glide(way.normalize(), speed * Math.min(way.length(), 1));
    }

    /** Runs. */
    static void flee(PathfinderMob mob, Vec3 from, double speed) {
        // One that is cornered does not find a way out in every tick either.
        if (mob.tickCount % (mob.getNavigation().isDone() ? REPATH / 2 : REPATH * 2) != 0) return;
        Vec3 to = away(mob, from);
        if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    @Nullable
    private static Vec3 away(PathfinderMob mob, Vec3 from) {
        for (int i = 0; i < 6; i++) {
            Vec3 to = DefaultRandomPos.getPosAway(mob, 12, 6, from);
            if (to != null && to.distanceToSqr(from) > mob.position().distanceToSqr(from)) return to;
        }
        return null;
    }
}

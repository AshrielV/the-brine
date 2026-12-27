package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/** Two rods struck together, and the sparks that fly off them. All that the invar ones can do on their own. */
public final class Flint {
    /** Ticks until they meet, and until they are back. */
    public static final int STRIKE = 9, END = 20;
    static final double RANGE = 3.8;
    private static final double SPREAD = 0.38;

    private Flint() {
    }

    static <T extends PathfinderMob & MetalMob> void strike(T mob, float damage, int seconds) {
        mob.playSound(Content.INVAR_SPARK.get(), 1, 0.9F + mob.getRandom().nextFloat() * 0.25F);
        Vec3 aim = mob.getTarget() != null ? Combat.center(mob.getTarget()).subtract(mob.getEyePosition()).normalize() : mob.getLookAngle();
        Combat.cone(mob, mob.getEyePosition(), aim, RANGE, SPREAD, entity -> Combat.scorch(entity, mob, mob, damage, seconds));
    }

    /** What it looks like, for clients. */
    static <T extends PathfinderMob & MetalMob> void spray(T mob) {
        int ticks = mob.moves().ticks();
        if (!mob.moves().is(Move.SPARK) || ticks < STRIKE || ticks > STRIKE + 2) return;
        Vec3 aim = mob.getLookAngle(), from = mob.getEyePosition().add(aim.scale(0.6));
        for (int i = 0; i < 26 - (ticks - STRIKE) * 9; i++) {
            Vec3 way = aim.add(mob.getRandom().nextGaussian() * 0.2, mob.getRandom().nextGaussian() * 0.2 + 0.06, mob.getRandom().nextGaussian() * 0.2).scale(0.24 + mob.getRandom().nextDouble() * 0.3);
            mob.level().addParticle(Glint.spark(Metal.INVAR, 0.7F + mob.getRandom().nextFloat() * 0.6F), from.x, from.y, from.z, way.x, way.y, way.z);
        }
    }
}

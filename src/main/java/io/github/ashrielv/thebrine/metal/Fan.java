package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/** Rods that are spread like a hand fan and blow flames at somebody who likes that. */
public final class Fan {
    /** The phases: unfolding it, using it, and folding it up. */
    public static final int UNFOLD = 0, BEATING = 1, FOLD = 2;
    /** Ticks to unfold it, from one beat to the next, into a beat until it blows, and to fold it up. */
    public static final int UNFOLDED = 9, BEAT = 12, STRIKE = 6, FOLDED = 8;

    private Fan() {
    }

    static <T extends PathfinderMob & MetalMob> void perform(T mob, int hands, int ticks) {
        Moves moves = mob.moves();
        switch (moves.phase()) {
            case UNFOLD -> {
                if (ticks >= UNFOLDED) moves.nextPhase();
            }
            case BEATING -> {
                if (blows(ticks, hands)) mob.playSound(Content.IRON_FAN.get(), 0.7F, 0.9F + mob.getRandom().nextFloat() * 0.25F);
            }
            default -> {
                if (ticks >= FOLDED) moves.end();
            }
        }
    }

    /** Whether one of the hands is just coming down. They take turns. */
    private static boolean blows(int ticks, int hands) {
        for (int hand = 0; hand < hands; hand++) if ((ticks + hand * BEAT / hands) % BEAT == STRIKE) return true;
        return false;
    }

    static void fold(MetalMob mob) {
        Moves moves = mob.moves();
        while (moves.is(Move.FAN) && moves.phase() < FOLD) moves.nextPhase();
    }

    /** What comes out of it, for clients. */
    static <T extends PathfinderMob & MetalMob> void show(T mob, int hands) {
        Moves moves = mob.moves();
        if (!moves.is(Move.FAN) || moves.phase() != BEATING || !blows(moves.ticks(), hands) && !blows(moves.ticks() - 1, hands)) return;
        RandomSource random = mob.getRandom();
        Vec3 way = mob.getViewVector(1), from = mob.getEyePosition().add(way.scale(0.75)).add(0, -0.15, 0);
        for (int i = 0; i < 7; i++) {
            Vec3 to = way.add(random.nextGaussian() * 0.16, random.nextGaussian() * 0.12, random.nextGaussian() * 0.16).scale(0.13 + random.nextDouble() * 0.1);
            mob.level().addParticle(Glint.flame(Metal.IRON, 0.7F + random.nextFloat() * 0.5F), from.x + random.nextGaussian() * 0.15, from.y + random.nextGaussian() * 0.12, from.z + random.nextGaussian() * 0.15, to.x, to.y, to.z);
        }
    }
}

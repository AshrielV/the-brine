package io.github.ashrielv.thebrine.client.kindle;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** All of the small ones blink, each in a rhythm of its own, and sometimes twice. */
final class Blink {
    private static final int EVERY = 58, SHUT = 3;

    private Blink() {
    }

    static boolean isShut(Entity entity, float age) {
        float time = age + entity.getId() * 23;
        int turn = Mth.floor(time / EVERY);
        // Never quite as regular as a clock.
        float since = time - turn * EVERY - Math.floorMod(turn * 31 + entity.getId() * 7, 24);
        return since >= 0 && since < SHUT || turn % 3 == 0 && since >= SHUT * 2 && since < SHUT * 3;
    }
}

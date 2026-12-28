package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Outfit;
import io.github.ashrielv.thebrine.compat.Climate;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Flickers and blazes shiver in the cold, and where it is freezing it hurts them after a while. The game's own frost counter keeps track,
 * so they slow down with it, clients know about it, and powder snow does what it always did.
 */
final class Cold {
    private static final int CHECK_INTERVAL = 20, HURT_INTERVAL = 40;
    /** The counter falls by 40 from one check to the next. What a check adds beyond that is how fast they freeze. */
    private static final int THAW = 2 * CHECK_INTERVAL, FREEZE = 5;
    /** They shiver for about 18 seconds until it starts to hurt. */
    private static final int HURTS_FROM = 90;
    /** What the counter gets to where it is only cold: they shiver and are no worse off. */
    private static final int SHIVERS = 60;

    private Cold() {
    }

    static void tick(Mob mob) {
        // A warm hat ends it at once, wherever it is.
        if (mob.getTicksFrozen() > 0 && Outfit.isWarm(mob)) mob.setTicksFrozen(0);
        if (mob.tickCount % CHECK_INTERVAL != 0 || !mob.isAlive() || mob.isInPowderSnow || isWarm(mob) || !mob.canFreeze() || Outfit.isWarm(mob)) return;
        Climate climate = Climate.at(mob.level(), mob.blockPosition());
        int frost = mob.getTicksFrozen();
        if (climate == Climate.COLD) mob.setTicksFrozen(Math.max(frost, SHIVERS));
        if (climate != Climate.FREEZING) return;
        // Never quite frozen solid: from there on the game would hurt them on its own, five times as much.
        mob.setTicksFrozen(Math.min(frost + THAW + FREEZE, mob.getTicksRequiredToFreeze() - 1));
        if (frost >= HURTS_FROM && mob.tickCount % HURT_INTERVAL == 0) {
            mob.hurt(mob.damageSources().freeze(), mob.getType().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES) ? 0.2F : 1);
        }
    }

    private static boolean isWarm(Mob mob) {
        return mob.isInLava() || mob.level().getFluidState(mob.blockPosition()).is(Metal.MOLTEN);
    }

    static boolean isFreezing(LivingEntity entity) {
        return entity.getTicksFrozen() > 0;
    }
}

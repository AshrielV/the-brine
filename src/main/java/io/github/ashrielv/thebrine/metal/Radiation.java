package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** What the uranium ones do to everybody who comes too close. With Alex's Caves it is the radiation of its Toxic Caves, and what helps against that helps here as well. */
public final class Radiation {
    private Radiation() {
    }

    /** How much of it gets through to somebody, from 0 to 1. */
    public static float exposure(LivingEntity entity) {
        if (entity.getType().is(Content.IMMUNE_TO_RADIATION)) return 0;
        int pieces = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && entity.getItemBySlot(slot).is(Content.KEEPS_RADIATION_OUT)) pieces++;
        return Math.max(0, 1 - pieces * 0.25F);
    }

    static boolean isOutOfReach(Entity entity) {
        return !entity.isAlive() || entity.isSpectator() || entity.isInvulnerable() || entity instanceof Player player && player.getAbilities().invulnerable;
    }

    /**
     * Leaves something behind in somebody.
     *
     * @param level  how bad the radiation of Alex's Caves is. Its first level, 0, does nothing yet
     * @param ticks  how long that lasts
     * @param chance how likely it is that they are poisoned instead, without that mod
     */
    static void contaminate(ServerLevel world, LivingEntity victim, int level, int ticks, float chance) {
        contaminate(world, victim, level, ticks, chance, 0);
    }

    /** @param poison how bad that poison is, where 0 is the usual one */
    static void contaminate(ServerLevel world, LivingEntity victim, int level, int ticks, float chance, int poison) {
        float exposure = exposure(victim);
        if (exposure <= 0 || isOutOfReach(victim)) return;
        if (Content.IRRADIATED.isBound()) victim.addEffect(new MobEffectInstance(Content.IRRADIATED, (int) (ticks * exposure), level));
        else if (world.random.nextFloat() < chance * exposure) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, poison));
    }
}

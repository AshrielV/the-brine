package io.github.ashrielv.thebrine.data;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Two moments of a blow: before it does anything, and after it has done what it does. */
public final class Blows {
    private static final List<Consumer<Dealt>> AFTER = new ArrayList<>();
    /** How much health the last one has cost somebody. */
    private static float dealt;

    private Blows() {
    }

    /**
     * What a blow has done.
     *
     * @param amount   how much of it went through, which may be more than they had left
     * @param absorbed how much of it only took golden hearts
     */
    public record Dealt(LivingEntity victim, DamageSource source, float amount, float absorbed) {
    }

    public static void listen(IEventBus bus) {
        // Whatever others make of it.
        bus.addListener(EventPriority.LOWEST, (LivingDamageEvent event) -> {
            if (!event.getEntity().level().isClientSide) dealt = event.getAmount();
        });
    }

    /** On servers, after somebody has been hurt. */
    public static void after(Consumer<Dealt> listener) {
        AFTER.add(listener);
    }

    /** Whatever hurts somebody goes through here, see LivingEntityMixin and PlayerMixin. */
    public static void hurt(LivingEntity victim, DamageSource source, Runnable hurt) {
        if (victim.level().isClientSide) {
            hurt.run();
            return;
        }
        float golden = victim.getAbsorptionAmount();
        dealt = 0;
        hurt.run();
        float amount = dealt, absorbed = Math.max(0, golden - victim.getAbsorptionAmount());
        if (amount <= 0 && absorbed <= 0) return;
        Dealt done = new Dealt(victim, source, amount, absorbed);
        for (Consumer<Dealt> listener : AFTER) listener.accept(done);
    }

    /**
     * On servers, before somebody is hurt. The game asks before it knows whether anything can hurt them at all, so this only passes on what would.
     * The listener also gets to know how much it is.
     */
    public static void before(IEventBus bus, EventPriority priority, BiConsumer<LivingAttackEvent, Float> listener) {
        bus.addListener(priority, (LivingAttackEvent event) -> {
            LivingEntity victim = event.getEntity();
            DamageSource source = event.getSource();
            if (victim.level().isClientSide || victim.isDeadOrDying() || victim.isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FIRE) && victim.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
            float amount = event.getAmount();
            if (victim instanceof Player player) {
                if (player.getAbilities().invulnerable && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
                if (source.scalesWithDifficulty()) amount = scale(amount, player.level().getDifficulty());
                if (amount == 0) return;
            }
            listener.accept(event, amount);
        });
    }

    /** What players get is up to the settings of the world. */
    private static float scale(float amount, Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(amount / 2 + 1, amount);
            case NORMAL -> amount;
            case HARD -> amount * 1.5F;
        };
    }
}

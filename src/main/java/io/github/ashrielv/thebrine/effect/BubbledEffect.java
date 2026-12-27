/*
 * Ported from BubbledEffect of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: drowning goes through NeoForge's breathing event, and it does nothing to creatures that
 * live in water.
 */
package io.github.ashrielv.thebrine.effect;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Stuck in a bubble of water: slow, and drowning twice as fast as under water. Real water washes it off.
 * With Alex's Caves installed its own effect takes the place of this one, see {@link Content#bubbled()}.
 */
public class BubbledEffect extends MobEffect {
    public BubbledEffect() {
        super(MobEffectCategory.HARMFUL, 0x21B5FF);
    }

    public static void listen(IEventBus bus) {
        bus.addListener(BubbledEffect::onBreathe);
        bus.addListener((LivingEvent.LivingTickEvent event) -> {
            LivingEntity entity = event.getEntity();
            if (!entity.level().isClientSide && entity.hasEffect(Content.BUBBLED.get()) && entity.isInWaterOrBubble()) entity.removeEffect(Content.BUBBLED.get());
        });
        bus.addListener((MobEffectEvent.Added event) -> show(event.getEntity(), event.getEffectInstance(), true));
        bus.addListener(EventPriority.LOWEST, (MobEffectEvent.Remove event) -> show(event.getEntity(), event.getEffectInstance(), false));
        bus.addListener(EventPriority.LOWEST, (MobEffectEvent.Expired event) -> show(event.getEntity(), event.getEffectInstance(), false));
    }

    private static void show(LivingEntity entity, MobEffectInstance effect, boolean bubbled) {
        if (effect == null || entity.level().isClientSide || effect.getEffect() != Content.BUBBLED.get() && !(Content.ALEXS_BUBBLED.isPresent() && effect.getEffect() == Content.ALEXS_BUBBLED.get())) return;
        if (bubbled) Content.IN_BUBBLE.set(entity, true);
        else Content.IN_BUBBLE.remove(entity);
    }

    private static boolean suffocates(LivingEntity entity) {
        return !entity.canBreatheUnderwater() && !MobEffectUtil.hasWaterBreathing(entity)
                && !(entity instanceof Player player && player.getAbilities().invulnerable);
    }

    private static void onBreathe(LivingBreatheEvent event) {
        if (!event.getEntity().hasEffect(Content.BUBBLED.get()) || !suffocates(event.getEntity())) return;
        event.setCanBreathe(false);
        event.setConsumeAirAmount(2);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (suffocates(entity)) entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.8, 1, 0.8));
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}

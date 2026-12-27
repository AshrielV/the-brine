package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The undead never have poison in the game. When a brass one gives it to them, it does them good, as whatever harms others does. */
@Mixin(MobEffect.class)
abstract class MobEffectMixin {
    @Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
    private void theBrine$healTheUndead(LivingEntity entity, int amplifier, CallbackInfo info) {
        if ((Object) this != MobEffects.POISON || !entity.isInvertedHealAndHarm()) return;
        if (entity.getHealth() < entity.getMaxHealth()) entity.heal(1);
        info.cancel();
    }
}

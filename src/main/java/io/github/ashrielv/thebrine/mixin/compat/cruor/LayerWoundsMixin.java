package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.llamalad7.mixinextras.sugar.Local;
import com.raiiiden.cruor.client.blood.BloodType;
import com.raiiiden.cruor.client.blood.BloodTypes;
import com.raiiiden.cruor.client.body.LayerWounds;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Wounds on what they wear over it. */
@Mixin(value = LayerWounds.class, remap = false)
abstract class LayerWoundsMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private static int theBrine$light(int light, @Local(argsOnly = true) LivingEntity entity) {
        BloodType blood = BloodTypes.of(entity);
        return GlowingBlood.glows(blood.color(), blood.dried()) ? GlowingBlood.LIGHT : light;
    }
}

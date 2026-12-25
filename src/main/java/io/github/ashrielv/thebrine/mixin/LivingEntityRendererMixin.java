package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Makes cold blazes and Flickers shiver the way piglins do. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @ModifyReturnValue(method = "isShaking", at = @At("RETURN"))
    private boolean theBrine$shiver(boolean shaking, LivingEntity entity) {
        return shaking || BlazeCooling.isShivering(entity);
    }
}

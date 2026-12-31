package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ashrielv.thebrine.compat.Bubbles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Only the water goes from the inside of a bubble. Create: Deep Seas also hides the ground wherever there is no water, so that it does not stick into its hulls, and a bubble reaches into the ground.
 * It only looks at this field for what nothing shines through, so the water stays away. It needs Sodium itself, so there is no other renderer to think of.
 */
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.compat.sodium.SodiumWaterOcclusionBridge", remap = false)
abstract class BubbleSodiumMixin {
    @ModifyExpressionValue(method = "applyToProgram", at = @At(value = "FIELD", target = "Lcom/maxenonyme/createsubmarine/submarine/compat/sodium/SodiumWaterOcclusionBridge;PIXEL_PERFECT_ACTIVE:Z"), require = 0)
    private static boolean theBrine$keepGround(boolean hides) {
        return hides && !Bubbles.isAnyShown();
    }
}

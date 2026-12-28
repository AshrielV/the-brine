package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.raiiiden.cruor.client.decal.Stain;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Stains on blocks. The sides of a block are darker than its top, but not where something glows. */
@Mixin(targets = "com.raiiiden.cruor.client.decal.StainMesher", remap = false)
abstract class StainMesherMixin {
    @ModifyExpressionValue(method = {"emit", "fold"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private static int theBrine$light(int light, @Local(argsOnly = true) Stain stain) {
        return GlowingBlood.glows(stain.color, stain.dried) ? GlowingBlood.LIGHT : light;
    }

    @ModifyExpressionValue(method = {"emit", "fold"}, at = @At(value = "INVOKE", target = "Lcom/raiiiden/cruor/client/decal/StainMesher;faceShade(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/Direction;)F"))
    private static float theBrine$shade(float shade, @Local(argsOnly = true) Stain stain) {
        return GlowingBlood.glows(stain.color, stain.dried) ? 1 : shade;
    }
}

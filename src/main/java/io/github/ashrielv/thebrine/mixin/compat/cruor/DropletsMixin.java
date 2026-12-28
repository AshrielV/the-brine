package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.raiiiden.cruor.client.sim.Droplets;
import com.raiiiden.cruor.client.sim.Splatter;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drops in the air, and those that still hang from the ceiling. */
@Mixin(value = Droplets.class, remap = false)
abstract class DropletsMixin {
    @Shadow
    private int count;
    @Shadow
    private int[] color, dried, light;

    @Inject(method = "spawn(DDDFFFFIIIFI)I", at = @At("RETURN"))
    private void theBrine$shine(CallbackInfoReturnable<Integer> info) {
        this.theBrine$shine(info.getReturnValueI());
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void theBrine$keepShining(CallbackInfo info) {
        for (int i = 0; i < this.count; i++) this.theBrine$shine(i);
    }

    private void theBrine$shine(int drop) {
        if (this.light[drop] != GlowingBlood.LIGHT && GlowingBlood.glows(this.color[drop], this.dried[drop])) this.light[drop] = GlowingBlood.LIGHT;
    }

    @ModifyExpressionValue(method = "renderHanging", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int theBrine$lightHanging(int light, @Local Splatter.Hanging drop) {
        return GlowingBlood.glows(drop.color, drop.dried) ? GlowingBlood.LIGHT : light;
    }
}

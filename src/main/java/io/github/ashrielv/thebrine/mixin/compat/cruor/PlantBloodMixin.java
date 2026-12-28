package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.raiiiden.cruor.client.sim.PlantBlood;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Marks on grass and flowers. Each has its own color, but all on one plant have the same light. */
@Mixin(value = PlantBlood.class, remap = false)
abstract class PlantBloodMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/raiiiden/cruor/client/sim/PlantBlood;lerp(IIF)I"))
    private int theBrine$look(int fresh, int dried, float dry, Operation<Integer> original, @Share("glows") LocalBooleanRef glows) {
        glows.set(GlowingBlood.glows(fresh, dried));
        return original.call(fresh, dried, dry);
    }

    @ModifyArg(method = "render", index = 9, at = @At(value = "INVOKE", target = "Lcom/raiiiden/cruor/client/sim/Droplets;vertex(FFFFFFFFFIFFF)V"))
    private int theBrine$light(int light, @Share("glows") LocalBooleanRef glows) {
        return glows.get() ? GlowingBlood.LIGHT : light;
    }
}

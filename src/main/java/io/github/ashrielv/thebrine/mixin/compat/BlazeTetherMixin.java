package io.github.ashrielv.thebrine.mixin.compat;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.ashrielv.thebrine.compat.tether.BlazeTether;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The rods of a blaze tether are its cogs, and no cogwheel gets hold of them while they are drawn in. For Create, a kind of block always is one, or never. */
@Mixin(value = RotationPropagator.class, remap = false)
abstract class BlazeTetherMixin {
    @Inject(method = "getRotationSpeedModifier", at = @At("HEAD"), cancellable = true, require = 0)
    private static void theBrine$drawIn(KineticBlockEntity from, KineticBlockEntity to, CallbackInfoReturnable<Float> speed) {
        if (BlazeTether.isIdle(from.getBlockState()) || BlazeTether.isIdle(to.getBlockState())) speed.setReturnValue(0F);
    }
}

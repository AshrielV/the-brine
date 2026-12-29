package io.github.ashrielv.thebrine.mixin.compat;

import com.rekindled.embers.power.DefaultEmberCapability;
import io.github.ashrielv.thebrine.metal.Thrift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same for the ember of Embers and its addons as for fluids. */
@Mixin(value = DefaultEmberCapability.class, remap = false)
abstract class EmberCellMixin {
    @Inject(method = "removeAmount", require = 0, at = @At("RETURN"))
    private void theBrine$taken(double most, boolean real, CallbackInfoReturnable<Double> info) {
        if (real && Thrift.isOpen()) Thrift.emberTaken(info.getReturnValueD(), back -> ((DefaultEmberCapability) (Object) this).addAmount(back, true));
    }

    @Inject(method = "addAmount", require = 0, at = @At("RETURN"))
    private void theBrine$given(double most, boolean real, CallbackInfoReturnable<Double> info) {
        if (real && Thrift.isOpen()) Thrift.emberGiven(info.getReturnValueD());
    }
}

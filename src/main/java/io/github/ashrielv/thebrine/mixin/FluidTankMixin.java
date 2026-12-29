package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.metal.Thrift;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Writes down what furnaces and the like take out of a tank while an iron blaze helps them. */
@Mixin(value = FluidTank.class, remap = false)
abstract class FluidTankMixin {
    @Inject(method = "drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;", at = @At("RETURN"))
    private void theBrine$drained(int most, IFluidHandler.FluidAction action, CallbackInfoReturnable<FluidStack> info) {
        if (action.execute() && Thrift.isOpen()) Thrift.drained((FluidTank) (Object) this, info.getReturnValue());
    }

    @Inject(method = "fill", at = @At("RETURN"))
    private void theBrine$filled(FluidStack fluid, IFluidHandler.FluidAction action, CallbackInfoReturnable<Integer> info) {
        if (action.execute() && Thrift.isOpen()) Thrift.filled(fluid, info.getReturnValue());
    }
}

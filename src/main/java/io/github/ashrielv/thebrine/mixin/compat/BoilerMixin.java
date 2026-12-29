package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import io.github.ashrielv.thebrine.compat.create.HeatedBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A boiler of Create gets another level of heat from every uranium pylon that is attached to it. */
@Mixin(value = BoilerData.class, remap = false)
abstract class BoilerMixin {
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/tank/BoilerData;updateTemperature(Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;)Z"))
    private boolean theBrine$heat(BoilerData boiler, FluidTankBlockEntity controller, Operation<Boolean> original) {
        return HeatedBlocks.boiler(boiler, controller, () -> original.call(boiler, controller));
    }
}

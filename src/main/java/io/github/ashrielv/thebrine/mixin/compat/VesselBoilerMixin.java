package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import io.github.ashrielv.thebrine.compat.create.HeatedBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The same as {@link BoilerMixin} for the fluid vessels of Create Connected, which are boilers that lie on their side and do all of this on their own. */
@Pseudo
@Mixin(targets = "com.hlysine.create_connected.content.fluidvessel.BoilerData", remap = false)
abstract class VesselBoilerMixin {
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lcom/hlysine/create_connected/content/fluidvessel/BoilerData;updateTemperature(Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;)Z"))
    private boolean theBrine$heat(@Coerce BoilerData boiler, FluidTankBlockEntity controller, Operation<Boolean> original) {
        return HeatedBlocks.boiler(boiler, controller, () -> original.call(boiler, controller));
    }
}

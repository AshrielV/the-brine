package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Drench;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Legendary Survival Overhaul decides by the fluid at the feet of a player whether they get wet or dry. */
@Pseudo
@Mixin(targets = "sfiomn.legendarysurvivaloverhaul.common.capabilities.wetness.WetnessCapability", remap = false)
abstract class WetnessMixin {
    @WrapOperation(method = "tickUpdate", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", remap = true))
    private FluidState theBrine$getWetFromStream(Level level, BlockPos pos, Operation<FluidState> original, @Local(argsOnly = true) Player player) {
        FluidState around = original.call(level, pos);
        FluidState drenched = around.isEmpty() && pos.equals(player.blockPosition()) ? Drench.on(player) : null;
        return drenched != null ? drenched : around;
    }
}

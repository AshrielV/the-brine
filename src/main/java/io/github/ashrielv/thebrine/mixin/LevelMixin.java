package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Remembers lava that somebody placed. World generation writes into its chunks, so all that comes through here was put there later. */
@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("RETURN"))
    private void theBrine$rememberPlacedLava(BlockPos pos, BlockState state, int flags, int recursionLeft, CallbackInfoReturnable<Boolean> info) {
        FluidState fluid = state.getFluidState();
        if (fluid.isSource() && fluid.is(FluidTags.LAVA) && info.getReturnValueZ() && (Object) this instanceof ServerLevel level) LavaPools.rememberPlaced(level, pos);
    }
}

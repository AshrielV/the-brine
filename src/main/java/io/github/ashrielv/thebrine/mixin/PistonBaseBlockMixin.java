package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    /** What would break from being pushed is as good as an obstacle if it has to stay. */
    @Inject(method = "moveBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"), cancellable = true)
    private void theBrine$spareBlocks(Level level, BlockPos pos, Direction facing, boolean extending, CallbackInfoReturnable<Boolean> info, @Local PistonStructureResolver resolver) {
        if (Breakage.blocksPiston(level, resolver.getToDestroy())) info.setReturnValue(false);
    }
}

package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ashrielv.thebrine.metal.Drench;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** How someone moves in a fluid is up to the fluid, and some of them burn those who do. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @WrapOperation(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState theBrine$wadeThroughStream(Level level, BlockPos pos, Operation<FluidState> original) {
        FluidState around = original.call(level, pos);
        FluidState drenched = around.isEmpty() ? Drench.on((LivingEntity) (Object) this) : null;
        return drenched != null ? drenched : around;
    }
}

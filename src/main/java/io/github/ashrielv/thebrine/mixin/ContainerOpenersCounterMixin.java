package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ashrielv.thebrine.metal.Lids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ContainerOpenersCounter.class)
abstract class ContainerOpenersCounterMixin {
    /** The rods of a tin blaze in a pylon count like a player who looks into the chest. */
    @ModifyExpressionValue(method = "recheckOpeners", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"))
    private int the_brine$countHolders(int players, Level level, BlockPos pos, BlockState state) {
        return players + Lids.holders(level, pos);
    }
}

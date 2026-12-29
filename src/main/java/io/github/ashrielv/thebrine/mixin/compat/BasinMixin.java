package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import io.github.ashrielv.thebrine.compat.create.HeatedBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A basin with a uranium pylon attached to it is as hot as one on a blaze burner. */
@Mixin(value = BasinBlockEntity.class, remap = false)
abstract class BasinMixin {
    @ModifyReturnValue(method = "getHeatLevel", require = 0, at = @At("RETURN"))
    private HeatLevel theBrine$heat(HeatLevel usual) {
        return HeatedBlocks.basin((BasinBlockEntity) (Object) this, usual);
    }
}

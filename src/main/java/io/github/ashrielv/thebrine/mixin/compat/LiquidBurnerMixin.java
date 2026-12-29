package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.metal.Thrift;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The liquid blaze burner of Create Crafts & Additions has the same clock as that of Create. */
@Pseudo
@Mixin(targets = "com.mrh0.createaddition.blocks.liquid_blaze_burner.LiquidBlazeBurnerBlockEntity", remap = false)
abstract class LiquidBurnerMixin implements Thrift.Own {
    @Shadow(remap = false)
    protected int remainingBurnTime;

    @Inject(method = "tick", require = 0, at = @At("HEAD"))
    private void theBrine$rest(CallbackInfo info) {
        if (this.remainingBurnTime > 0 && Thrift.rests((BlockEntity) (Object) this)) this.remainingBurnTime++;
    }
}

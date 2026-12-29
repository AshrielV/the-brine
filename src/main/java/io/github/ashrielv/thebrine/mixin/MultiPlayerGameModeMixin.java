package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.metal.Plating;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    /** Clients do not wait for an answer, so the block would be gone for a moment, with the sound of that. Servers hear about it anyway. */
    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void theBrine$spareBlock(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (this.minecraft.level != null && Plating.isPlated(this.minecraft.level, pos)) info.setReturnValue(false);
    }
}

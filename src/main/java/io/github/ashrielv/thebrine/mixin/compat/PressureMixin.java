package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.compat.Bubbles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** The water of Create: Deep Seas only presses on the bubble, and not on the ship in it. */
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.system.SubmarinePressureSystem", remap = false)
abstract class PressureMixin {
    @Inject(method = "processSubmarine", at = @At("HEAD"), cancellable = true, require = 0)
    private static void theBrine$ease(UUID ship, @Coerce Object there, CallbackInfo info) {
        if (Bubbles.isAround(ship)) info.cancel();
    }
}

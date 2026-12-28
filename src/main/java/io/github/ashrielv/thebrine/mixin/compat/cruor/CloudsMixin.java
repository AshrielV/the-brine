package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.raiiiden.cruor.client.sim.Clouds;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Clouds in water drift, and look up the light again on their way. */
@Mixin(value = Clouds.class, remap = false)
abstract class CloudsMixin {
    @Shadow
    @Final
    private List<?> clouds;

    @Inject(method = "tick", at = @At("RETURN"))
    private void theBrine$keepShining(CallbackInfo info) {
        for (Object cloud : this.clouds) if (cloud instanceof GlowingBlood.Bit bit) bit.theBrine$shine();
    }
}

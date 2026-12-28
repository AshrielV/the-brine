package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.raiiiden.cruor.client.decal.Stain;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The rings in a pool. */
@Mixin(targets = "com.raiiiden.cruor.client.sim.Droplets$Ripple", remap = false)
abstract class RippleMixin {
    @Shadow
    @Final
    Stain pool;
    @Shadow
    int light;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void theBrine$shine(CallbackInfo info) {
        if (GlowingBlood.glows(this.pool.color, this.pool.dried)) this.light = GlowingBlood.LIGHT;
    }
}

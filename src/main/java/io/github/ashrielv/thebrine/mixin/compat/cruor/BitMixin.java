package io.github.ashrielv.thebrine.mixin.compat.cruor;

import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The splash of a hit, and the clouds in water. */
@Mixin(targets = {"com.raiiiden.cruor.client.sim.Droplets$Burst", "com.raiiiden.cruor.client.sim.Clouds$Cloud"}, remap = false)
abstract class BitMixin implements GlowingBlood.Bit {
    @Shadow(remap = false)
    @Final
    int color;
    @Shadow(remap = false)
    int light;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void theBrine$begin(CallbackInfo info) {
        this.theBrine$shine();
    }

    @Override
    public void theBrine$shine() {
        if (GlowingBlood.glows(this.color)) this.light = GlowingBlood.LIGHT;
    }
}

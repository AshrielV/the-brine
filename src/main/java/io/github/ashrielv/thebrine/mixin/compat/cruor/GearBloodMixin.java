package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.raiiiden.cruor.client.body.GearBlood;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Weapons with blood on them. It draws them in one way or in the other, but always begins the same. */
@Mixin(value = GearBlood.class, remap = false)
abstract class GearBloodMixin {
    @Shadow
    private int coatLight;
    @Unique
    private boolean theBrine$glows;

    @Inject(method = "begin", at = @At("RETURN"))
    private void theBrine$light(@Coerce Object blood, MultiBufferSource buffers, int light, int overlay, CallbackInfo info) {
        this.theBrine$glows = blood instanceof GlowingBlood.Coat coat && coat.theBrine$glows();
        if (this.theBrine$glows) this.coatLight = GlowingBlood.LIGHT;
    }

    @ModifyVariable(method = "draw", at = @At("HEAD"), argsOnly = true)
    private int theBrine$light(int light) {
        return this.theBrine$glows ? GlowingBlood.LIGHT : light;
    }
}

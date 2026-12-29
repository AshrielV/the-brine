package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.client.metal.Cloaking;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smoke and flames would give away where a hidden sub-level is. */
@Mixin(ParticleEngine.class)
public abstract class ParticleCloakMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void the_brine$cloak(Particle particle, CallbackInfo info) {
        if (Cloaking.hides(particle.getPos())) info.cancel();
    }
}

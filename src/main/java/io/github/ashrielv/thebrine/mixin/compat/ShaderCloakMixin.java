package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.client.metal.Cloaking;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
public abstract class ShaderCloakMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void the_brine$cloak(CallbackInfo info) {
        Cloaking.apply((ShaderInstance) (Object) this);
    }
}

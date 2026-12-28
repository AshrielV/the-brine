package io.github.ashrielv.thebrine.mixin.compat.cruor;

import com.google.gson.JsonObject;
import com.raiiiden.cruor.client.blood.BloodType;
import com.raiiiden.cruor.client.blood.BloodTypes;
import io.github.ashrielv.thebrine.compat.GlowingBlood;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Cruor knows no blood that glows. This reads "emissive" from its files. */
@Mixin(value = BloodTypes.class, remap = false)
abstract class BloodTypesMixin {
    @Shadow
    @Final
    private Map<String, BloodType> byName;

    @Inject(method = "onResourceManagerReload", at = @At("HEAD"))
    private void theBrine$forget(CallbackInfo info) {
        GlowingBlood.forget();
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void theBrine$readEmissive(JsonObject json, CallbackInfo info) {
        BloodType type = this.byName.get(GsonHelper.getAsString(json, "name", ""));
        if (type != null && type.bleeds() && GsonHelper.getAsBoolean(json, "emissive", false)) GlowingBlood.add(type.color(), type.dried());
    }
}

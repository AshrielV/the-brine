package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.compat.Bubbles;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The air in the bubble of a bubble core is good. */
@Mixin(targets = "com.leclowndu93150.thick_air.api.AirQualityHelper", remap = false)
abstract class ThickAirMixin {
    @Inject(method = "getAirQualityAtLocation(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;)Lcom/leclowndu93150/thick_air/api/AirQualityLevel;", at = @At("RETURN"), cancellable = true, require = 0)
    private static void theBrine$breathe(Level level, Vec3 at, CallbackInfoReturnable<Object> info) {
        if (!(info.getReturnValue() instanceof Enum<?> quality) || !Bubbles.isInside(level, at)) return;
        for (Object one : quality.getDeclaringClass().getEnumConstants()) if (((Enum<?>) one).name().equals("GREEN")) info.setReturnValue(one);
    }
}

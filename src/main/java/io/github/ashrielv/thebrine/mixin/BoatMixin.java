package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.ForceField;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Boats and minecarts have a rule of their own for what is in their way. */
@Mixin(Boat.class)
abstract class BoatMixin {
    @ModifyReturnValue(method = "canVehicleCollide", at = @At("RETURN"))
    private static boolean theBrine$passThrough(boolean collides, Entity vehicle, Entity other) {
        return collides && !(other instanceof ForceField field && !field.stops(vehicle));
    }
}

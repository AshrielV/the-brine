package io.github.ashrielv.thebrine.mixin.compat;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import io.github.ashrielv.thebrine.metal.TinRod;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The rods of a tin pylon walk over the seats of Create. Those of a free blaze sit down like everybody else. */
@Mixin(SeatBlock.class)
abstract class SeatMixin {
    @Inject(method = "canBePickedUp", at = @At("HEAD"), cancellable = true)
    private static void theBrine$passBy(Entity passenger, CallbackInfoReturnable<Boolean> info) {
        if (passenger instanceof TinRod rod && rod.isFromPylon()) info.setReturnValue(false);
    }
}

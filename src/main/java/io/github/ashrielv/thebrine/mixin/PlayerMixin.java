package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.Rattled;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** The cage of a zinc blaze is not a saddle that one can climb out of. */
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean theBrine$stayCaged(boolean wants) {
        return wants && !(((Player) (Object) this).getVehicle() instanceof ZincBlaze blaze && blaze.isCaging());
    }

    /** A blow that a bronze Flicker beats aside goes through all of the arm, whatever weapon that holds. */
    @ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
    private float theBrine$rattle(float strength, float ahead) {
        return Rattled.limit((Player) (Object) this, strength, ahead);
    }
}

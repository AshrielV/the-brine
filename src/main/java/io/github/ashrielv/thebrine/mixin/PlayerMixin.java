package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Rattled;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** The cage of a zinc blaze, or the walls of a constantan one, are not a saddle that one can climb out of. */
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean theBrine$stayCaged(boolean wants) {
        Entity vehicle = ((Player) (Object) this).getVehicle();
        return wants && !(vehicle instanceof ZincBlaze blaze && blaze.isCaging()) && !(vehicle instanceof ForceField);
    }

    /** A blow that a bronze Flicker beats aside goes through all of the arm, whatever weapon that holds. */
    @ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
    private float theBrine$rattle(float strength, float ahead) {
        return Rattled.limit((Player) (Object) this, strength, ahead);
    }
}

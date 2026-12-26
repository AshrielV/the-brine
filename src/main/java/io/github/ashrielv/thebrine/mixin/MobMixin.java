package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.Raised;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The sun does nothing to those that a bronze blaze has raised. */
@Mixin(Mob.class)
abstract class MobMixin {
    @ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
    private boolean theBrine$shade(boolean burns) {
        return burns && !Raised.is((Mob) (Object) this);
    }
}

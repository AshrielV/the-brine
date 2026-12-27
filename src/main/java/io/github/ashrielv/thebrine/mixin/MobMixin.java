package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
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

    /** Monsters go where they want with a zinc Flicker on their heads. */
    @ModifyReturnValue(method = "getControllingPassenger", at = @At("RETURN"))
    @Nullable
    private LivingEntity theBrine$keepReins(@Nullable LivingEntity rider) {
        return rider instanceof ZincFlicker ? null : rider;
    }

    /** Pets stay, also in peaceful worlds, although blazes are monsters. */
    @WrapMethod(method = "checkDespawn")
    private void theBrine$stayWithOwner(Operation<Void> original) {
        Mob mob = (Mob) (Object) this;
        if (Bond.of(mob) == null) original.call();
        else mob.setNoActionTime(0);
    }
}

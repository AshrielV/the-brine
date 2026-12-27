package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import io.github.ashrielv.thebrine.data.Blows;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Rattled;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** The cage of a zinc blaze, the walls of a constantan one, or the lance of a mithril one are not a saddle that one can climb out of. */
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean theBrine$stayCaged(boolean wants) {
        Entity vehicle = ((Player) (Object) this).getVehicle();
        return wants && !(vehicle instanceof ZincBlaze blaze && blaze.isCaging()) && !(vehicle instanceof MithrilBlaze mithril && mithril.isImpaling()) && !(vehicle instanceof ForceField);
    }

    /** A blow that a bronze Flicker beats aside goes through all of the arm, whatever weapon that holds. */
    @ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
    private float theBrine$rattle(float strength, float ahead) {
        return Rattled.limit((Player) (Object) this, strength, ahead);
    }

    @WrapMethod(method = "actuallyHurt")
    private void theBrine$tellAfter(DamageSource source, float amount, Operation<Void> original) {
        Blows.hurt((LivingEntity) (Object) this, source, () -> original.call(source, amount));
    }
}

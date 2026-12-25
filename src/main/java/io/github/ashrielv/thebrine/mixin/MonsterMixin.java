package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players can sleep next to their pets. */
@Mixin(Monster.class)
abstract class MonsterMixin {
    @ModifyReturnValue(method = "isPreventingPlayerRest", at = @At("RETURN"))
    private boolean theBrine$letOwnerSleep(boolean prevents) {
        return prevents && Bond.of((Monster) (Object) this) == null;
    }
}

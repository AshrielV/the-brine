package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain does not hurt a tamed blaze, as little as it hurts the Flicker that it grew from. Water still does. */
@Mixin(Blaze.class)
abstract class BlazeMixin extends Monster {
    private BlazeMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @ModifyReturnValue(method = "isSensitiveToWater", at = @At("RETURN"))
    private boolean theBrine$bearRain(boolean sensitive) {
        return sensitive && (Bond.of(this) == null || this.isInWaterOrBubble() || !this.isInWaterRainOrBubble());
    }
}

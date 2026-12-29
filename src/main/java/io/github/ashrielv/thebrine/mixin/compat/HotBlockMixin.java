package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Reactor;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import sfiomn.legendarysurvivaloverhaul.common.temperature.BlockModifier;
import sfiomn.legendarysurvivaloverhaul.util.SpreadPoint;

/** Legendary Survival Overhaul knows how hot blocks are, but not that this depends on who is in them. */
@Mixin(value = BlockModifier.class, remap = false)
abstract class HotBlockMixin {
    @Shadow
    private float temperatureAfterDistanceInfluence(float temperature, SpreadPoint point) {
        throw new AssertionError();
    }

    @ModifyReturnValue(method = "getTemperatureFromSpreadPoint", require = 0, at = @At("RETURN"))
    private float theBrine$heat(float usual, @Local(argsOnly = true) Level level, @Local(argsOnly = true) SpreadPoint point) {
        return point.isLoaded() && Reactor.isHot(level, point.position()) ? this.temperatureAfterDistanceInfluence(Reactor.TEMPERATURE, point) : usual;
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.ashrielv.thebrine.client.metal.ShotCamera;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** While the camera is somewhere else, the mouse turns that, and not the player. */
@Mixin(MouseHandler.class)
abstract class ShotMouseMixin {
    @WrapWithCondition(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private boolean theBrine$turn(LocalPlayer player, double x, double y) {
        return ShotCamera.turnsPlayer(x, y);
    }
}

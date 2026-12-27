package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ashrielv.thebrine.metal.ForceField;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Players move on their own computer, also when something pushes them into a wall. The server would take that for cheating and put them back. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyExpressionValue(method = "handleMovePlayer", at = {
            @At(value = "FIELD", target = "Lnet/minecraft/server/level/ServerPlayer;noPhysics:Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isChangingDimension()Z")
    })
    private boolean theBrine$letItPush(boolean anywhere) {
        return anywhere || ForceField.isMoving(this.player);
    }
}

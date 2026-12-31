package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import io.github.ashrielv.thebrine.client.metal.Shrinking;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a bubble closes or opens, the ship in it gets smaller or larger with it. */
@Mixin(value = ClientSubLevel.class, remap = false)
abstract class ShrinkingMixin {
    @Shadow
    @Final
    private Pose3d renderPose;

    @Inject(method = "renderPose(F)Ldev/ryanhcode/sable/companion/math/Pose3dc;", at = @At("TAIL"))
    private void theBrine$shrink(float partialTick, CallbackInfoReturnable<Pose3dc> info) {
        Shrinking.shrink((ClientSubLevel) (Object) this, this.renderPose, partialTick);
    }
}

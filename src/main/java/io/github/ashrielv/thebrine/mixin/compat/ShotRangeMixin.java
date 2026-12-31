package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.compat.tether.Chase;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Whoever looks after a shot sees it for as long as it is within their view distance, and not only close to them. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class ShotRangeMixin {
    @Shadow
    @Final
    Entity entity;

    @ModifyReturnValue(method = "getEffectiveRange", at = @At("RETURN"))
    private int theBrine$see(int range) {
        return Chase.isWatched(this.entity) ? Integer.MAX_VALUE : range;
    }
}

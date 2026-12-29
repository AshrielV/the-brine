package io.github.ashrielv.thebrine.mixin.compat;

import dev.engine_room.flywheel.api.visualization.VisualEmbedding;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import org.joml.Matrix3f;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What Flywheel draws of a sub-level cannot fade, so it goes away halfway. The method is a part of Sable, which has to be in there first. */
@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage", priority = 1500, remap = false)
public abstract class FlywheelCloakMixin {
    @Dynamic("Added by Sable")
    @Inject(method = "sable$updateEmbeddingTransforms", at = @At("TAIL"), remap = false)
    private void the_brine$cloak(VisualizationContext context, ClientSubLevel ship, VisualEmbedding embedding, CallbackInfo info) {
        if (Cloaking.isHalfGone(Cloaking.of(ship.getUniqueId()))) embedding.transforms(Cloaking.away(), new Matrix3f());
    }
}

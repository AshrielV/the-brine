package io.github.ashrielv.thebrine.mixin.compat;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import dev.engine_room.flywheel.api.visualization.VisualEmbedding;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.AbstractEntityVisual;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import org.joml.Matrix3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for the contraptions on it. */
@Mixin(value = ContraptionVisual.class, priority = 1500, remap = false)
public abstract class ContraptionCloakMixin<E extends AbstractContraptionEntity> extends AbstractEntityVisual<E> {
    @Shadow
    @Final
    protected VisualEmbedding embedding;

    private ContraptionCloakMixin(VisualizationContext context, E entity, float partialTick) {
        super(context, entity, partialTick);
    }

    @Inject(method = "setEmbeddingMatrices", at = @At("TAIL"))
    private void the_brine$cloak(float partialTick, CallbackInfo info) {
        if (Cloaking.isHalfGone(Cloaking.of(this.entity))) this.embedding.transforms(Cloaking.away(), new Matrix3f());
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everybody aboard fades together with the sub-level. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityCloakMixin {
    @Unique
    private boolean the_brine$fades;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void the_brine$cloak(Entity entity, double x, double y, double z, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        float gone = Cloaking.of(entity);
        if (gone <= 0) return;
        if (Cloaking.isGone(gone)) info.cancel();
        else if (!this.the_brine$fades && buffers instanceof MultiBufferSource.BufferSource source) {
            source.endBatch();
            Cloaking.begin(gone);
            this.the_brine$fades = true;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void the_brine$uncloak(Entity entity, double x, double y, double z, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        if (!this.the_brine$fades) return;
        this.the_brine$fades = false;
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
        Cloaking.end();
    }
}

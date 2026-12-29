package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The blocks of a sub-level fade. */
@Mixin(value = VanillaChunkedSubLevelRenderData.class, remap = false)
public abstract class ShipBlocksCloakMixin {
    @Shadow
    @Final
    private ClientSubLevel subLevel;

    @Inject(method = "renderChunkedSubLevel", at = @At("HEAD"))
    private void the_brine$cloak(RenderType layer, ShaderInstance shader, Matrix4f view, double x, double y, double z, CallbackInfo info) {
        Cloaking.apply(shader, Cloaking.of(this.subLevel.getUniqueId()));
    }

    @Inject(method = "renderChunkedSubLevel", at = @At("TAIL"))
    private void the_brine$uncloak(RenderType layer, ShaderInstance shader, Matrix4f view, double x, double y, double z, CallbackInfo info) {
        Cloaking.apply(shader, 0);
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerRenderer;
import io.github.ashrielv.thebrine.compat.create.GreenFire;
import io.github.ashrielv.thebrine.compat.create.Irradiated;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The fire of an irradiated blaze burner is green. This is for when Flywheel does not draw it, see {@link BurnerVisualMixin}. */
@Mixin(value = BlazeBurnerRenderer.class, remap = false)
abstract class BurnerRendererMixin {
    /** Only while one of those is drawn. */
    @Unique
    private static boolean theBrine$green;

    @WrapMethod(method = "renderSafe(Lcom/simibubi/create/content/processing/burner/BlazeBurnerBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", require = 0)
    private void theBrine$look(BlazeBurnerBlockEntity burner, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        theBrine$green = ((Irradiated) burner).theBrine$isIrradiated();
        try {
            original.call(burner, partialTick, poseStack, buffers, light, overlay);
        } finally {
            theBrine$green = false;
        }
    }

    @ModifyExpressionValue(method = "renderShared", require = 0, at = @At(value = "FIELD", target = "Lcom/simibubi/create/AllSpriteShifts;SUPER_BURNER_FLAME:Lnet/createmod/catnip/render/SpriteShiftEntry;"))
    private static SpriteShiftEntry theBrine$burnGreen(SpriteShiftEntry usual) {
        return theBrine$green ? GreenFire.FLAME : usual;
    }

    /** Its head and its rods, but not its goggles or its hat. */
    @ModifyExpressionValue(method = "renderShared", require = 0, at = {
            @At(value = "INVOKE", ordinal = 0, target = "Lnet/createmod/catnip/render/CachedBuffers;partial(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/createmod/catnip/render/SuperByteBuffer;"),
            @At(value = "INVOKE", ordinal = 3, target = "Lnet/createmod/catnip/render/CachedBuffers;partial(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/createmod/catnip/render/SuperByteBuffer;"),
            @At(value = "INVOKE", ordinal = 4, target = "Lnet/createmod/catnip/render/CachedBuffers;partial(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/createmod/catnip/render/SuperByteBuffer;")})
    private static SuperByteBuffer theBrine$dye(SuperByteBuffer buffer) {
        return theBrine$green ? buffer.color(Irradiated.GREEN) : buffer;
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import io.github.ashrielv.thebrine.compat.Cloaks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whatever moves on the blocks of a sub-level fades together with them. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCloakMixin {
    @WrapOperation(method = "setupAndRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private static <T extends BlockEntity> void the_brine$cloak(BlockEntityRenderer<T> renderer, T entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        SubLevelAccess ship = Cloaks.isIdle() || entity.getLevel() == null ? null : SableCompanion.INSTANCE.getContaining(entity.getLevel(), entity.getBlockPos());
        float gone = ship == null ? 0 : Cloaking.of(ship.getUniqueId());
        if (Cloaking.isGone(gone)) return;
        boolean fades = gone > 0 && buffers instanceof MultiBufferSource.BufferSource;
        if (fades) {
            ((MultiBufferSource.BufferSource) buffers).endBatch();
            Cloaking.begin(gone);
        }
        original.call(renderer, entity, partialTick, pose, buffers, light, overlay);
        if (fades) {
            ((MultiBufferSource.BufferSource) buffers).endBatch();
            Cloaking.end();
        }
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** A block of a contraption that ends up where there is no room for it drops, but without what was in it. That would be the end of the blaze in a pylon. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.Contraption")
abstract class ContraptionMixin {
    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void theBrine$keepBlaze(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity nothing, Operation<Void> drop, @Local StructureTemplate.StructureBlockInfo block) {
        BlockEntity cell = nothing == null && block.nbt() != null && state.getBlock() instanceof BlazePylon ? BlockEntity.loadStatic(pos, state, block.nbt().copy(), level.registryAccess()) : nothing;
        drop.call(state, level, pos, cell);
    }
}

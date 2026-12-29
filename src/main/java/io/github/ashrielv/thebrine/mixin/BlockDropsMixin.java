package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rails, wires and many others that have lost their hold drop and vanish on their own, without breaking like the rest. */
@Mixin(Block.class)
abstract class BlockDropsMixin {
    @Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"), cancellable = true)
    private static void theBrine$keep(BlockState state, Level level, BlockPos pos, CallbackInfo info) {
        if (Breakage.keepDrops(level, pos, state, null)) info.cancel();
    }

    @Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V", at = @At("HEAD"), cancellable = true)
    private static void theBrine$keep(BlockState state, LevelAccessor level, BlockPos pos, @Nullable BlockEntity entity, CallbackInfo info) {
        if (Breakage.keepDrops(level, pos, state, entity)) info.cancel();
    }
}

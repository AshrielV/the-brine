package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The beam of a Tremorzilla, and its feet, take most blocks away without dropping them. Those that do drop come through the game. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.TremorzillaEntity")
abstract class TremorzillaMixin {
    @Unique
    private static final ResourceLocation theBrine$BOMB = ResourceLocation.fromNamespaceAndPath("alexscaves", "nuclear_bomb");

    @WrapOperation(method = "breakBlocksAround", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;onBlockExploded(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;)V"))
    private void theBrine$spareFromBeam(BlockState state, Level level, BlockPos pos, Explosion explosion, Operation<Void> original) {
        // The beam sets off a bomb in any case, and there must not be two of them then.
        if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(theBrine$BOMB) || !Breakage.prevent(level, pos)) original.call(state, level, pos, explosion);
    }

    @WrapOperation(method = "breakBlocksInBoundingBox", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean theBrine$spareFromFeet(Level level, BlockPos pos, BlockState air, Operation<Boolean> original) {
        return !Breakage.prevent(level, pos) && original.call(level, pos, air);
    }
}

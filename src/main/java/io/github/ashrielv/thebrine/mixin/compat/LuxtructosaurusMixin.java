package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** A Luxtructosaurus runs through walls and splits the ground, mostly without dropping anything. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.LuxtructosaurusEntity")
abstract class LuxtructosaurusMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    private boolean theBrine$spareWall(Level level, BlockPos pos, boolean drops, @Nullable Entity breaker, Operation<Boolean> original) {
        // The game asks about those that drop.
        return (drops || !Breakage.prevent(level, pos)) && original.call(level, pos, drops, breaker);
    }

    @WrapOperation(method = "placeFissureBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean theBrine$spareGround(Level level, BlockPos pos, boolean drops, Operation<Boolean> original) {
        return (drops || !Breakage.prevent(level, pos)) && original.call(level, pos, drops);
    }

    @WrapOperation(method = "placeFissureBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean theBrine$spareBottom(Level level, BlockPos pos, BlockState magma, Operation<Boolean> original) {
        return !Breakage.prevent(level, pos) && original.call(level, pos, magma);
    }
}

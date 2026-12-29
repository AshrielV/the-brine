package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** The drills and saws of Create. If there is a player behind it, the game asks about that anyway. */
@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.utility.BlockHelper")
abstract class MachineBreakageMixin {
    @Inject(method = "destroyBlockAs", at = @At("HEAD"), cancellable = true)
    private static void theBrine$spareBlock(Level level, BlockPos pos, @Nullable Player player, ItemStack tool, float chance, Consumer<ItemStack> drops, CallbackInfo info) {
        if (player == null && Breakage.prevent(level, pos)) info.cancel();
    }
}

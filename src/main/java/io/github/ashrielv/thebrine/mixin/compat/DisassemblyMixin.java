package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import io.github.ashrielv.thebrine.compat.Stowage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same as {@link AssemblerMixin} for whatever else takes sub-levels apart, such as swivel bearings and merging glue. */
@Mixin(value = SimAssemblyHelper.class, remap = false)
abstract class DisassemblyMixin {
    @Inject(method = "disassembleSubLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private static void theBrine$refuse(Level level, SubLevel ship, BlockPos anchor, BlockPos goal, Rotation rotation, boolean sound, CallbackInfo info) {
        if (Stowage.hasBubble(ship)) info.cancel();
    }
}

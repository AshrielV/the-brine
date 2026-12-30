package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whenever blocks become a part of a sub-level, or of another one, or of the world again, copper blazes in pylons have to hear of it: the containers that they carry fluids to are somewhere else now. */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
abstract class MovedBlocksMixin {
    @Inject(method = "moveBlocks", at = @At("HEAD"), require = 0)
    private static void theBrine$tell(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo info) {
        if (transform.getLevel() == level) Cupbearers.follow(level, blocks, transform::apply);
    }
}

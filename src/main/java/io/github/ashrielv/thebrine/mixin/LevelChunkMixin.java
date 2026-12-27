package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.data.Attached;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    /** What world generation has remembered goes on to the chunk that it was making. */
    @Inject(method = "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V", at = @At("RETURN"))
    private void theBrine$inherit(ServerLevel level, ProtoChunk made, @Nullable LevelChunk.PostLoadProcessor loader, CallbackInfo info) {
        ((Attached.Holder) this).theBrine$attach(((Attached.Holder) made).theBrine$attached(false));
    }
}

package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.data.Attached;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Chunks remember what our mobs have to know about them. */
@Mixin(ChunkAccess.class)
abstract class ChunkAccessMixin implements Attached.Holder {
    @Unique
    @Nullable
    private Attached theBrine$attached;

    @Override
    @Nullable
    public Attached theBrine$attached(boolean needed) {
        // Chunks that are done pretend not to be when their neighbors are still being made.
        if ((Object) this instanceof ImposterProtoChunk imposter) return ((Attached.Holder) imposter.getWrapped()).theBrine$attached(needed);
        if (this.theBrine$attached == null && needed) this.theBrine$attached = new Attached();
        return this.theBrine$attached;
    }

    @Override
    public void theBrine$attach(@Nullable Attached attached) {
        this.theBrine$attached = attached;
    }
}

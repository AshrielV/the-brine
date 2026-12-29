package io.github.ashrielv.thebrine.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whoever is held up by the wind does not fly by themselves. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface HangTimeAccessor {
    @Accessor("aboveGroundTickCount")
    void the_brine$setHangTime(int ticks);
}

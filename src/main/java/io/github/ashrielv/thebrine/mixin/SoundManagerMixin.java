package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.client.music.Jukeboxes;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells when music stands still. That is not the same as a paused game, as the music goes on behind some of the screens that pause it. */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin {
    @Inject(method = "pause", at = @At("HEAD"))
    private void theBrine$stopTheBeat(CallbackInfo info) {
        Jukeboxes.pause();
    }

    @Inject(method = "resume", at = @At("HEAD"))
    private void theBrine$goOn(CallbackInfo info) {
        Jukeboxes.resume();
    }
}

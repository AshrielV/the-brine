package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.metal.Breakage;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mines, volcanoes and frostmint of Alex's Caves have explosions of their own, which the game does not know about. This is before they drop anything. */
@Pseudo
@Mixin(targets = {"com.github.alexmodguy.alexscaves.server.entity.util.MineExplosion", "com.github.alexmodguy.alexscaves.server.entity.util.TephraExplosion", "com.github.alexmodguy.alexscaves.server.entity.util.FrostmintExplosion"})
abstract class CaveExplosionMixin {
    @Shadow(remap = false)
    @Final
    private Level level;
    @Shadow(remap = false)
    @Final
    private ObjectArrayList<BlockPos> toBlow;

    @Shadow(remap = false)
    public abstract boolean interactsWithBlocks();

    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void theBrine$spareBlocks(boolean particles, CallbackInfo info) {
        if (this.interactsWithBlocks()) this.toBlow.removeIf(pos -> Breakage.prevent(this.level, pos));
    }
}

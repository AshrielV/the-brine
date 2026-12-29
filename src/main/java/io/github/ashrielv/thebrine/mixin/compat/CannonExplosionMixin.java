package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.metal.Cover;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before the shells of Create Big Cannons destroy anything, they crack and scorch the blocks around them. Those behind a wall of force stay as they are. */
@Pseudo
@Mixin(targets = {"rbasamoyai.createbigcannons.munitions.ShellExplosion", "rbasamoyai.createbigcannons.munitions.ImpactExplosion", "rbasamoyai.createbigcannons.munitions.big_cannon.mortar_stone.MortarStoneExplosion"})
abstract class CannonExplosionMixin {
    @Unique
    @Nullable
    private Cover theBrine$cover;

    @Inject(method = "editBlock", at = @At("HEAD"), cancellable = true)
    private void theBrine$spare(Level level, BlockPos pos, BlockState state, FluidState fluid, float power, CallbackInfo info) {
        if (!(level instanceof ServerLevel server)) return;
        Explosion self = (Explosion) (Object) this;
        if (this.theBrine$cover == null) this.theBrine$cover = new Cover(server, self.center(), self.radius(), true);
        if (this.theBrine$cover.covers(pos)) info.cancel();
    }
}

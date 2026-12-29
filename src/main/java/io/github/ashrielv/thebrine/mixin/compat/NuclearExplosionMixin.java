package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.Cover;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The bomb of Alex's Caves digs its crater without asking anybody. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.item.NuclearExplosionEntity")
abstract class NuclearExplosionMixin {
    @Unique
    @Nullable
    private Cover theBrine$cover;

    @ModifyExpressionValue(method = "removeChunk", at = @At(value = "INVOKE", target = "Lcom/github/alexmodguy/alexscaves/server/entity/item/NuclearExplosionEntity;isDestroyable(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean theBrine$spare(boolean fragile, int radius, @Local(ordinal = 0) BlockPos.MutableBlockPos carve) {
        Entity self = (Entity) (Object) this;
        if (!fragile || !(self.level() instanceof ServerLevel level)) return fragile;
        if (this.theBrine$cover == null) this.theBrine$cover = new Cover(level, self.position(), radius, false);
        return !this.theBrine$cover.covers(carve) && !Breakage.prevent(level, carve);
    }
}

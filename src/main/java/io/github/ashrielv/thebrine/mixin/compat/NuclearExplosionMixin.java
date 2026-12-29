package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.Cover;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The bomb of Alex's Caves digs its crater without asking anybody. It goes over it several times, but that is all the same blow. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.item.NuclearExplosionEntity")
abstract class NuclearExplosionMixin {
    @Unique
    @Nullable
    private Cover theBrine$cover;
    @Unique
    private final LongSet theBrine$spared = new LongOpenHashSet();

    @ModifyExpressionValue(method = "removeChunk", at = @At(value = "INVOKE", target = "Lcom/github/alexmodguy/alexscaves/server/entity/item/NuclearExplosionEntity;isDestroyable(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean theBrine$spare(boolean fragile, int radius, @Local(ordinal = 0) BlockPos.MutableBlockPos carve) {
        Entity self = (Entity) (Object) this;
        if (!fragile || !(self.level() instanceof ServerLevel level)) return fragile;
        if (this.theBrine$cover == null) this.theBrine$cover = new Cover(level, self.position(), radius, false);
        if (this.theBrine$cover.covers(carve) || this.theBrine$spared.contains(carve.asLong())) return false;
        if (!Breakage.prevent(level, carve)) return true;
        this.theBrine$spared.add(carve.asLong());
        return false;
    }
}

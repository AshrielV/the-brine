package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The big sauropods of Alex's Caves turn the ground below their feet into rubble that flies away. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.SauropodBaseEntity")
abstract class SauropodMixin {
    /** The last thing they look at is how tough a block may be. Then nothing is soft enough. */
    @ModifyExpressionValue(method = "crushBlocksInRing", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"))
    private int theBrine$spareGround(int toughest, @Local BlockPos.MutableBlockPos pos, @Local BlockState state) {
        return state.getBlock().getExplosionResistance() <= toughest && Breakage.prevent(((Entity) (Object) this).level(), pos) ? -1 : toughest;
    }
}

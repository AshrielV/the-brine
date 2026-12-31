package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import io.github.ashrielv.thebrine.deck.EnchantedBubble;
import io.github.ashrielv.thebrine.compat.Stowage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** An enchanted bubble weighs as much as what is in it lets it weigh. */
@Mixin(value = PhysicsBlockPropertyHelper.class, remap = false)
abstract class BubbleMassMixin {
    @ModifyReturnValue(method = "getMass", at = @At("RETURN"))
    private static double theBrine$weigh(double usual, BlockGetter level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof EnchantedBubble ? Stowage.mass(level, pos) : usual;
    }
}

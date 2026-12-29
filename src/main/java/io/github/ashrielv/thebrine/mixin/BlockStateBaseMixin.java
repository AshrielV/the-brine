package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Whoever wants to know what drops out of a block may hand that out, so nobody else can save the block after that. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
    @Inject(method = "getDrops", at = @At("HEAD"))
    private void theBrine$noteDrops(LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> info) {
        Breakage.noteDrops(params);
    }
}

package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The shells of Create Big Cannons go right through whatever is not strong enough to stop them, before they explode. */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile")
abstract class ShellMixin {
    /** The fourth thing that it wants to know about the block is whether that breaks. */
    @ModifyVariable(method = "calculateBlockPenetration", at = @At("STORE"), ordinal = 3)
    private boolean theBrine$spareBlock(boolean breaks, @Local(argsOnly = true) BlockHitResult hit) {
        return breaks && !Breakage.prevent(((Entity) (Object) this).level(), hit.getBlockPos());
    }
}

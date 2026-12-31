package io.github.ashrielv.thebrine.mixin.compat;

import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import io.github.ashrielv.thebrine.compat.Stowage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A physics assembler does not put a sub-level back into the world that has an enchanted bubble on it, and says why. */
@Mixin(value = PhysicsAssemblerBlockEntity.class, remap = false)
abstract class AssemblerMixin {
    @Inject(method = "throwDisassemblyExceptions", at = @At("HEAD"), require = 0)
    private void theBrine$refuse(ServerSubLevel ship, CallbackInfo info) throws AssemblyException {
        if (Stowage.hasBubble(ship)) throw new AssemblyException(Component.translatable("the_brine.wand.assembler"));
    }
}

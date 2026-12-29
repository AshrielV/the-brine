package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever holds a schematic can still click on the pylon that it is for, as on a schematicannon. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.schematics.client.SchematicHandler")
abstract class SchematicHandlerMixin {
    @Inject(method = "onMouseInput", at = @At("HEAD"), cancellable = true)
    private void theBrine$leavePylons(int button, boolean pressed, CallbackInfoReturnable<Boolean> info) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit)) return;
        Pylon pylon = Pylon.at(minecraft.level, hit.getBlockPos());
        if (pylon != null && pylon.job() instanceof Mason) info.setReturnValue(false);
    }
}

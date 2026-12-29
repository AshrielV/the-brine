package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.metal.Breakage;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BreakDoorGoal.class)
abstract class BreakDoorGoalMixin extends DoorInteractGoal {
    private BreakDoorGoalMixin(Mob mob) {
        super(mob);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"), cancellable = true)
    private void theBrine$spareBlock(CallbackInfo info) {
        if (Breakage.prevent(this.mob.level(), this.doorPos)) info.cancel();
    }
}

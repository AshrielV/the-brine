package io.github.ashrielv.thebrine.mixin.compat;

import dev.xkmc.modulargolems.content.capability.GolemConfigEntry;
import dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity;
import dev.xkmc.modulargolems.content.entity.mode.GolemModes;
import io.github.ashrielv.thebrine.compat.Golems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A golem that gets a card with the patrol of a bronze pylon sets out right away. Usually somebody would have to tell it to patrol as well. */
@Mixin(value = AbstractGolemEntity.class, remap = false)
abstract class GolemCardMixin {
    @Inject(method = "setConfigCard", at = @At("TAIL"))
    private void theBrine$setOut(UUID owner, int color, CallbackInfo info) {
        AbstractGolemEntity<?, ?> golem = (AbstractGolemEntity<?, ?>) (Object) this;
        if (owner == null || golem.level().isClientSide) return;
        GolemConfigEntry entry = golem.getConfigEntry(null);
        if (entry != null && Golems.rounds(((Golems.Paths) entry.pathConfig).the_brine$paths()) != null) golem.setMode(GolemModes.ROUTE.getID(), BlockPos.ZERO);
    }
}

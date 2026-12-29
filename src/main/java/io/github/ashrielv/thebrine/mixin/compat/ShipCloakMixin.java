package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.FancySubLevelRenderDispatcher;
import dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher;
import io.github.ashrielv.thebrine.client.metal.Cloaking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sub-levels that are gone are not drawn. */
@Mixin(value = {VanillaSubLevelRenderDispatcher.class, FancySubLevelRenderDispatcher.class}, remap = false)
public abstract class ShipCloakMixin {
    @ModifyVariable(method = {"renderSectionLayer", "renderBlockEntities"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Iterable<ClientSubLevel> the_brine$cloak(Iterable<ClientSubLevel> ships) {
        return Cloaking.seen(ships, ClientSubLevel::getUniqueId, true);
    }

    /** Those of a single block cannot fade. */
    @ModifyVariable(method = "renderAfterSections", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Iterable<ClientSubLevel> the_brine$cloakSingle(Iterable<ClientSubLevel> ships) {
        return Cloaking.seen(ships, ClientSubLevel::getUniqueId, false);
    }
}

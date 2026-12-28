package io.github.ashrielv.thebrine.mixin.compat.cruor;

import io.github.ashrielv.thebrine.compat.GlowingBlood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** What is on a weapon. Different kinds of blood mix there. */
@Mixin(targets = "com.raiiiden.cruor.client.body.GearBlood$Blood", remap = false)
abstract class CoatMixin implements GlowingBlood.Coat {
    @Shadow
    int color, dried;

    @Override
    public boolean theBrine$glows() {
        return GlowingBlood.glows(this.color, this.dried);
    }
}

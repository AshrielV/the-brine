package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.NickelBlaze;
import io.redspace.irons_artifice.entity.Bullet;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bullets of a nickel blaze pass its friends by, as everything else does that it shoots. */
@Mixin(value = Bullet.class, remap = false)
abstract class BulletMixin {
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean theBrine$passFriends(boolean hits, Entity entity) {
        return hits && !(((Bullet) (Object) this).getOwner() instanceof NickelBlaze blaze && blaze.passesBy(entity));
    }
}

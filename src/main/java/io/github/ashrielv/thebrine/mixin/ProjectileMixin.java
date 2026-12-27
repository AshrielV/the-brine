package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.ForceField;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What friends shoot flies through walls of force. */
@Mixin(Projectile.class)
abstract class ProjectileMixin {
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean theBrine$passThrough(boolean hits, Entity other) {
        return hits && !(other instanceof ForceField field && !field.stops((Entity) (Object) this));
    }
}

package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketInvoker {
    /** Whether it pulls somebody along who glides. */
    @Invoker("isAttachedToEntity")
    boolean theBrine$isAttached();
}

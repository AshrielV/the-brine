package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Projectile.class)
public interface ProjectileInvoker {
    @Invoker("onHitEntity")
    void theBrine$hitEntity(EntityHitResult hit);

    @Invoker("canHitEntity")
    boolean theBrine$canHit(Entity target);
}

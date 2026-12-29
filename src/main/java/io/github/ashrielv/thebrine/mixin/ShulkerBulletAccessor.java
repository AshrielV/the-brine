package io.github.ashrielv.thebrine.mixin;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** They follow somebody, so it takes more than a blow to send one back. */
@Mixin(ShulkerBullet.class)
public interface ShulkerBulletAccessor {
    @Accessor("finalTarget")
    void the_brine$setTarget(@Nullable Entity target);

    @Invoker("selectNextMoveDirection")
    void the_brine$turn(@Nullable Direction.Axis not);
}

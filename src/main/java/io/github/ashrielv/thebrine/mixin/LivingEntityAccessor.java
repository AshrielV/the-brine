package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    /** For how many more ticks a player gets the credit. */
    @Accessor("lastHurtByPlayerTime")
    void theBrine$setLastHurtByPlayerTime(int ticks);
}

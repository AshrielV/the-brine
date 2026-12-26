package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain does not hurt a tamed blaze, as little as it hurts the Flicker that it grew from. Water still does. */
@Mixin(Blaze.class)
abstract class BlazeMixin extends Monster {
    private BlazeMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @ModifyReturnValue(method = "isSensitiveToWater", at = @At("RETURN"))
    private boolean theBrine$bearRain(boolean sensitive) {
        return sensitive && (Bond.of(this) == null || this.isInWaterOrBubble() || !this.isInWaterRainOrBubble());
    }

    /** The smoke of a blaze would hide what the metal ones do with their rods, so they only get a little of it. */
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean thinSmoke(Level level, ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd) {
        return !((Object) this instanceof MetalBlaze blaze) || blaze.getRandom().nextInt(blaze instanceof ZincBlaze zinc && zinc.isCaging() ? 2 : 16) == 0 && blaze.smolders() && !blaze.isInWater();
    }
}

package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.Drench;
import io.github.ashrielv.thebrine.metal.ForceField;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever is drenched is in that fluid, as far as the game is concerned. */
@Mixin(Entity.class)
abstract class EntityMixin {
    @Shadow
    private Level level;

    @Shadow
    protected abstract void setFluidTypeHeight(FluidType type, double height);

    @Shadow
    public abstract double getFluidTypeHeight(FluidType type);

    @Shadow
    protected abstract void onInsideBlock(BlockState state);

    @Shadow
    public abstract BlockPos blockPosition();

    @Shadow
    public abstract boolean isAlive();

    @Shadow
    public abstract float getBbHeight();

    /** Walls of force are only in the way of some. */
    @ModifyReturnValue(method = "canCollideWith", at = @At("RETURN"))
    private boolean theBrine$passThrough(boolean collides, Entity other) {
        return collides && !(other instanceof ForceField field && !field.stops((Entity) (Object) this));
    }

    /** The game has just measured how deep they are in every fluid around them. Everything else follows from that: burning, going out, getting hurt by water. */
    @Inject(method = "updateFluidHeightAndDoFluidPushing(Lnet/minecraft/tags/TagKey;D)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;updateFluidHeightAndDoFluidPushing()V", shift = At.Shift.AFTER))
    private void theBrine$standInStream(TagKey<Fluid> tag, double scale, CallbackInfoReturnable<Boolean> info) {
        FluidState drenched = Drench.on((Entity) (Object) this);
        if (drenched == null || drenched.getFluidType().isAir()) return;
        FluidType type = drenched.getFluidType();
        this.setFluidTypeHeight(type, Math.max(this.getFluidTypeHeight(type), this.getBbHeight() * 0.6));
    }

    /** Many fluids do what they do in the way blocks do it to those inside of them. */
    @Inject(method = "tryCheckInsideBlocks", at = @At("TAIL"))
    private void theBrine$touchStream(CallbackInfo info) {
        FluidState drenched = Drench.on((Entity) (Object) this);
        if (drenched == null || !this.isAlive()) return;
        BlockState block = drenched.createLegacyBlock();
        if (block.isAir()) return;
        block.entityInside(this.level, this.blockPosition(), (Entity) (Object) this);
        this.onInsideBlock(block);
    }
}

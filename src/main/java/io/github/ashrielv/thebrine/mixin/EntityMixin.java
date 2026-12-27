package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.data.Attached;
import io.github.ashrielv.thebrine.metal.Drench;
import io.github.ashrielv.thebrine.metal.ForceField;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever is drenched is in that fluid, as far as the game is concerned. */
@Mixin(Entity.class)
abstract class EntityMixin implements Attached.Holder {
    @Unique
    @Nullable
    private Attached theBrine$attached;

    @Override
    @Nullable
    public Attached theBrine$attached(boolean needed) {
        if (this.theBrine$attached == null && needed) this.theBrine$attached = new Attached();
        return this.theBrine$attached;
    }

    @Override
    public void theBrine$attach(@Nullable Attached attached) {
        this.theBrine$attached = attached;
    }

    @Inject(method = "saveWithoutId", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void theBrine$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> info) {
        Attached.save(this, tag);
    }

    /** First of all, as everything else that gets loaded may ask for it. */
    @Inject(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void theBrine$load(CompoundTag tag, CallbackInfo info) {
        Attached.load(this, tag);
    }

    @Shadow
    private Level level;

    @Shadow(remap = false)
    protected abstract void setFluidTypeHeight(FluidType type, double height);

    @Shadow(remap = false)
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
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;updateFluidHeightAndDoFluidPushing()V", remap = false, shift = At.Shift.AFTER))
    private void theBrine$standInStream(TagKey<Fluid> tag, double scale, CallbackInfoReturnable<Boolean> info) {
        FluidState drenched = Drench.on((Entity) (Object) this);
        if (drenched == null || drenched.getFluidType().isAir()) return;
        FluidType type = drenched.getFluidType();
        this.setFluidTypeHeight(type, Math.max(this.getFluidTypeHeight(type), this.getBbHeight() * 0.6));
    }

    /** Many fluids do what they do in the way blocks do it to those inside of them. */
    @Inject(method = "checkInsideBlocks", at = @At("TAIL"))
    private void theBrine$touchStream(CallbackInfo info) {
        FluidState drenched = Drench.on((Entity) (Object) this);
        if (drenched == null || !this.isAlive()) return;
        BlockState block = drenched.createLegacyBlock();
        if (block.isAir()) return;
        block.entityInside(this.level, this.blockPosition(), (Entity) (Object) this);
        this.onInsideBlock(block);
    }
}

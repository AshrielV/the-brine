package io.github.ashrielv.thebrine.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity.FuelType;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import io.github.ashrielv.thebrine.compat.create.Irradiated;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Thrift;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A blaze burner that the beam of a uranium blaze has hit is superheated for a while. After that it goes on with its own fuel where it has stopped. */
@Mixin(value = BlazeBurnerBlockEntity.class, remap = false)
abstract class BurnerMixin extends SmartBlockEntity implements Irradiated, Thrift.Own {
    @Unique
    private static final String THE_BRINE$TICKS = "TheBrineIrradiated", THE_BRINE$BEFORE = "TheBrineHeatBefore";
    @Shadow
    public boolean isCreative;
    @Shadow
    protected int remainingBurnTime;
    /** How much longer that lasts. Clients only know whether there is anything left. */
    @Unique
    private int theBrine$irradiated;
    /** How hot it has been before that. A creative one has nothing else to tell. */
    @Unique
    private HeatLevel theBrine$before = HeatLevel.SMOULDERING;

    private BurnerMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract HeatLevel getHeatLevelFromBlock();

    @Shadow
    protected abstract HeatLevel getHeatLevel();

    @Shadow
    protected abstract void setBlockHeat(HeatLevel heat);

    @Override
    public void theBrine$irradiate(int ticks) {
        boolean news = this.theBrine$irradiated <= 0;
        if (news) this.theBrine$before = this.getHeatLevelFromBlock();
        this.theBrine$irradiated = ticks;
        this.setBlockHeat(HeatLevel.SEETHING);
        // It may have been that hot already, but it did not look like this.
        if (news) this.notifyUpdate();
        else this.setChanged();
    }

    @Override
    public int theBrine$irradiation() {
        return this.theBrine$irradiated;
    }

    @Override
    public boolean theBrine$isIrradiated() {
        return this.theBrine$irradiated > 0;
    }

    @Inject(method = "tick", require = 0, cancellable = true, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;tick()V", shift = At.Shift.AFTER))
    private void theBrine$glow(CallbackInfo info) {
        if (this.theBrine$irradiated <= 0 || this.level == null || this.level.isClientSide) return;
        info.cancel();
        // That of the uranium lasts longer with the help of an iron blaze as well.
        if (Thrift.rests(this)) return;
        if (--this.theBrine$irradiated > 0) {
            this.setBlockHeat(HeatLevel.SEETHING);
            return;
        }
        this.setBlockHeat(this.isCreative ? this.theBrine$before : this.getHeatLevel());
        this.notifyUpdate();
    }

    /** An iron blaze makes its own fuel last longer. */
    @Inject(method = "tick", require = 0, at = @At("HEAD"))
    private void theBrine$rest(CallbackInfo info) {
        if (this.remainingBurnTime > 0 && this.theBrine$irradiated <= 0 && Thrift.rests(this)) this.remainingBurnTime++;
    }

    /** New fuel makes no difference for now. */
    @ModifyReturnValue(method = "getHeatLevel", require = 0, at = @At("RETURN"))
    private HeatLevel theBrine$stayHot(HeatLevel usual) {
        return this.theBrine$irradiated > 0 ? HeatLevel.SEETHING : usual;
    }

    /** Whoever shows how long a burner still burns, such as Jade Addons, means the fire that one can see. */
    @ModifyReturnValue(method = "getActiveFuel", require = 0, at = @At("RETURN"))
    private FuelType theBrine$showFuel(FuelType usual) {
        return this.theBrine$irradiated > 0 ? FuelType.SPECIAL : usual;
    }

    @ModifyReturnValue(method = "getRemainingBurnTime", require = 0, at = @At("RETURN"))
    private int theBrine$showTime(int usual) {
        return this.theBrine$irradiated > 0 ? this.theBrine$irradiated : usual;
    }

    @ModifyArg(method = "spawnParticles", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private ParticleOptions theBrine$burnGreen(ParticleOptions usual) {
        return this.theBrine$irradiated > 0 && usual == ParticleTypes.SOUL_FIRE_FLAME ? Glint.flame(Metal.URANIUM, 0.9F) : usual;
    }

    @Inject(method = "write", require = 0, at = @At("TAIL"))
    private void theBrine$write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo info) {
        if (this.theBrine$irradiated <= 0) return;
        tag.putInt(THE_BRINE$TICKS, this.theBrine$irradiated);
        tag.putInt(THE_BRINE$BEFORE, this.theBrine$before.ordinal());
    }

    @Inject(method = "read", require = 0, at = @At("TAIL"))
    private void theBrine$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo info) {
        this.theBrine$irradiated = tag.getInt(THE_BRINE$TICKS);
        HeatLevel[] all = HeatLevel.values();
        this.theBrine$before = all[Math.clamp(tag.getInt(THE_BRINE$BEFORE), 0, all.length - 1)];
    }
}

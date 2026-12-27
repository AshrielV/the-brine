package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ashrielv.thebrine.metal.TrialMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.Optional;

@Mixin(TrialSpawner.class)
abstract class TrialSpawnerMixin {
    @Shadow
    @Final
    private TrialSpawnerData data;
    /** Whether it is in a trial chamber, once somebody has looked. */
    @Unique
    @Nullable
    private Boolean the_brine$wild;
    /** Who lives in it now, what that means, and for which kind of trial that is true. */
    @Unique
    @Nullable
    private EntityType<?> the_brine$tenant;
    @Unique
    @Nullable
    private TrialSpawnerConfig the_brine$config;
    @Unique
    private boolean the_brine$ominous;

    @Shadow
    public abstract TrialSpawnerConfig getNormalConfig();

    @Shadow
    public abstract TrialSpawnerConfig getOminousConfig();

    @Shadow
    public abstract void markUpdated();

    /** Settings and tags do not change often, so once a second is enough. */
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void the_brine$moveIn(ServerLevel level, BlockPos pos, boolean ominous, CallbackInfo info) {
        if (this.the_brine$wild != null && ominous == this.the_brine$ominous && level.getGameTime() % 20 != 0) return;
        this.the_brine$look(level, pos, ominous);
        if (!this.the_brine$wild) return;
        // It may have made up its mind before that.
        TrialSpawnerDataAccessor data = (TrialSpawnerDataAccessor) this.data;
        SpawnData next = data.the_brine$nextSpawnData().orElse(null);
        if (next == null) return;
        EntityType<?> kind = TrialMobs.kind(next);
        if (this.the_brine$tenant == null ? !TrialMobs.isOurs(kind) : kind == this.the_brine$tenant) return;
        data.the_brine$setNextSpawnData(Optional.empty());
        this.markUpdated();
    }

    @Unique
    private void the_brine$look(ServerLevel level, BlockPos pos, boolean ominous) {
        if (this.the_brine$wild == null) this.the_brine$wild = TrialMobs.isWild(level, pos);
        this.the_brine$ominous = ominous;
        EntityType<?> tenant = this.the_brine$wild ? TrialMobs.tenant(level, pos, ominous) : null;
        this.the_brine$tenant = tenant;
        this.the_brine$config = tenant == null ? null : TrialMobs.config(ominous ? this.getOminousConfig() : this.getNormalConfig(), tenant, ominous);
    }

    /** It turns ominous in the middle of a tick. */
    @Inject(method = "applyOminous", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;resetAfterBecomingOminous(Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER))
    private void the_brine$callBlazes(ServerLevel level, BlockPos pos, CallbackInfo info) {
        this.the_brine$look(level, pos, true);
        if (this.the_brine$tenant != null) ((TrialSpawnerDataAccessor) this.data).the_brine$setNextSpawnData(Optional.empty());
    }

    @ModifyReturnValue(method = "getConfig", at = @At("RETURN"))
    private TrialSpawnerConfig the_brine$replace(TrialSpawnerConfig usual) {
        return this.the_brine$config == null ? usual : this.the_brine$config;
    }
}

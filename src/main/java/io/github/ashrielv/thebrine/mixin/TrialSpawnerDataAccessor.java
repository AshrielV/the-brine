package io.github.ashrielv.thebrine.mixin;

import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(TrialSpawnerData.class)
public interface TrialSpawnerDataAccessor {
    @Accessor("nextSpawnData")
    Optional<SpawnData> the_brine$nextSpawnData();

    @Accessor("nextSpawnData")
    void the_brine$setNextSpawnData(Optional<SpawnData> data);
}

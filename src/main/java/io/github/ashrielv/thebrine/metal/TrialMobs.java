package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Some of the trial spawners in trial chambers can be home to metal Flickers, and under a bad omen to a few blazes. That has to be turned on first.
 * Nothing of it is saved in the spawners, so they go back to their usual mobs when it is turned off.
 */
public final class TrialMobs {
    /** Those who may appear there. By default nobody who breaks, takes or places blocks, or sets something on fire. */
    public static final TagKey<EntityType<?>> FLICKERS = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("trial_flickers")), BLAZES = TagKey.create(Registries.ENTITY_TYPE, TheBrine.id("trial_blazes"));

    private TrialMobs() {
    }

    /** Whether this spawner is one of a trial chamber. Those that somebody has placed or set up are left alone. */
    public static boolean isWild(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.TRIAL_CHAMBERS);
        return structure != null && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }

    /** Who lives in this spawner instead of its usual mobs, or null if it keeps those. It is always the same kind, as with every other spawner. */
    @Nullable
    public static EntityType<?> tenant(ServerLevel level, BlockPos pos, boolean ominous) {
        if (!Config.TRIAL_FLICKERS.get()) return null;
        RandomSource random = RandomSource.create(level.getSeed() ^ pos.asLong() * 0x9E3779B97F4A7C15L);
        // The first numbers of similar seeds are too similar.
        for (int i = 0; i < 4; i++) random.nextInt();
        if (random.nextDouble() >= Config.TRIAL_FLICKER_CHANCE.get()) return null;
        List<EntityType<?>> all = BuiltInRegistries.ENTITY_TYPE.getTag(ominous ? BLAZES : FLICKERS).stream().flatMap(tag -> tag.stream()).<EntityType<?>>map(Holder::value)
                .sorted(Comparator.comparing(EntityType::getKey)).toList();
        return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
    }

    /** The same rewards as before for beating somebody else. */
    public static TrialSpawnerConfig config(TrialSpawnerConfig usual, EntityType<?> tenant, boolean ominous) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(tenant).toString());
        SpawnData data = new SpawnData(tag, Optional.empty(), Optional.empty());
        int total = (ominous ? Config.TRIAL_BLAZES : Config.TRIAL_FLICKERS_TOTAL).get();
        return new TrialSpawnerConfig(usual.spawnRange(), total, ominous ? 1 : 2, ominous ? 1 : 2, ominous ? 0.5F : 1, ominous ? 60 : 40, SimpleWeightedRandomList.single(data),
                usual.lootTablesToEject(), usual.itemsToDropWhenOminous());
    }

    /** Whether the next one that a spawner is going to spawn is one of ours. */
    @Nullable
    public static EntityType<?> kind(SpawnData data) {
        ResourceLocation id = ResourceLocation.tryParse(data.getEntityToSpawn().getString("id"));
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    public static boolean isOurs(@Nullable EntityType<?> type) {
        return type != null && EntityType.getKey(type).getNamespace().equals(TheBrine.MODID);
    }
}

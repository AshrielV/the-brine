package io.github.ashrielv.thebrine;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    public static final ModConfigSpec.IntValue WANDERING_RARITY;
    public static final ModConfigSpec.DoubleValue GUARDING_CHANCE;
    public static final ModConfigSpec.IntValue FLICKER_CAVE_RARITY, FLICKER_SURFACE_RARITY, SPARKLING_RARITY, SCORCHLING_RARITY;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        WANDERING_RARITY = builder
                .comment("Only one in this many attempts to spawn a wandering Brine succeeds. Higher is rarer.")
                .defineInRange("wanderingRarity", 200, 1, 100_000);
        GUARDING_CHANCE = builder
                .comment("The chance that a newly generated ocean ruin has a Brine guarding it.")
                .defineInRange("guardingChance", 0.15, 0, 1);
        FLICKER_CAVE_RARITY = builder
                .comment("Only one in this many attempts to spawn a Flicker in lava underground succeeds. Higher is rarer.")
                .defineInRange("flickerCaveRarity", 400, 1, 100_000);
        FLICKER_SURFACE_RARITY = builder
                .comment("The same for lava pools under the open sky. There are far fewer of those, so each needs a better chance.")
                .defineInRange("flickerSurfaceRarity", 10, 1, 100_000);
        SPARKLING_RARITY = builder
                .comment("Every fire has a chance of one in this many, about every 2 seconds, that a sparkling jumps out of it. Higher is rarer.")
                .defineInRange("sparklingRarity", 2500, 1, 10_000_000);
        SCORCHLING_RARITY = builder
                .comment("Only one in this many attempts to spawn a scorchling underground succeeds. Higher is rarer.")
                .defineInRange("scorchlingRarity", 1000, 1, 100_000);
        SPEC = builder.build();
    }

    private Config() {
    }
}

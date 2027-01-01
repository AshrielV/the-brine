package io.github.ashrielv.thebrine;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    public static final ModConfigSpec.IntValue WANDERING_RARITY;
    public static final ModConfigSpec.DoubleValue GUARDING_CHANCE;
    public static final ModConfigSpec.IntValue FLICKER_CAVE_RARITY, FLICKER_SURFACE_RARITY, SPARKLING_RARITY, SCORCHLING_RARITY;
    public static final ModConfigSpec.BooleanValue TRIAL_FLICKERS;
    public static final ModConfigSpec.DoubleValue TRIAL_FLICKER_CHANCE;
    public static final ModConfigSpec.IntValue TRIAL_FLICKERS_TOTAL, TRIAL_BLAZES;
    public static final ModConfigSpec.IntValue PYLON_FUEL;
    public static final ModConfigSpec.DoubleValue PYLON_GYROSCOPE, PYLON_GYROSCOPE_FUELED;
    public static final ModConfigSpec.DoubleValue PRISM_THRUST, PRISM_THRUST_FUELED, PRISM_BURST, PRISM_TELEPORT_COOLDOWN, PRISM_DASH_COOLDOWN, PRISM_TETHER, PRISM_TETHER_FUELED, TETHER_WEIGHT;
    public static final ModConfigSpec.IntValue PRISM_POWDER, COMBINERATOR;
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
                .comment("Every fire has a chance of one in this many, about every 2 seconds, that a sparkling jumps out of it, and a soul sparkling out of soul fire. Higher is rarer.")
                .defineInRange("sparklingRarity", 2500, 1, 10_000_000);
        SCORCHLING_RARITY = builder
                .comment("Only one in this many attempts to spawn a scorchling underground succeeds. Higher is rarer.")
                .defineInRange("scorchlingRarity", 1000, 1, 100_000);
        TRIAL_FLICKERS = builder
                .comment("Whether some of the trial spawners in trial chambers spawn metal Flickers, and a few metal blazes instead if somebody has a bad omen.",
                        "Which kinds that can be is up to the entity type tags the_brine:trial_flickers and the_brine:trial_blazes.")
                .define("flickersInTrialSpawners", false);
        TRIAL_FLICKER_CHANCE = builder
                .comment("The chance that such a trial spawner does that instead of what it usually does.")
                .defineInRange("trialSpawnerChance", 0.25, 0, 1);
        TRIAL_FLICKERS_TOTAL = builder
                .comment("How many Flickers one player has to beat there. Every other player adds 2.")
                .defineInRange("trialFlickers", 5, 1, 64);
        TRIAL_BLAZES = builder
                .comment("How many blazes one player has to beat there. Every other player adds 1.")
                .defineInRange("trialBlazes", 2, 1, 64);
        PYLON_FUEL = builder
                .comment("How many mB of molten metal, or lava, a fueled Blaze Pylon takes every 5 seconds.",
                        "With 5 an ingot of 90 mB lasts for 90 seconds. Use 8 if the ingots of your pack are 144 mB.")
                .defineInRange("pylonFuel", 5, 1, 1000);
        PYLON_GYROSCOPE = builder
                .comment("How hard a lead blaze in a pylon that always attacks keeps the axis of the pylon where it was when the sub-level of Sable was put together,",
                        "with a signal of 15: the torque for each radian per second. With a signal from the side it also turns the ship around that axis, twice as hard.",
                        "The heavier and wider the ship, the more it takes. 0 turns that off.")
                .defineInRange("leadGyroscope", 900, 0, 1_000_000.0);
        PYLON_GYROSCOPE_FUELED = builder
                .comment("The same for one that is fueled.")
                .defineInRange("leadGyroscopeFueled", 2700, 0, 1_000_000.0);
        PRISM_THRUST = builder
                .comment("How hard the jet of an iron blaze in a Blaze Prism pushes a sub-level of Sable, in pN. With 1 pN, a block of 1 kpg gets 1 m/s faster every second.")
                .defineInRange("ironPrismThrust", 300, 0, 1_000_000.0);
        PRISM_THRUST_FUELED = builder
                .comment("The same for one that is fueled.")
                .defineInRange("ironPrismThrustFueled", 600, 0, 1_000_000.0);
        PRISM_BURST = builder
                .comment("How hard the blow is with which a fueled one lets go of all that it has built up in 20 seconds without a signal, in pN for a second.")
                .defineInRange("ironPrismBurst", 6000, 0, 10_000_000.0);
        PRISM_TELEPORT_COOLDOWN = builder
                .comment("For how many seconds a fueled electrum blaze in a Blaze Prism has to rest after it has teleported a sub-level of Sable, for each kpg that this weighs. Most blocks weigh 1 kpg.")
                .defineInRange("electrumPrismCooldown", 0.1, 0, 1000.0);
        PRISM_DASH_COOLDOWN = builder
                .comment("The same for a mithril blaze whose sub-level has dashed ahead.")
                .defineInRange("mithrilPrismCooldown", 0.05, 0, 1000.0);
        PRISM_TETHER = builder
                .comment("The largest force with which a nickel blaze in a Blaze Prism keeps its distance to the anchor, in pN. It also keeps the anchor on its rail with that, and up to 16 blocks away from its nozzle it can keep that much from tilting.",
                        "With gravity as in the Overworld it takes about 11 pN to hold up 1 kpg.")
                .defineInRange("nickelPrismForce", 2000, 0, 10_000_000.0);
        PRISM_TETHER_FUELED = builder
                .comment("The same for one that is fueled.")
                .defineInRange("nickelPrismForceFueled", 10000, 0, 10_000_000.0);
        PRISM_POWDER = builder
                .comment("For how many ticks one blaze powder keeps the wind of a fueled aluminum blaze in a Blaze Prism hot.")
                .defineInRange("aluminumPrismPowder", 200, 1, 72000);
        COMBINERATOR = builder
                .comment("How many blazes a Blaze Combinerator can make into one at most. Any further ones do nothing.")
                .defineInRange("combineratorMost", 16, 1, 64);
        TETHER_WEIGHT = builder
                .comment("How much more stress a Blaze Tether or a Blaze Seeker puts on whatever turns it for each kpg that it carries, in SU per rpm. Without anything on it that is 4.")
                .defineInRange("blazeTetherStress", 0.25, 0, 1000.0);
        SPEC = builder.build();
    }

    private Config() {
    }
}

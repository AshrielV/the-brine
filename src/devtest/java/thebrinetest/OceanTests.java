package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import io.github.ashrielv.thebrine.ruin.RuinGuards;
import net.minecraft.core.BlockPos;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.WorldOptions;

import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;

/** A real ocean: do ruins come with guards, and how rare are the ones that wander? */
@GameTestHolder("the_brine_ocean")
@PrefixGameTestTemplate(false)
public final class OceanTests {
    private static final ResourceKey<Level> OCEAN = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("the_brine_devtest:ocean"));

    private OceanTests() {
    }

    /** Test servers generate no structures. This one has to. */
    private static ServerLevel ocean(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(OCEAN);
        generateStructures(PrimaryLevelData.class, level.getServer().getWorldData());
        generateStructures(StructureManager.class, level.structureManager());
        return level;
    }

    private static void generateStructures(Class<?> type, Object holder) {
        try {
            Field options = type.getDeclaredField("worldOptions");
            options.setAccessible(true);
            options.set(holder, ((WorldOptions) options.get(holder)).withStructures(true));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Generates a handful of ruins, each with a guard, and one round without any. */
    @GameTest(template = "pad", timeoutTicks = 4000)
    public static void ruinsComeWithGuards(GameTestHelper helper) {
        ServerLevel level = ocean(helper);
        var ruins = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(Content.GUARDED_RUINS).orElseThrow();
        double chance = Config.GUARDING_CHANCE.get();
        int[] found = {0, 0, 0, 0};
        Set<ChunkPos> seen = new HashSet<>();
        try {
            for (int round = 0; round < 2; round++) {
                Config.GUARDING_CHANCE.set(round == 0 ? 1.0 : 0.0);
                for (int i = 0; i < 12 && found[round * 2] < (round == 0 ? 5 : 3); i++) {
                    BlockPos from = new BlockPos(20000 + i * 1200, 0, round * 20000);
                    var nearest = level.getChunkSource().getGenerator().findNearestMapStructure(level, ruins, from, 3, false);
                    if (nearest == null || !seen.add(new ChunkPos(nearest.getFirst()))) continue;
                    ChunkPos home = new ChunkPos(nearest.getFirst());
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                        level.setChunkForced(home.x + x, home.z + z, true);
                        level.getChunk(home.x + x, home.z + z);
                    }
                    found[round * 2]++;
                    StructureStart start = level.structureManager().startsForStructure(home, structure -> structure == nearest.getSecond().value()).get(0);
                    AABB around = new AABB(home.getMinBlockX() - 48, -64, home.getMinBlockZ() - 48, home.getMaxBlockX() + 49, 320, home.getMaxBlockZ() + 49);
                    List<Brine> guards = level.getEntitiesOfClass(Brine.class, around);
                    // On a busy computer the chunks can be there a moment before their mobs are.
                    int waits = 0;
                    for (; guards.isEmpty() && waits < 400; waits++) {
                        if (!level.getChunkSource().pollTask()) LockSupport.parkNanos(5_000_000);
                        guards = level.getEntitiesOfClass(Brine.class, around);
                    }
                    if (waits > 0) DevTest.LOG.info("RUINS waited {} times", waits);
                    int blocks = 0;
                    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                    for (int x = -48; x < 64; x++) for (int z = -48; z < 64; z++) for (int y = 0; y < 90; y++) {
                        if (RuinGuards.isRuinBlock(level, pos.set(home.getMinBlockX() + x, y, home.getMinBlockZ() + z))) blocks++;
                    }
                    DevTest.LOG.info("RUINS {} at {}: {} pieces, {} blocks, guards {}", nearest.getSecond().unwrapKey().orElseThrow().location(), nearest.getFirst(), start.getPieces().size(), blocks,
                            guards.stream().map(guard -> guard.guardPost() + " at " + guard.blockPosition() + (guard.isInWater() || level.isWaterAt(guard.blockPosition()) ? "" : " NOT IN WATER")).toList());
                    helper.assertTrue(blocks > 0 == (round == 0), blocks + " ruin blocks");
                    for (Brine guard : guards) {
                        if (!guard.isGuarding()) continue;
                        found[round * 2 + 1]++;
                        helper.assertTrue(level.isWaterAt(guard.blockPosition()), "a guard out of the water at " + guard.blockPosition());
                    }
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setChunkForced(home.x + x, home.z + z, false);
                }
            }
        } finally {
            Config.GUARDING_CHANCE.set(chance);
        }
        DevTest.LOG.info("RUINS with chance 1: {} ruins, {} guards. With chance 0: {} ruins, {} guards", found[0], found[1], found[2], found[3]);
        helper.assertTrue(found[0] >= 4 && found[1] == found[0], found[1] + " guards for " + found[0] + " ruins");
        helper.assertTrue(found[2] >= 2 && found[3] == 0, found[3] + " guards with the chance set to 0");
        helper.succeed();
    }

    /**
     * Three divers in different oceans. Every attempt to spawn a Brine succeeds here, and they are taken away at once, so that
     * a short run is enough to count them. Logs how often one spawns with the rarity from the config.
     */
    @GameTest(templateNamespace = "the_brine_rarity", template = "pad", timeoutTicks = 1000000)
    public static void wanderersAreRare(GameTestHelper helper) {
        ServerLevel level = ocean(helper);
        int rarity = Config.WANDERING_RARITY.get();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
        level.getServer().getPlayerList().setViewDistance(8);
        level.getServer().getPlayerList().setSimulationDistance(8);
        Map<ServerPlayer, Vec3> divers = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            var spot = level.findClosestBiome3d(biome -> biome.is(BiomeTags.IS_DEEP_OCEAN), new BlockPos(-30000 * (i + 1), 50, 9000), 6400, 64, 64);
            helper.assertTrue(spot != null, "no ocean");
            ServerPlayer diver = Sea.join(helper.getLevel(), "drifter" + i);
            Vec3 pos = Vec3.atCenterOf(spot.getFirst().atY(58));
            divers.put(diver, pos);
            diver.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
            diver.setInvulnerable(true);
            diver.getAbilities().invulnerable = true;
        }
        int[] ticks = {0}, spawned = {0, 0};
        long[] start = {0};
        helper.onEachTick(() -> {
            for (var diver : divers.entrySet()) {
                diver.getKey().moveTo(diver.getValue());
                diver.getKey().doTick();
                level.getChunkSource().move(diver.getKey());
            }
            // The first seconds go into generating the ocean.
            if (++ticks[0] < 200) return;
            if (ticks[0] == 200) {
                Config.WANDERING_RARITY.set(1);
                start[0] = System.nanoTime();
            }
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof Brine brine) || brine.isGuarding() || brine.isRemoved()) continue;
                helper.assertTrue(level.getBiome(brine.blockPosition()).is(BiomeTags.IS_OCEAN) && level.isWaterAt(brine.blockPosition()), "spawned outside of the ocean at " + brine.blockPosition());
                spawned[0]++;
                if (divers.values().stream().anyMatch(pos -> pos.distanceTo(brine.position()) < 48)) spawned[1]++;
                brine.discard();
            }
            if (System.nanoTime() - start[0] < 40_000_000_000L) return;
            Config.WANDERING_RARITY.set(rarity);
            double minutes = (ticks[0] - 200) / 1200.0 * divers.size();
            DevTest.LOG.info("RARITY {} spawned in {} minutes, {} of them within 48 blocks. With a rarity of {} that is one every {} minutes, and one within 48 blocks every {} minutes",
                    spawned[0], "%.1f".formatted(minutes), spawned[1], rarity, "%.1f".formatted(minutes * rarity / spawned[0]), "%.1f".formatted(minutes * rarity / spawned[1]));
            helper.assertTrue(spawned[0] > 20, "too few to tell");
            divers.keySet().forEach(level.getServer().getPlayerList()::remove);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            helper.succeed();
        });
    }
}

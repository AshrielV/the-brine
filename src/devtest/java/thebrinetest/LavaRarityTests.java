package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.kindle.Scorchling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** How rare are Flickers in a real world? */
@GameTestHolder("the_brine_lavarity")
@PrefixGameTestTemplate(false)
public final class LavaRarityTests {
    private LavaRarityTests() {
    }

    /**
     * Two players on a plain, each near four lakes of 64 blocks of lava, which is how big the game makes them, and two deep under it. Every attempt to spawn a Flicker succeeds here,
     * and they are taken away at once, so that a short run is enough. Logs how often one spawns with the rarities from the config.
     */
    @GameTest(template = "pad", timeoutTicks = 1000000)
    public static void flickersAreRare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation("the_brine_devtest:ocean")));
        int cave = Config.FLICKER_CAVE_RARITY.get(), surface = Config.FLICKER_SURFACE_RARITY.get(), scorchling = Config.SCORCHLING_RARITY.get();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
        level.getServer().getPlayerList().setViewDistance(8);
        level.getServer().getPlayerList().setSimulationDistance(8);
        List<ServerPlayer> players = new ArrayList<>();
        List<Vec3> places = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            var spot = level.findClosestBiome3d(biome -> biome.is(Biomes.PLAINS), new BlockPos(9000 * (i + 1), 64, -20000), 6400, 64, 64);
            helper.assertTrue(spot != null, "no plains");
            ServerPlayer player = Sea.join(helper.getLevel(), "walker" + i);
            Vec3 pos = Vec3.atCenterOf(spot.getFirst().atY(i < 2 ? 110 : -40));
            players.add(player);
            places.add(pos);
            player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
            player.setInvulnerable(true);
            player.getAbilities().invulnerable = true;
        }
        int[] ticks = {0}, spawned = {0, 0, 0}, coal = {0, 0};
        long[] start = {0};
        helper.onEachTick(() -> {
            for (int i = 0; i < 4; i++) {
                players.get(i).moveTo(places.get(i));
                players.get(i).doTick();
                level.getChunkSource().move(players.get(i));
            }
            // First the land has to be there, which takes longer on a busy computer.
            if (start[0] == 0 && !places.stream().allMatch(pos -> isThere(level, new ChunkPos(BlockPos.containing(pos))))) return;
            ticks[0]++;
            if (start[0] == 0) {
                Config.FLICKER_CAVE_RARITY.set(1);
                Config.FLICKER_SURFACE_RARITY.set(1);
                Config.SCORCHLING_RARITY.set(1);
                for (int i = 0; i < 8; i++) {
                    BlockPos lake = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, BlockPos.containing(places.get(i / 4)).offset(i % 2 * 60 - 30, 0, i / 2 % 2 * 60 - 30)).below();
                    for (BlockPos pos : BlockPos.betweenClosed(lake.offset(-1, -3, -1), lake.offset(8, 12, 8))) {
                        BlockPos at = pos.subtract(lake);
                        boolean rim = at.getX() < 0 || at.getZ() < 0 || at.getX() > 7 || at.getZ() > 7 || at.getY() < -2;
                        // Straight into the chunk, as world generation does it: lava that is placed does not count.
                        level.getChunkAt(pos).setBlockState(pos, (at.getY() > 0 ? Blocks.AIR : rim ? Blocks.STONE : Blocks.LAVA).defaultBlockState(), false);
                    }
                }
                start[0] = System.nanoTime();
            }
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Scorchling lump && !lump.isRemoved()) {
                    helper.assertTrue(!level.canSeeSky(lump.blockPosition()) && lump.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, lump.getBlockX(), lump.getBlockZ()) - 9, "a scorchling at " + lump.blockPosition());
                    // Only the two that are underground are close to them.
                    if (level.getNearestPlayer(lump, 200) instanceof ServerPlayer player && players.indexOf(player) >= 2) {
                        coal[0]++;
                        if (level.getNearestPlayer(lump, 48) != null) coal[1]++;
                    }
                    lump.discard();
                }
                if (!(entity instanceof Flicker flicker) || flicker.isRemoved()) continue;
                helper.assertTrue(level.getFluidState(flicker.blockPosition()).is(FluidTags.LAVA), "spawned outside of lava at " + flicker.blockPosition());
                boolean open = flicker.getY() > 50 && level.canSeeSky(BlockPos.containing(flicker.getEyePosition()).above());
                // Those that the two above ground cause under their feet do not count.
                boolean deep = level.getNearestPlayer(flicker, 200) instanceof ServerPlayer player && players.indexOf(player) >= 2;
                if (open || deep) spawned[open ? 0 : 1]++;
                if (deep && level.getNearestPlayer(flicker, 48) != null) spawned[2]++;
                flicker.discard();
            }
            if (System.nanoTime() - start[0] < 40_000_000_000L) return;
            Config.FLICKER_CAVE_RARITY.set(cave);
            Config.FLICKER_SURFACE_RARITY.set(surface);
            Config.SCORCHLING_RARITY.set(scorchling);
            double minutes = ticks[0] / 1200.0;
            DevTest.LOG.info("LAVARITY in {} minutes: {} in open lakes, {} in caves. With rarities of {} and {} that is one every {} minutes for an open lake, and every {} minutes for a player in caves, or every {} minutes within 48 blocks",
                    "%.1f".formatted(minutes), spawned[0], spawned[1], surface, cave, "%.1f".formatted(minutes * 8 * surface / spawned[0]), "%.1f".formatted(minutes * 2 * cave / spawned[1]), "%.1f".formatted(minutes * 2 * cave / spawned[2]));
            DevTest.LOG.info("LAVARITY scorchlings: {}, and {} within 48 blocks. With a rarity of {} that is one every {} minutes, or every {} minutes within 48 blocks",
                    coal[0], coal[1], scorchling, "%.1f".formatted(minutes * 2 * scorchling / coal[0]), "%.1f".formatted(minutes * 2 * scorchling / coal[1]));
            helper.assertTrue(coal[0] > 10, "hardly any scorchlings");
            helper.assertTrue(spawned[0] > 5 && spawned[1] > 20, "too few to tell");
            players.forEach(level.getServer().getPlayerList()::remove);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            helper.succeed();
        });
    }

    private static boolean isThere(ServerLevel level, ChunkPos middle) {
        return ChunkPos.rangeClosed(middle, 7).allMatch(chunk -> level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null);
    }
}

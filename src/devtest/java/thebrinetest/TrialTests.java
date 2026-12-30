package thebrinetest;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.metal.TrialMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Metal Flickers and blazes in the trial spawners of trial chambers. */
@GameTestHolder("the_brine_trials")
@PrefixGameTestTemplate(false)
public final class TrialTests {
    private TrialTests() {
    }

    /** A room with a spawner for zombies, as the game makes them. In a trial chamber, or somewhere else. */
    private static BlockPos room(Sea sea, boolean chamber) {
        BlockPos pos = BlockPos.containing(sea.origin.add(0, Sea.YARD, 0));
        if (chamber) {
            StructureStart start = sea.generate(BuiltinStructures.TRIAL_CHAMBERS, 7);
            sea.claim(start);
            BoundingBox room = start.getPieces().stream().map(piece -> piece.getBoundingBox()).max(java.util.Comparator.comparingInt(box -> Math.min(box.getXSpan(), box.getZSpan()))).orElseThrow();
            pos = room.getCenter();
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, 6, 8))) {
            boolean wall = Math.abs(at.getX() - pos.getX()) == 8 || Math.abs(at.getZ() - pos.getZ()) == 8 || at.getY() == pos.getY() - 1 || at.getY() == pos.getY() + 6;
            sea.level.setBlock(at, (wall ? Blocks.TUFF_BRICKS : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
        sea.level.setBlockAndUpdate(pos, Blocks.TRIAL_SPAWNER.defaultBlockState());
        TrialSpawnerBlockEntity spawner = (TrialSpawnerBlockEntity) sea.level.getBlockEntity(pos);
        try {
            CompoundTag tag = TagParser.parseTag("{normal_config:{simultaneous_mobs:3f,simultaneous_mobs_added_per_player:0.5f,ticks_between_spawn:20,spawn_potentials:[{data:{entity:{id:\"minecraft:zombie\"}},weight:1}]}}");
            spawner.loadWithComponents(tag, sea.level.registryAccess());
            // Nothing spawns on its own on a test server.
            spawner.getTrialSpawner().overridePeacefulAndMobSpawnRule();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        return pos;
    }

    /** Beats everybody who comes out, and counts them. */
    private static void beat(GameTestHelper helper, int place, boolean chamber, boolean on, boolean omen, int total, int atOnce) {
        Config.TRIAL_FLICKERS.set(on);
        Config.TRIAL_FLICKER_CHANCE.set(1.0);
        Sea sea = new Sea(helper, place);
        sea.divingGear = false;
        BlockPos pos = room(sea, chamber);
        Vec3 at = Vec3.atBottomCenterOf(pos).subtract(sea.origin);
        ServerPlayer player = sea.player(at.x + 5, at.y, at.z);
        if (omen) player.addEffect(new MobEffectInstance(MobEffects.BAD_OMEN, 6000));
        Map<UUID, EntityType<?>> seen = new HashMap<>();
        Map<UUID, Integer> since = new HashMap<>();
        int[] most = {0};
        sea.run(1180, tick -> {
            player.setHealth(20);
            player.getFoodData().setFoodLevel(20);
            // Some baby zombies bring a chicken to ride on, and that is nobody whom the spawner has sent.
            List<Mob> mobs = sea.level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(8), mob -> mob.isAlive() && !(mob instanceof net.minecraft.world.entity.monster.Slime) && !(mob instanceof net.minecraft.world.entity.animal.Chicken));
            most[0] = Math.max(most[0], mobs.size());
            for (Mob mob : mobs) {
                seen.putIfAbsent(mob.getUUID(), mob.getType());
                // They get some time to do something.
                if (tick - since.computeIfAbsent(mob.getUUID(), id -> tick) > 45) mob.discard();
            }
            TrialSpawnerState state = sea.level.getBlockState(pos).getValue(TrialSpawnerBlock.STATE);
            if (tick == 1170) DevTest.LOG.info("Trial {}: {}, {} so far", place, state, seen.values());
            if (state != TrialSpawnerState.COOLDOWN) return false;
            DevTest.LOG.info("Trial {}: {} {} at once, over after {} ticks", place, seen.values(), most[0], tick);
            helper.assertTrue(seen.values().stream().distinct().count() == 1, "all kinds of them: " + seen.values());
            EntityType<?> kind = seen.values().iterator().next();
            helper.assertTrue(on && chamber ? kind.is(omen ? TrialMobs.BLAZES : TrialMobs.FLICKERS) : kind == EntityType.ZOMBIE, "spawned " + kind);
            helper.assertTrue(seen.size() == total && most[0] <= atOnce, seen.size() + " of them, " + most[0] + " at once");
            helper.assertTrue(sea.level.getBlockState(pos).getValue(TrialSpawnerBlock.OMINOUS) == omen, "wrong omen");
            helper.assertTrue(!sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(8)).isEmpty(), "no reward");
            // Nothing of that is in the settings that are saved with it.
            String saved = sea.level.getBlockEntity(pos).saveWithoutMetadata(sea.level.registryAccess()).getCompound("normal_config").toString();
            helper.assertTrue(saved.contains("minecraft:zombie") && !saved.contains("the_brine"), "changed " + saved);
            return true;
        });
    }

    @GameTest(template = "pad", timeoutTicks = 1200, batch = "on")
    public static void flickersMoveIn(GameTestHelper helper) {
        beat(helper, 0, true, true, false, 5, 2);
    }

    @GameTest(template = "pad", timeoutTicks = 1200, batch = "on")
    public static void omensCallBlazes(GameTestHelper helper) {
        beat(helper, 1, true, true, true, 2, 1);
    }

    /** Somebody has built that. */
    @GameTest(template = "pad", timeoutTicks = 1200, batch = "on")
    public static void othersAreLeftAlone(GameTestHelper helper) {
        beat(helper, 2, false, true, false, 6, 3);
    }

    @GameTest(template = "pad", timeoutTicks = 1200, batch = "off")
    public static void offByDefault(GameTestHelper helper) {
        helper.assertFalse(Config.TRIAL_FLICKERS.getDefault(), "on by default");
        beat(helper, 3, true, false, false, 6, 3);
    }

    /** About as many as the settings say, of all kinds, and nobody who breaks or burns something. */
    @GameTest(template = "pad", timeoutTicks = 100, batch = "on")
    public static void allKindsMoveIn(GameTestHelper helper) {
        Config.TRIAL_FLICKERS.set(true);
        double before = Config.TRIAL_FLICKER_CHANCE.get();
        Config.TRIAL_FLICKER_CHANCE.set(Config.TRIAL_FLICKER_CHANCE.getDefault());
        Map<String, Integer> flickers = new HashMap<>(), blazes = new HashMap<>();
        int count = 0;
        for (int i = 0; i < 4000; i++) {
            // They are close to each other in a real one as well.
            BlockPos pos = new BlockPos(i % 20 * 9, -40 + i % 3, i / 20 * 7);
            EntityType<?> flicker = TrialMobs.tenant(helper.getLevel(), pos, false), blaze = TrialMobs.tenant(helper.getLevel(), pos, true);
            helper.assertTrue((flicker == null) == (blaze == null) && flicker == TrialMobs.tenant(helper.getLevel(), pos, false), "not the same spawners");
            if (flicker == null) continue;
            count++;
            flickers.merge(EntityType.getKey(flicker).getPath(), 1, Integer::sum);
            blazes.merge(EntityType.getKey(blaze).getPath(), 1, Integer::sum);
        }
        DevTest.LOG.info("{} of 4000 at a chance of {}: {} {}", count, Config.TRIAL_FLICKER_CHANCE.get(), flickers, blazes);
        double chance = Config.TRIAL_FLICKER_CHANCE.get();
        helper.assertTrue(Math.abs(count - 4000 * chance) < 200, count + " of 4000");
        helper.assertTrue(flickers.size() == 13 && blazes.size() == 14, flickers.keySet() + " " + blazes.keySet());
        for (String no : List.of("uranium_flicker", "nickel_flicker", "lead_flicker", "dawnstone_flicker", "invar_flicker", "flicker")) helper.assertFalse(flickers.containsKey(no), "there is a " + no);
        for (String no : List.of("uranium_blaze", "nickel_blaze", "dawnstone_blaze", "copper_blaze", "blaze")) helper.assertFalse(blazes.containsKey(no), "there is a " + no);
        Config.TRIAL_FLICKER_CHANCE.set(before);
        helper.succeed();
    }
}

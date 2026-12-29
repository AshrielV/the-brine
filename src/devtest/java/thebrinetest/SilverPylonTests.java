package thebrinetest;

import io.github.ashrielv.thebrine.compat.create.SilverMode;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import io.github.ashrielv.thebrine.metal.SilverTurret;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static thebrinetest.Sea.YARD;

/** The pylon of a silver blaze, which shoots spikes and hides the sub-level that it is on. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class SilverPylonTests {
    private SilverPylonTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void silverSpikes(GameTestHelper helper) {
        Inside.spikes(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void silverCloak(GameTestHelper helper) {
        Inside.cloak(helper);
    }

    private static final class Inside {
        static void spikes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 14, 24);
            ServerPlayer player = sea.player(4, YARD, 0.5);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.SILVER, 0, 0);
            Mob husk = MetalTests.dummy(sea, 9.5, 0.5, 900), cow = sea.still(EntityType.COW, 0, YARD, 7);
            husk.setNoAi(true);
            List<Integer> shots = new ArrayList<>();
            int[] now = {0};
            Consumer<EntityJoinLevelEvent> count = event -> {
                if (event.getLevel() == sea.level && event.getEntity() instanceof SilverSpike && event.getEntity().position().distanceTo(sea.origin.add(0.5, YARD, 0.5)) < 4) shots.add(now[0]);
            };
            NeoForge.EVENT_BUS.addListener(count);
            sea.run(900, tick -> {
                now[0] = tick;
                helper.assertTrue(player.getHealth() == 20 && cow.getHealth() == cow.getMaxHealth(), "hurts somebody else");
                if (tick == 400) {
                    DevTest.LOG.info("SILVER shots at {}, husk {}", shots, husk.getHealth());
                    helper.assertTrue(shots.size() >= 5 && shots.size() <= 7 && husk.getHealth() < 900 - 80 * (shots.size() - 1), shots.size() + " shots in 400 ticks");
                    helper.assertTrue(CreateTests.Inside.isOpen(sea, pos), "shut");
                    husk.setHealth(900);
                    shots.clear();
                    CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("silver"), 1000);
                }
                if (tick > 400 && tick < 700) husk.setHealth(900);
                if (tick == 700) {
                    DevTest.LOG.info("SILVER shots with fuel at {}", shots);
                    helper.assertTrue(shots.size() >= 15 && shots.size() <= 21, shots.size() + " shots in 300 ticks with fuel");
                    helper.assertTrue(!((SilverTurret) Pylon.at(sea.level, pos).job()).isCloaked(), "hides the world");
                    CreateTests.Inside.set(sea, pos, SilverMode.NEVER);
                }
                if (tick == 702) shots.clear();
                if (tick < 850) return false;
                NeoForge.EVENT_BUS.unregister(count);
                helper.assertTrue(shots.isEmpty(), "shoots although it never should");
                return true;
            });
        }

        static void cloak(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 15, 30);
            ServerPlayer player = sea.player(0, YARD, 14);
            BlockPos corner = CreateTests.Inside.at(sea, -2, -2), end = corner.offset(4, 1, 4), start = corner.offset(2, 0, 2);
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(4, 0, 4))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(start, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.place(player, MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, Metal.SILVER, 0, 18)), io.github.ashrielv.thebrine.Content.BLAZE_PYLON_ITEM.get()), start);
            SilverTurret[] job = {null};
            Mob[] husk = {null};
            int[] since = {0};
            List<String> story = new ArrayList<>();
            boolean[] was = {false};
            // Up on the deck from the beginning, and nobody has to come for that.
            Mob cow = sea.still(EntityType.COW, 1.5, YARD + 1, 1.5);
            BlockPos[] there = {null};
            sea.run(900, tick -> {
                if (tick == 3) there[0] = CreateTests.Inside.assemble(sea, corner, end);
                if (tick < 10) return false;
                if (tick == 10) {
                    BlockPos pylon = null;
                    for (BlockPos pos : BlockPos.betweenClosed(there[0].offset(-8, -8, -8), there[0].offset(8, 8, 8))) if (Pylon.at(sea.level, pos) != null) pylon = pos.immutable();
                    helper.assertTrue(pylon != null, "no pylon");
                    there[0] = pylon;
                    job[0] = (SilverTurret) Pylon.at(sea.level, pylon).job();
                    CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("silver"), 1000);
                }
                if (job[0].isCloaked() != was[0]) story.add(tick + (was[0] ? " shows" : " hides"));
                was[0] = job[0].isCloaked();
                if (tick == 150) {
                    helper.assertTrue(was[0], "not hidden, " + story);
                    ItemEntity item = new ItemEntity(sea.level, sea.origin.x - 1, YARD + 6 + sea.origin.y, sea.origin.z - 1, new ItemStack(Items.APPLE));
                    item.setDeltaMovement(Vec3.ZERO);
                    sea.level.addFreshEntity(item);
                }
                if (tick == 175) helper.assertTrue(!was[0], "an item came aboard, " + story);
                if (tick == 260) {
                    helper.assertTrue(was[0], "not hidden again, " + story);
                    husk[0] = MetalTests.dummy(sea, 12, 0, 900);
                    husk[0].setNoAi(true);
                }
                if (tick == 330) {
                    helper.assertTrue(!was[0] && husk[0].getHealth() < 900, "nobody sees its spikes, " + story);
                    CreateTests.Inside.set(sea, there[0], SilverMode.NEVER);
                }
                if (tick == 430) {
                    helper.assertTrue(was[0], "not hidden with orders to never shoot, " + story);
                    cow.moveTo(sea.origin.add(8, YARD, 8));
                }
                if (tick == 435) helper.assertTrue(!was[0], "a cow is gone, " + story);
                if (tick < 520) return false;
                DevTest.LOG.info("SILVER cloak: {}", story);
                helper.assertTrue(was[0], "not hidden in the end, " + story);
                return true;
            });
        }
    }
}

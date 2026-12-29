package thebrinetest;

import com.rekindled.embers.entity.EmberPacketEntity;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static thebrinetest.Sea.YARD;

/** The pylons of dawnstone and electrum blazes, which send something to other blocks. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class LinkTests {
    private LinkTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void castsEmber(GameTestHelper helper) {
        Inside.casts(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void takesEmber(GameTestHelper helper) {
        Inside.takes(helper);
    }

    /** An emitter that a hammer has linked to it, and a beam cannon that shoots at it. The one of another metal wants none of that. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void catchesEmber(GameTestHelper helper) {
        Inside.catches(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void battery(GameTestHelper helper) {
        Inside.battery(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "ships")
    public static void linksAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    private static final class Inside {
        static BlockPos at(Sea sea, int x, int z) {
            return CreateTests.Inside.at(sea, x, z);
        }

        static BlockPos receiver(Sea sea, BlockPos pos) {
            sea.level.setBlockAndUpdate(pos, HearthTests.Inside.block("embers:ember_receiver").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            return pos;
        }

        static EmberCaster caster(Sea sea, BlockPos pos) {
            return (EmberCaster) Pylon.at(sea.level, pos).job();
        }

        static void casts(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 8, 36);
            BlockPos[] goals = {receiver(sea, at(sea, 6, 0)), receiver(sea, at(sea, -10, 3)), receiver(sea, at(sea, 0, 15)), receiver(sea, at(sea, 0, -28)), receiver(sea, at(sea, 0, -34))};
            BlockPos pylon = CreateTests.Inside.pylon(sea, sea.player(3, YARD, 3), Metal.DAWNSTONE, 0, 0);
            CreateTests.Inside.signal(sea, pylon, false);
            for (BlockPos goal : goals) helper.assertTrue(ArmPlacement.isChoosing(CreateTests.Inside.packed(sea, sea.player(3, YARD, 5), Metal.DAWNSTONE), sea.level, goal), "no receiver");
            ArmPlacement.assignBurners(sea.level, pylon, List.of(goals));
            helper.assertTrue(caster(sea, pylon).links().size() == 4, "links " + caster(sea, pylon).links());
            double[] most = {0, 0}, before = {0}, got = new double[5];
            int[] shots = {0};
            sea.run(900, tick -> {
                if (tick == 1) before[0] = caster(sea, pylon).ember();
                if (tick == 101) {
                    double made = caster(sea, pylon).ember() - before[0];
                    DevTest.LOG.info("LINK idle dawnstone makes {} in 100 ticks", made);
                    helper.assertTrue(Math.abs(made - 20) < 0.5, "makes " + made);
                    caster(sea, pylon).add(1000, true);
                    CreateTests.Inside.signal(sea, pylon, true);
                }
                for (EmberPacketEntity packet : sea.level.getEntitiesOfClass(EmberPacketEntity.class, new AABB(pylon).inflate(40))) {
                    int phase = tick < 400 ? 0 : 1;
                    if (packet.tickCount <= 1) shots[0]++;
                    most[phase] = Math.max(most[phase], packet.value);
                }
                if (tick == 330) {
                    for (int i = 0; i < 5; i++) got[i] = HearthTests.Inside.ember(sea, goals[i]);
                    DevTest.LOG.info("LINK unpowered: {} {} {} far {} {}, largest packet {}, {} packets", got[0], got[1], got[2], got[3], got[4], most[0], shots[0]);
                    helper.assertTrue(got[3] == 0 && got[4] == 0 && got[0] > 100 && Math.abs(got[0] - got[1]) < 90 && Math.abs(got[0] - got[2]) < 90 && most[0] == 40, "unpowered is wrong");
                    CreateTests.Inside.signal(sea, pylon, false);
                }
                if (tick == 420) {
                    for (BlockPos goal : goals) HearthTests.Inside.charge(sea, goal, 0);
                    caster(sea, pylon).add(24000, true);
                    CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("dawnstone"), 1000);
                    CreateTests.Inside.signal(sea, pylon, true);
                }
                if (tick == 421) before[0] = caster(sea, pylon).ember();
                if (tick == 640) shots[0] = 0;
                if (tick < 720) return false;
                for (int i = 0; i < 5; i++) got[i] = HearthTests.Inside.ember(sea, goals[i]);
                DevTest.LOG.info("LINK powered: {} {} {} far {} {}, largest packet {}, left {}", got[0], got[1], got[2], got[3], got[4], most[1], caster(sea, pylon).ember());
                helper.assertTrue(got[0] >= 800 && got[1] >= 800 && got[2] >= 800 && got[3] >= 800 && got[4] == 0 && most[1] == 400, "powered is wrong");
                double spent = before[0] + 4 * 299 - caster(sea, pylon).ember(), arrived = got[0] + got[1] + got[2] + got[3];
                DevTest.LOG.info("LINK spent {}, arrived {}, packets at the end {}", spent, arrived, shots[0]);
                helper.assertTrue(Math.abs(spent - arrived) < 100 && shots[0] == 0, "wastes ember on full receivers");
                return true;
            });
        }

        static void catches(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 22, 26);
            ServerPlayer player = sea.player(0, YARD, 3);
            BlockPos[] pylons = {CreateTests.Inside.pylon(sea, player, Metal.DAWNSTONE, 0, 0), CreateTests.Inside.pylon(sea, player, Metal.DAWNSTONE, 16, 0), CreateTests.Inside.pylon(sea, player, Metal.COPPER, -12, 0)};
            BlockPos[] emitters = {at(sea, 0, 7), at(sea, -12, 7)};
            BlockPos cannon = at(sea, 16, 8);
            for (BlockPos pos : emitters) sea.level.setBlockAndUpdate(pos, HearthTests.Inside.block("embers:ember_emitter").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            sea.level.setBlockAndUpdate(cannon, HearthTests.Inside.block("embers:beam_cannon").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
            double[] before = {0};
            sea.run(300, tick -> {
                if (tick == 5) {
                    for (BlockPos pos : pylons) CreateTests.Inside.signal(sea, pos, false);
                    for (int i = 0; i < 2; i++) {
                        ItemStack hammer = HearthTests.Inside.item("embers:tinker_hammer", 1);
                        PylonTests.useOn(player, hammer, emitters[i], Direction.UP);
                        PylonTests.useOn(player, hammer, pylons[i * 2], Direction.UP);
                        HearthTests.Inside.charge(sea, emitters[i], 200);
                        sea.level.setBlockAndUpdate(emitters[i].east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    }
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "a panel has opened");
                    HearthTests.Inside.charge(sea, cannon, 1500);
                }
                if (tick == 100) {
                    before[0] = caster(sea, pylons[1]).ember();
                    sea.level.setBlockAndUpdate(cannon.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
                if (tick < 250) return false;
                double linked = caster(sea, pylons[0]).ember(), shot = caster(sea, pylons[1]).ember();
                DevTest.LOG.info("LINK emitter {} left {}, cannon {} to {}, copper emitter left {}", linked, HearthTests.Inside.ember(sea, emitters[0]), before[0], shot, HearthTests.Inside.ember(sea, emitters[1]));
                helper.assertTrue(linked > 190 + 0.2 * 200, "nothing from the emitter: " + linked);
                helper.assertTrue(shot - before[0] > 1500, "nothing from the cannon: " + shot);
                helper.assertTrue(HearthTests.Inside.ember(sea, emitters[1]) == 200, "copper takes ember");
                return true;
            });
        }

        /** A receiver on its base side puts ember into it. */
        static void takes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 9, 12);
            BlockPos pylon = CreateTests.Inside.pylon(sea, sea.player(3, YARD, 3), Metal.DAWNSTONE, 0, 0), beside = pylon.east();
            CreateTests.Inside.signal(sea, pylon, false);
            sea.level.setBlockAndUpdate(beside, HearthTests.Inside.block("embers:ember_receiver").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
            HearthTests.Inside.charge(sea, beside, 1000);
            sea.run(300, tick -> {
                if (tick < 250) return false;
                DevTest.LOG.info("LINK took {} from a receiver, which has {}", caster(sea, pylon).ember(), HearthTests.Inside.ember(sea, beside));
                helper.assertTrue(caster(sea, pylon).ember() > 900, "does not take ember: " + caster(sea, pylon).ember());
                return true;
            });
        }

        static IEnergyStorage energy(Sea sea, BlockPos pos) {
            return sea.level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.NORTH);
        }

        static void battery(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 10, 20);
            BlockPos pylon = CreateTests.Inside.pylon(sea, sea.player(3, YARD, 3), Metal.ELECTRUM, 0, 0);
            BlockPos[] cells = new BlockPos[3];
            for (int i = 0; i < 3; i++) {
                cells[i] = CreateTests.Inside.pylon(sea, sea.player(3, YARD, 3), Metal.ELECTRUM, i * 5 - 5, 7);
                CreateTests.Inside.signal(sea, cells[i], false);
            }
            ItemStack held = CreateTests.Inside.packed(sea, sea.player(3, YARD, 5), Metal.ELECTRUM);
            BlockPos accumulator = at(sea, 0, -6);
            sea.level.setBlockAndUpdate(accumulator, HearthTests.Inside.block("createaddition:modular_accumulator").defaultBlockState());
            helper.assertTrue(ArmPlacement.isChoosing(held, sea.level, accumulator) && !ArmPlacement.isChoosing(held, sea.level, pylon.below()), "chooses the wrong ones");
            sea.level.setBlockAndUpdate(accumulator, Blocks.AIR.defaultBlockState());
            IEnergyStorage own = energy(sea, pylon);
            helper.assertTrue(own.getMaxEnergyStored() == 54_000_000 && own.receiveEnergy(100_000_000, false) == 54_000_000 && own.extractEnergy(50_000_000, false) == 50_000_000 && own.getEnergyStored() == 4_000_000, "is no battery");
            ArmPlacement.assignBurners(sea.level, pylon, List.of(cells));
            int[] before = new int[4];
            sea.run(500, tick -> {
                if (tick == 60) {
                    for (BlockPos cell : cells) helper.assertTrue(energy(sea, cell).getEnergyStored() == 0, "feeds without fuel");
                    helper.assertTrue(own.getEnergyStored() == 4_000_000, "makes energy without fuel");
                    CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("electrum"), 1000);
                }
                if (tick == 100 || tick == 200) {
                    int[] now = {energy(sea, cells[0]).getEnergyStored(), energy(sea, cells[1]).getEnergyStored(), energy(sea, cells[2]).getEnergyStored(), own.getEnergyStored()};
                    if (tick == 200) {
                        DevTest.LOG.info("LINK in 100 ticks: {} {} {}, own {}", now[0] - before[0], now[1] - before[1], now[2] - before[2], now[3] - before[3]);
                        for (int i = 0; i < 3; i++) helper.assertTrue(Math.abs(now[i] - before[i] - 333_333) < 200, "uneven");
                        helper.assertTrue(now[3] - before[3] == -1_000_000 + 36_000, "loses " + (now[3] - before[3]));
                        own.extractEnergy(54_000_000, false);
                    }
                    System.arraycopy(now, 0, before, 0, 4);
                }
                if (tick < 300) return false;
                int gained = energy(sea, cells[0]).getEnergyStored() - before[0];
                DevTest.LOG.info("LINK empty: each gets {} in 100 ticks", gained);
                helper.assertTrue(Math.abs(gained - 12_000) < 200, "gets " + gained);
                return true;
            });
        }

        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 11, 20);
            BlockPos start = at(sea, -8, -2), end = at(sea, 8, 2).above(3);
            for (BlockPos pos : BlockPos.betweenClosed(start, end)) sea.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(start, end.atY(start.getY()))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            BlockPos pylon = at(sea, -6, 0).above(), goal = receiver(sea, at(sea, 6, 0).above());
            var player = sea.player(0, YARD + 1, 1);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.DAWNSTONE), pylon.below());
            CreateTests.Inside.signal(sea, pylon, true);
            ArmPlacement.assignBurners(sea.level, pylon, List.of(goal));
            caster(sea, pylon).add(500, true);
            BlockPos[] there = {null};
            sea.run(300, tick -> {
                if (tick == 3) there[0] = CreateTests.Inside.assemble(sea, start, end);
                if (tick < 200) return false;
                double got = HearthTests.Inside.ember(sea, there[0].offset(goal.subtract(start)));
                DevTest.LOG.info("LINK aboard: {}", got);
                helper.assertTrue(got > 100, "does not get there aboard: " + got);
                return true;
            });
        }
    }
}

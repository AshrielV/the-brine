package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** The pylon of an iron blaze next to everything that burns something, always with a second one that has no help. */
@GameTestHolder("the_brine_hearth")
@PrefixGameTestTemplate(false)
public final class HearthTests {
    private HearthTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 300)
    public static void hearthChoice(GameTestHelper helper) {
        Inside.choice(helper);
    }

    /** One coal is enough for sixteen things. */
    @GameTest(template = "pad", timeoutTicks = 4200)
    public static void furnaces(GameTestHelper helper) {
        Inside.furnaces(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void burners(GameTestHelper helper) {
        Inside.burners(helper);
    }

    /** One without fuel, nine with it, and none without a signal. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void hearthCount(GameTestHelper helper) {
        Inside.count(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void embers(GameTestHelper helper) {
        Inside.embers(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 2400)
    public static void lavaMelters(GameTestHelper helper) {
        Inside.lava(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void otherPylons(GameTestHelper helper) {
        Inside.pylons(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void hearthsAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        static Sea sea(GameTestHelper helper, int index) {
            Sea sea = CreateTests.Inside.sea(helper, index, 16);
            // Tanks and burners remember a lot, and those of the last time are still there.
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, -16, 0, -16), at(sea, 16, 8, 16))) if (!sea.level.getBlockState(pos).isAir()) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            return sea;
        }

        static BlockPos at(Sea sea, int x, int y, int z) {
            return CreateTests.Inside.at(sea, x, z).above(y);
        }

        static Block block(String name) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
            if (block == Blocks.AIR) throw new IllegalStateException("There is no " + name);
            return block;
        }

        static ItemStack item(String name, int count) {
            return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(name)), count);
        }

        static BlockPos iron(Sea sea, int x, int z, List<BlockPos> hearths) {
            BlockPos pos = CreateTests.Inside.pylon(sea, sea.player(x, YARD, z + 3), Metal.IRON, x, z);
            ArmPlacement.assignBurners(sea.level, pos, hearths);
            return pos;
        }

        static Stoker stoker(Sea sea, BlockPos pos) {
            return (Stoker) Pylon.at(sea.level, pos).job();
        }

        /** Any number with this name in what a block saves. */
        static double number(Tag tag, String name) {
            if (tag instanceof CompoundTag compound) {
                if (compound.contains(name, Tag.TAG_ANY_NUMERIC)) return compound.getDouble(name);
                for (String key : compound.getAllKeys()) {
                    double inside = number(compound.get(key), name);
                    if (inside >= 0) return inside;
                }
            }
            return -1;
        }

        static double number(Sea sea, BlockPos pos, String name) {
            return number(sea.level.getBlockEntity(pos).saveWithFullMetadata(sea.level.registryAccess()), name);
        }

        static void near(Sea sea, String what, double helped, double usual) {
            DevTest.LOG.info("HEARTH {}: {} with help, {} without", what, helped, usual);
            sea.helper.assertTrue(usual > 0 && Math.abs(helped / usual - 0.5) < 0.04, what + " uses " + helped + " instead of " + usual);
        }

        // Which ones

        static void choice(GameTestHelper helper) {
            Sea sea = sea(helper, 0);
            ServerPlayer player = sea.player(0, YARD, 6);
            String[] yes = {"minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker", "embers:melter", "embers:hearth_coil", "embers:cinder_plinth", "embers:stamper",
                    "forgebound:smeltery_controller", "forgebound:seared_melter", "createaddition:liquid_blaze_burner", "morecreateburnerswithemberburner:ember_burner"};
            String[] no = {"minecraft:chest", "minecraft:redstone_lamp", "minecraft:hopper", "minecraft:stone", "create:depot", "create:basin", "create:blaze_burner", "embers:copper_cell", "forgebound:seared_tank"};
            List<String> wrong = new ArrayList<>();
            BlockPos pos = at(sea, 0, 0, 0);
            for (String name : yes) if (!check(sea, pos, name)) wrong.add(name + " is none");
            for (String name : no) if (check(sea, pos, name)) wrong.add(name + " is one");
            helper.assertTrue(wrong.isEmpty(), wrong.toString());
            sea.level.setBlock(pos, block("embers:melter").defaultBlockState(), 2 | 16);
            sea.level.setBlock(pos.above(), block("embers:melter").defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 2 | 16);
            helper.assertTrue(pos.equals(Stoker.hearth(sea.level, pos.above())), "the upper half of a melter is " + Stoker.hearth(sea.level, pos.above()));
            // Its rim comes by itself.
            BlockPos coil = at(sea, 5, 0, 0);
            sea.level.setBlockAndUpdate(coil, block("embers:hearth_coil").defaultBlockState());
            for (BlockPos rim : BlockPos.betweenClosed(coil.offset(-1, 0, -1), coil.offset(1, 0, 1))) sea.level.setBlock(rim.immutable(), rim.equals(coil) ? sea.level.getBlockState(coil) : block("embers:hearth_coil_edge").defaultBlockState(), 2 | 16);
            helper.assertTrue(coil.equals(Stoker.hearth(sea.level, coil.offset(1, 0, 1))), "the rim of a coil is " + Stoker.hearth(sea.level, coil.offset(1, 0, 1)));
            // A click on one of them does not place the pylon.
            BlockPos furnace = at(sea, 0, 0, 5);
            sea.level.setBlockAndUpdate(furnace, Blocks.FURNACE.defaultBlockState());
            ItemStack full = CreateTests.Inside.packed(sea, player, Metal.IRON);
            helper.assertTrue(ArmPlacement.isChoosing(full, sea.level, furnace) && !ArmPlacement.isChoosing(full, sea.level, furnace.below()), "chooses the wrong ones");
            PylonTests.useOn(player, full, furnace, Direction.UP);
            helper.assertTrue(sea.level.getBlockState(furnace.above()).isAir() && full.getCount() == 1, "placed it on the furnace");
            sea.run(20, tick -> tick > 3);
        }

        static boolean check(Sea sea, BlockPos pos, String name) {
            sea.level.setBlock(pos, block(name).defaultBlockState(), 2 | 16);
            boolean is = pos.equals(Stoker.hearth(sea.level, pos));
            sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            return is;
        }

        // Solid fuel

        static void furnaces(GameTestHelper helper) {
            Sea sea = sea(helper, 1);
            Block[] blocks = {Blocks.FURNACE, Blocks.SMOKER, Blocks.BLAST_FURNACE};
            BlockPos[][] all = new BlockPos[3][2];
            for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) {
                all[i][j] = at(sea, i * 3 - 3, 0, j * 4 - 2);
                sea.level.setBlockAndUpdate(all[i][j], blocks[i].defaultBlockState());
            }
            iron(sea, 0, 6, List.of(all[0][0]));
            iron(sea, 3, 6, List.of(all[1][0]));
            iron(sea, 6, 6, List.of(all[2][0]));
            sea.run(3600, tick -> {
                if (tick == 10) for (int i = 0; i < 3; i++) for (BlockPos pos : all[i]) {
                    Container furnace = (Container) sea.level.getBlockEntity(pos);
                    furnace.setItem(0, new ItemStack(i == 1 ? Items.BEEF : Items.RAW_IRON, 40));
                    furnace.setItem(1, new ItemStack(Items.COAL));
                }
                if (tick < 3500) return false;
                for (int i = 0; i < 3; i++) {
                    int helped = ((Container) sea.level.getBlockEntity(all[i][0])).getItem(2).getCount(), usual = ((Container) sea.level.getBlockEntity(all[i][1])).getItem(2).getCount();
                    DevTest.LOG.info("HEARTH {}: {} with help, {} without", blocks[i], helped, usual);
                    helper.assertTrue(helped == 16 && usual == 8, blocks[i] + " cooks " + helped + " and " + usual);
                }
                return true;
            });
        }

        // Clocks

        static BlockPos burner(Sea sea, int x, int z) {
            BlockPos pos = at(sea, x, 0, z);
            sea.level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SMOULDERING));
            return pos;
        }

        static void feed(Sea sea, BlockPos pos) {
            BlazeBurnerBlock.tryInsert(sea.level.getBlockState(pos), sea.level, pos, new ItemStack(Items.COAL), true, false, false);
        }

        static int left(Sea sea, BlockPos pos) {
            return ((BlazeBurnerBlockEntity) sea.level.getBlockEntity(pos)).getRemainingBurnTime();
        }

        static void burners(GameTestHelper helper) {
            Sea sea = sea(helper, 2);
            BlockPos helped = burner(sea, -3, 0), usual = burner(sea, 3, 0), liquid = at(sea, -3, 0, 4), alone = at(sea, 3, 0, 4);
            for (BlockPos pos : List.of(liquid, alone)) {
                sea.level.setBlockAndUpdate(pos, block("createaddition:liquid_blaze_burner").defaultBlockState());
                BlockEntity entity = sea.level.getBlockEntity(pos);
                CompoundTag tag = entity.saveWithFullMetadata(sea.level.registryAccess());
                tag.putInt("fuelLevel", 1);
                tag.putInt("burnTimeRemaining", 1000);
                entity.loadWithComponents(tag, sea.level.registryAccess());
            }
            iron(sea, 0, 0, List.of(helped));
            iron(sea, 0, 4, List.of(liquid));
            int[] before = new int[2];
            double[] fluid = new double[2];
            sea.run(300, tick -> {
                if (tick == 10) {
                    feed(sea, helped);
                    feed(sea, usual);
                    before[0] = left(sea, helped);
                    before[1] = left(sea, usual);
                    fluid[0] = number(sea, liquid, "burnTimeRemaining");
                    fluid[1] = number(sea, alone, "burnTimeRemaining");
                }
                if (tick < 210) return false;
                near(sea, "blaze burner", before[0] - left(sea, helped), before[1] - left(sea, usual));
                near(sea, "liquid blaze burner", fluid[0] - number(sea, liquid, "burnTimeRemaining"), fluid[1] - number(sea, alone, "burnTimeRemaining"));
                return true;
            });
        }

        static void count(GameTestHelper helper) {
            Sea sea = sea(helper, 3);
            List<BlockPos> burners = new ArrayList<>();
            for (int i = 0; i < 12; i++) burners.add(burner(sea, i % 6 - 3, i < 6 ? -4 : -6));
            // This one is too far away.
            burners.add(0, burner(sea, 0, -10));
            BlockPos pylon = iron(sea, 0, 0, burners);
            List<BlockPos> near = burners.subList(1, 13);
            int[] before = new int[12];
            sea.run(500, tick -> {
                if (tick == 5) near.forEach(pos -> feed(sea, pos));
                int stage = (tick - 20) / 60, at = (tick - 20) % 60;
                if (tick < 20) return false;
                if (at == 0) {
                    if (stage == 1) CreateTests.Inside.fill(sea, pylon, CreateTests.Inside.molten("iron"), 1000);
                    if (stage == 2) sea.level.setBlockAndUpdate(near.get(0), Blocks.AIR.defaultBlockState());
                    if (stage == 3) CreateTests.Inside.signal(sea, pylon, false);
                }
                if (at == 15) for (int i = 0; i < 12; i++) before[i] = stage >= 2 && i == 0 ? 0 : left(sea, near.get(i));
                if (at != 55) return false;
                StringBuilder saving = new StringBuilder();
                for (int i = 0; i < 12; i++) if (stage < 2 || i > 0) {
                    int used = before[i] - left(sea, near.get(i));
                    helper.assertTrue(used == 20 || used == 40, "uses " + used + " in stage " + stage);
                    if (used == 20) saving.append(i).append(' ');
                }
                DevTest.LOG.info("HEARTH stage {}: help for {}", stage, saving);
                String[] expected = {"0 ", "0 1 2 3 4 5 6 7 8 ", "1 2 3 4 5 6 7 8 9 ", ""};
                helper.assertTrue(saving.toString().equals(expected[stage]), "stage " + stage + " helps " + saving);
                helper.assertTrue(stoker(sea, pylon).hearths().size() == 12, "keeps " + stoker(sea, pylon).hearths().size());
                return stage == 3;
            });
        }

        // Ember

        static void charge(Sea sea, BlockPos pos, double amount) {
            try {
                Object entity = sea.level.getBlockEntity(pos), cell = entity.getClass().getField("capability").get(entity);
                cell.getClass().getMethod("setEmber", double.class).invoke(cell, amount);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static double ember(Sea sea, BlockPos pos) {
            return number(sea, pos, "embers:ember");
        }

        static void put(Sea sea, BlockPos pos, ItemStack stack) {
            IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            sea.helper.assertTrue(items != null, "nothing goes into " + sea.level.getBlockState(pos));
            for (int i = 0; i < items.getSlots() && !stack.isEmpty(); i++) stack = items.insertItem(i, stack, false);
        }

        static void embers(GameTestHelper helper) {
            Sea sea = sea(helper, 4);
            String[] names = {"embers:melter", "embers:cinder_plinth", "embers:hearth_coil", "morecreateburnerswithemberburner:ember_burner"};
            BlockPos[][] all = new BlockPos[names.length][2];
            for (int i = 0; i < names.length; i++) for (int j = 0; j < 2; j++) {
                BlockPos pos = all[i][j] = at(sea, i * 5 - 8, 1, j * 9 - 8);
                sea.level.setBlockAndUpdate(pos, block(names[i]).defaultBlockState());
                if (i == 0) sea.level.setBlockAndUpdate(pos.above(), block(names[i]).defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            }
            for (int i = 0; i < names.length; i++) iron(sea, i * 5 - 8, -4, List.of(all[i][0]));
            sea.run(400, tick -> {
                if (tick == 10) for (int i = 0; i < names.length; i++) for (BlockPos pos : all[i]) {
                    charge(sea, pos, 1000);
                    if (i == 0) put(sea, pos.above(), new ItemStack(Items.RAW_IRON, 64));
                    if (i == 1) put(sea, pos, new ItemStack(Items.COBBLESTONE, 64));
                }
                if (tick < 160) return false;
                for (int i = 0; i < names.length; i++) near(sea, names[i], 1000 - ember(sea, all[i][0]), 1000 - ember(sea, all[i][1]));
                return true;
            });
        }

        // Lava

        static IFluidHandler tank(Sea sea, BlockPos pos) {
            return sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        }

        static int lava(Sea sea, BlockPos pos) {
            return tank(sea, pos).drain(new FluidStack(Fluids.LAVA, 10000), IFluidHandler.FluidAction.SIMULATE).getAmount();
        }

        static void lava(GameTestHelper helper) {
            Sea sea = sea(helper, 5);
            Block tank = block("forgebound:seared_tank"), bricks = block("forgebound:seared_bricks");
            BlockPos[] melters = new BlockPos[2], smelteries = new BlockPos[2], under = new BlockPos[2], walls = new BlockPos[2];
            for (int j = 0; j < 2; j++) {
                under[j] = at(sea, -5, 0, j * 10 - 7);
                melters[j] = under[j].above();
                sea.level.setBlockAndUpdate(under[j], tank.defaultBlockState());
                sea.level.setBlockAndUpdate(melters[j], block("forgebound:seared_melter").defaultBlockState());
                // One block of room, and a wall around it.
                BlockPos room = at(sea, 4, 1, j * 10 - 7);
                for (BlockPos pos : BlockPos.betweenClosed(room.offset(-1, -1, -1), room.offset(1, 0, 1))) if (!pos.equals(room)) sea.level.setBlockAndUpdate(pos.immutable(), bricks.defaultBlockState());
                walls[j] = room.east();
                sea.level.setBlockAndUpdate(walls[j], tank.defaultBlockState());
                smelteries[j] = room.north();
                sea.level.setBlockAndUpdate(smelteries[j], block("forgebound:smeltery_controller").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
            }
            iron(sea, -2, -4, List.of(melters[0]));
            iron(sea, 0, -4, List.of(smelteries[0]));
            sea.run(2000, tick -> {
                if (tick == 10) for (int j = 0; j < 2; j++) {
                    helper.assertTrue(tank(sea, under[j]).fill(new FluidStack(Fluids.LAVA, 4000), IFluidHandler.FluidAction.EXECUTE) == 4000 && tank(sea, walls[j]).fill(new FluidStack(Fluids.LAVA, 4000), IFluidHandler.FluidAction.EXECUTE) == 4000, "takes no lava");
                }
                if (tick >= 40 && tick % 20 == 0) for (int j = 0; j < 2; j++) for (BlockPos pos : List.of(melters[j], smelteries[j])) put(sea, pos, item("minecraft:iron_ingot", 3));
                if (tick < 1660) return false;
                near(sea, "seared melter", 4000 - lava(sea, under[0]), 4000 - lava(sea, under[1]));
                near(sea, "smeltery", 4000 - lava(sea, walls[0]), 4000 - lava(sea, walls[1]));
                return true;
            });
        }

        // Pylons

        static void pylons(GameTestHelper helper) {
            Sea sea = sea(helper, 6);
            BlockPos[] gold = new BlockPos[2];
            for (int j = 0; j < 2; j++) {
                gold[j] = CreateTests.Inside.pylon(sea, sea.player(j * 8 - 4, YARD, 3), Metal.GOLD, j * 8 - 4, 0);
                CreateTests.Inside.fill(sea, gold[j], CreateTests.Inside.molten("gold"), 1000);
            }
            iron(sea, -4, 4, List.of(gold[0]));
            helper.assertTrue(gold[0].equals(Stoker.hearth(sea.level, gold[0])), "a pylon is none");
            sea.run(900, tick -> {
                if (tick < 805) return false;
                int helped = 1000 - CreateTests.Inside.working(sea, gold[0]).fuel().getAmount(), usual = 1000 - CreateTests.Inside.working(sea, gold[1]).fuel().getAmount();
                DevTest.LOG.info("HEARTH pylons: {} with help, {} without", helped, usual);
                // They sip, so one sip more or less does not matter.
                int sip = io.github.ashrielv.thebrine.Config.PYLON_FUEL.get();
                helper.assertTrue(usual >= sip * 7 && Math.abs(usual - helped * 2) <= sip * 2, "uses " + helped + " instead of " + usual);
                return true;
            });
        }

        // Ships

        static void aboard(GameTestHelper helper) {
            Sea sea = sea(helper, 7);
            BlockPos start = at(sea, -4, 0, -4), end = at(sea, 4, 5, 4);
            for (BlockPos pos : BlockPos.betweenClosed(start, end.atY(start.getY()))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            BlockPos burner = at(sea, 3, 1, 0), other = at(sea, -3, 1, 0), pylon = at(sea, 0, 1, 0);
            for (BlockPos pos : List.of(burner, other)) sea.level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SMOULDERING));
            ServerPlayer player = sea.player(0, YARD + 1, 3);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.IRON), pylon.below());
            sea.level.setBlockAndUpdate(pylon.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            ArmPlacement.assignBurners(sea.level, pylon, List.of(burner));
            BlockPos[] there = {null};
            int[] before = new int[2];
            sea.run(300, tick -> {
                if (tick == 10) there[0] = CreateTests.Inside.assemble(sea, start, end);
                if (tick < 20) return false;
                BlockPos hot = there[0].offset(burner.subtract(start)), usual = there[0].offset(other.subtract(start));
                if (tick == 20) {
                    feed(sea, hot);
                    feed(sea, usual);
                }
                if (tick == 40) {
                    before[0] = left(sea, hot);
                    before[1] = left(sea, usual);
                }
                if (tick < 140) return false;
                near(sea, "burner aboard", before[0] - left(sea, hot), before[1] - left(sea, usual));
                return true;
            });
        }
    }
}

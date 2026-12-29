package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.CreatePaths;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.MasonMenu;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Plating;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static thebrinetest.Sea.YARD;

/** What an invar blaze in a pylon builds, and what it watches over, with Create, and with Sable if it is there. */
@GameTestHolder("the_brine_mason")
@PrefixGameTestTemplate(false)
public final class MasonTests {
    private MasonTests() {
    }

    /** Without fuel it is a schematicannon. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void builds(GameTestHelper helper) {
        Inside.builds(helper);
    }

    /** What is in the way, what is missing, and its options. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void hasOptions(GameTestHelper helper) {
        Inside.options(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void pours(GameTestHelper helper) {
        Inside.pours(helper);
    }

    /** With fuel it puts back all that breaks, without any items. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void putsBack(GameTestHelper helper) {
        Inside.putsBack(helper);
    }

    /** What has gone while it was off has to come out of a container, and what is in the way has to go. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void repairs(GameTestHelper helper) {
        Inside.repairs(helper);
    }

    /** Things that are gone without a drop, with Alex's Caves also in the beam of a Tremorzilla. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void beams(GameTestHelper helper) {
        Inside.beams(helper);
    }

    /** Pipes, belts, crops, and things that nobody can take along. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void special(GameTestHelper helper) {
        Inside.special(helper);
    }

    /** What falls off because something else has broken, and what drops in a way that nobody notices. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void keepsWhatHangsOn(GameTestHelper helper) {
        Inside.hanging(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void restrainsZinc(GameTestHelper helper) {
        Inside.zinc(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700, batch = "ships")
    public static void aboard(GameTestHelper helper) {
        if (ModList.get().isLoaded("sable")) Inside.aboard(helper);
        else helper.succeed();
    }

    /** No matter how somebody gets hold of a block, there is never one more than before. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void neverTwice(GameTestHelper helper) {
        Inside.tools(helper);
    }

    /** With its fuel, it also loses its schematic and all that it knows. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void runsDry(GameTestHelper helper) {
        Inside.dry(helper);
    }

    /** A wing stays where it is without the block that holds it, until the pylon goes off. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "wings")
    public static void holdsWings(GameTestHelper helper) {
        if (ModList.get().isLoaded("sable")) Inside.wings(helper);
        else helper.succeed();
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        static BlockPos at(Sea sea, int x, int y, int z) {
            return CreateTests.Inside.at(sea, x, z).above(y);
        }

        static Sea sea(GameTestHelper helper, int index) {
            Sea sea = CreateTests.Inside.sea(helper, index, 20);
            // What the last time has left.
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, -20, 0, -20), at(sea, 20, 12, 20))) if (!sea.level.getBlockState(pos).isAir()) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            items(sea).forEach(ItemEntity::discard);
            return sea;
        }

        static List<ItemEntity> items(Sea sea) {
            return sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(at(sea, 0, 0, 0)).inflate(24));
        }

        static Mason mason(Sea sea, BlockPos pos) {
            return (Mason) CreateTests.Inside.working(sea, pos).pylon().job();
        }

        static void fuel(Sea sea, BlockPos pos) {
            sea.helper.assertTrue(CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("invar"), 1000) == 1000, "takes no invar");
        }

        static void put(Sea sea, BlockPos pos, BlockState state) {
            sea.level.setBlockAndUpdate(pos, state);
        }

        static BlockPos barrel(Sea sea, BlockPos pos, ItemStack... stacks) {
            put(sea, pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            BarrelBlockEntity barrel = (BarrelBlockEntity) sea.level.getBlockEntity(pos);
            for (int i = 0; i < stacks.length; i++) barrel.setItem(i, stacks[i]);
            return pos;
        }

        static int count(Sea sea, BlockPos barrel, Item item) {
            return ((BarrelBlockEntity) sea.level.getBlockEntity(barrel)).countItem(item);
        }

        /** What is there now, as somebody would save it with a Schematic and Quill. */
        static ItemStack schematic(Sea sea, String name, BlockPos from, BlockPos to) {
            StructureTemplate template = new StructureTemplate();
            template.fillFromWorld(sea.level, from, to.subtract(from).offset(1, 1, 1), true, Blocks.AIR);
            Path file = CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("tester").resolve(name + ".nbt");
            try {
                Files.createDirectories(file.getParent());
                NbtIo.writeCompressed(template.save(new CompoundTag()), file);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return SchematicItem.create(sea.level, name + ".nbt", "tester");
        }

        /** It has let go of its schematic, and only of one. */
        static ItemStack popped(Sea sea, BlockPos pos) {
            List<ItemEntity> found = items(sea).stream().filter(item -> item.getItem().getItem() instanceof SchematicItem).toList();
            sea.helper.assertTrue(found.size() == 1 && mason(sea, pos).schematic().isEmpty(), found.size() + " schematics on the ground, in it " + mason(sea, pos).schematic());
            ItemStack stack = found.getFirst().getItem().copy();
            found.getFirst().discard();
            return stack;
        }

        static ItemStack deployed(ItemStack schematic, BlockPos anchor) {
            ItemStack stack = schematic.copy();
            stack.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
            stack.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
            return stack;
        }

        static Map<BlockPos, BlockState> look(Sea sea, BlockPos from, BlockPos to) {
            Map<BlockPos, BlockState> all = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) all.put(pos.subtract(from), sea.level.getBlockState(pos));
            return all;
        }

        static int different(Sea sea, Map<BlockPos, BlockState> before, BlockPos from) {
            int count = 0;
            for (Map.Entry<BlockPos, BlockState> entry : before.entrySet()) {
                BlockState now = sea.level.getBlockState(from.offset(entry.getKey()));
                if (now == entry.getValue()) continue;
                if (count++ < 6) DevTest.LOG.info("MASON at {} there is {} instead of {}", entry.getKey(), now, entry.getValue());
            }
            return count;
        }

        /** A hut with a door, a torch, stairs and a pane. */
        static void hut(Sea sea, BlockPos corner) {
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
                put(sea, corner.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState());
                if (x == 0 || x == 4 || z == 0 || z == 4) for (int y = 1; y < 4; y++) put(sea, corner.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
                put(sea, corner.offset(x, 4, z), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
            }
            BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
            for (int y = 1; y < 3; y++) sea.level.setBlock(corner.offset(2, y, 0), Blocks.AIR.defaultBlockState(), 2 | 16);
            sea.level.setBlock(corner.offset(2, 1, 0), door, 2 | 16);
            sea.level.setBlock(corner.offset(2, 2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
            put(sea, corner.offset(1, 2, 2), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
            put(sea, corner.offset(2, 2, 4), Block.updateFromNeighbourShapes(Blocks.GLASS_PANE.defaultBlockState(), sea.level, corner.offset(2, 2, 4)));
        }

        static void clear(Sea sea, BlockPos from, BlockPos to) {
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        }

        static void builds(GameTestHelper helper) {
            Sea sea = sea(helper, 0);
            ServerPlayer player = sea.player(-4, YARD, -4);
            BlockPos from = at(sea, 6, 0, 0), to = from.offset(4, 4, 4);
            hut(sea, from);
            Map<BlockPos, BlockState> before = look(sea, from, to);
            ItemStack paper = schematic(sea, "hut", from, to);
            clear(sea, from, to);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            BlockPos chest = barrel(sea, pos.west(), new ItemStack(Items.STONE_BRICKS, 30), new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.OAK_STAIRS, 25), new ItemStack(Items.OAK_DOOR, 2), new ItemStack(Items.TORCH, 3), new ItemStack(Items.GLASS_PANE, 1));
            int[] halfway = {0};
            Supplier<Integer> there = () -> (int) before.keySet().stream().filter(place -> !sea.level.getBlockState(from.offset(place)).isAir()).count();
            Plan plan = new Plan();
            plan.then(5, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.EMPTY, "not empty: " + mason(sea, pos).status());
                // Through the panel, like a player.
                mason(sea, pos).open(player);
                helper.assertTrue(player.containerMenu instanceof MasonMenu, "no panel");
                MasonMenu menu = (MasonMenu) player.containerMenu;
                player.getInventory().setItem(9, new ItemStack(Items.APPLE));
                menu.clicked(1, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(mason(sea, pos).schematic().isEmpty(), "takes an apple");
                player.getInventory().setItem(9, paper.copy());
                menu.clicked(1, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(mason(sea, pos).isSchematic(mason(sea, pos).schematic()) && player.getInventory().getItem(9).isEmpty(), "does not take the schematic");
            });
            plan.then(5, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.NOT_PLACED, "it is not deployed: " + mason(sea, pos).status());
                CreateTests.Inside.signal(sea, pos, false);
            });
            plan.then(3, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.NOT_PLACED, "only waits for a signal: " + mason(sea, pos).status());
                CreateTests.Inside.signal(sea, pos, true);
                MasonMenu menu = (MasonMenu) player.containerMenu;
                menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(mason(sea, pos).schematic().isEmpty() && player.getInventory().countItem(AllItems.SCHEMATIC.get()) == 1, "does not give it back");
                player.closeContainer();
                mason(sea, pos).setSchematic(deployed(paper, from));
            });
            plan.then(60, () -> {
                CreateTests.Inside.signal(sea, pos, false);
                DevTest.LOG.info("MASON {} blocks after 60 ticks, {} on their way, {}", there.get(), mason(sea, pos).flights().size(), mason(sea, pos).message().getString());
                helper.assertTrue(there.get() > 6 && mason(sea, pos).status() == Mason.Status.BUILDING, "too slow: " + there.get() + ", " + mason(sea, pos).status());
            });
            plan.then(40, () -> halfway[0] = there.get());
            plan.then(20, () -> {
                helper.assertTrue(there.get() == halfway[0] && mason(sea, pos).flights().isEmpty(), "goes on without a signal");
                CreateTests.Inside.signal(sea, pos, true);
            });
            plan.then(470, () -> {
                int left = different(sea, before, from);
                DevTest.LOG.info("MASON hut: {} different, {}, left {} bricks, {} planks, {} stairs, {} doors, {} torches", left, mason(sea, pos).status(), count(sea, chest, Items.STONE_BRICKS), count(sea, chest, Items.OAK_PLANKS), count(sea, chest, Items.OAK_STAIRS), count(sea, chest, Items.OAK_DOOR), count(sea, chest, Items.TORCH));
                helper.assertTrue(left == 0 && mason(sea, pos).status() == Mason.Status.DONE, left + " are wrong, " + mason(sea, pos).status());
                helper.assertTrue(count(sea, chest, Items.STONE_BRICKS) == 5 && count(sea, chest, Items.OAK_PLANKS) == 64 - 45 && count(sea, chest, Items.OAK_STAIRS) == 0 && count(sea, chest, Items.OAK_DOOR) == 1 && count(sea, chest, Items.TORCH) == 2 && count(sea, chest, Items.GLASS_PANE) == 0, "wrong costs");
                helper.assertTrue(items(sea).isEmpty(), "something has dropped");
            });
            sea.run(690, plan::run);
        }

        static void options(GameTestHelper helper) {
            Sea sea = sea(helper, 1);
            ServerPlayer player = sea.player(-4, YARD, -4);
            BlockPos from = at(sea, 5, 0, 0), to = from.offset(4, 0, 0);
            // Stone, air, planks, stone, stone.
            for (int x : new int[]{0, 3, 4}) put(sea, from.offset(x, 0, 0), Blocks.STONE.defaultBlockState());
            put(sea, from.offset(2, 0, 0), Blocks.OAK_PLANKS.defaultBlockState());
            ItemStack paper = deployed(schematic(sea, "row", from, to), from);
            Runnable prepare = () -> {
                clear(sea, from, to);
                put(sea, from.offset(1, 0, 0), Blocks.DIRT.defaultBlockState());
                put(sea, from.offset(3, 0, 0), Blocks.DIRT.defaultBlockState());
                barrel(sea, from.offset(4, 0, 0));
            };
            prepare.run();
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            BlockPos chest = barrel(sea, pos.west(), new ItemStack(Items.STONE, 20));
            Plan plan = new Plan();
            plan.then(5, () -> {
                Mason mason = mason(sea, pos);
                helper.assertTrue(mason.isChosen(2) && mason.isChosen(4) && mason.isChosen(5) && !mason.isChosen(0), "other options than usual");
                mason.choose(0);
                mason.choose(4);
                mason.setSchematic(paper.copy());
            });
            plan.then(60, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.MISSING && mason(sea, pos).wanted().is(Items.OAK_PLANKS) && sea.level.getBlockState(from.offset(3, 0, 0)).is(Blocks.DIRT), "does not wait for planks: " + mason(sea, pos).status());
                ((BarrelBlockEntity) sea.level.getBlockEntity(chest)).setItem(5, new ItemStack(Items.OAK_PLANKS));
            });
            plan.then(60, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.DONE && sea.level.getBlockState(from).is(Blocks.STONE) && sea.level.getBlockState(from.offset(2, 0, 0)).is(Blocks.OAK_PLANKS), "not done: " + mason(sea, pos).status());
                helper.assertTrue(sea.level.getBlockState(from.offset(3, 0, 0)).is(Blocks.DIRT) && sea.level.getBlockState(from.offset(1, 0, 0)).is(Blocks.DIRT), "replaces dirt anyway");
                mason(sea, pos).choose(3);
                mason(sea, pos).choose(4);
            });
            plan.then(60, () -> {
                helper.assertTrue(sea.level.getBlockState(from.offset(3, 0, 0)).is(Blocks.STONE) && sea.level.getBlockState(from.offset(1, 0, 0)).isAir(), "does not replace anything");
                helper.assertTrue(sea.level.getBlockState(from.offset(4, 0, 0)).is(Blocks.BARREL), "does not leave the barrel alone");
                mason(sea, pos).choose(5);
            });
            plan.then(60, () -> {
                helper.assertTrue(sea.level.getBlockState(from.offset(4, 0, 0)).is(Blocks.STONE), "leaves the barrel alone");
                helper.assertTrue(count(sea, chest, Items.STONE) == 17 && items(sea).isEmpty(), "wrong costs: " + count(sea, chest, Items.STONE));
                mason(sea, pos).setSchematic(deployed(paper, from.offset(400, 0, 0)));
            });
            plan.then(10, () -> helper.assertTrue(mason(sea, pos).status() == Mason.Status.TOO_FAR, "reaches everywhere: " + mason(sea, pos).status()));
            sea.run(490, plan::run);
        }

        static void pours(GameTestHelper helper) {
            Sea sea = sea(helper, 2);
            ServerPlayer player = sea.player(-4, YARD, -4);
            BlockPos from = at(sea, 5, 0, -2), to = from.offset(4, 3, 4);
            // A basin with two layers of water in it, and a slab under water.
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) if (pos.getX() == from.getX() || pos.getX() == to.getX() || pos.getZ() == from.getZ() || pos.getZ() == to.getZ() || pos.getY() == from.getY()) put(sea, pos, Blocks.STONE.defaultBlockState());
            put(sea, from.offset(2, 1, 2), Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true));
            for (BlockPos pos : BlockPos.betweenClosed(from.offset(1, 1, 1), from.offset(3, 2, 3))) if (sea.level.getBlockState(pos).isAir()) sea.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2 | 16);
            Map<BlockPos, BlockState> before = look(sea, from, to);
            ItemStack paper = deployed(schematic(sea, "basin", from, to), from);
            clear(sea, from, to);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            barrel(sea, pos.west(), new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE_SLAB, 4));
            BlockPos tank = pos.south();
            put(sea, tank, AllBlocks.FLUID_TANK.getDefaultState());
            Supplier<Integer> water = () -> (int) before.keySet().stream().filter(place -> sea.level.getFluidState(from.offset(place)).isSource()).count();
            Plan plan = new Plan();
            boolean[] poured = {false};
            plan.then(5, () -> mason(sea, pos).setSchematic(paper));
            plan.then(330, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.NO_FLUID && water.get() == 0, "does not ask for water: " + mason(sea, pos).status() + ", " + water.get());
                sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).fill(new FluidStack(Fluids.WATER, 5500), IFluidHandler.FluidAction.EXECUTE);
            });
            plan.then(45, () -> {
                Mason mason = mason(sea, pos);
                poured[0] = mason.well() != null;
                DevTest.LOG.info("MASON pours {} into {} places, over {}", mason.message().getString(), mason.pools().size(), mason.well());
                helper.assertTrue(tank.above().equals(mason.well()) && mason.pools().size() == 5 && mason.pools().stream().allMatch(pool -> pool.getY() == from.getY() + 1), "wrong places: " + mason.pools());
            });
            plan.then(60, () -> {
                DevTest.LOG.info("MASON {} places under water", water.get());
                // Three times three with that much makes sources of its own.
                helper.assertTrue(water.get() >= 5 && mason(sea, pos).well() == null, "has not poured: " + water.get());
                sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).fill(new FluidStack(Fluids.WATER, 7000), IFluidHandler.FluidAction.EXECUTE);
            });
            plan.then(100, () -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).fill(new FluidStack(Fluids.WATER, 7000), IFluidHandler.FluidAction.EXECUTE));
            plan.then(130, () -> {
                int left = different(sea, before, from);
                helper.assertTrue(left == 0 && water.get() == 18 && mason(sea, pos).status() == Mason.Status.DONE, left + " are wrong, " + water.get() + " wet, " + mason(sea, pos).status());
            });
            sea.run(690, plan::run);
        }

        static void putsBack(GameTestHelper helper) {
            Sea sea = sea(helper, 3);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 8, 5, 4), corner = at(sea, 3, 0, 0);
            hut(sea, corner);
            BlockPos sand = at(sea, 0, 0, 3), box = corner.offset(3, 1, 3), bed = at(sea, -2, 0, 4);
            put(sea, sand, Blocks.STONE.defaultBlockState());
            put(sea, sand.above(), Blocks.SAND.defaultBlockState());
            put(sea, sand.above(2), Blocks.SAND.defaultBlockState());
            put(sea, box, Blocks.SHULKER_BOX.defaultBlockState());
            ((ShulkerBoxBlockEntity) sea.level.getBlockEntity(box)).setItem(3, new ItemStack(Items.DIAMOND, 7));
            sea.level.setBlock(bed, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST), 2 | 16);
            sea.level.setBlock(bed.east(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            fuel(sea, pos);
            Map<BlockPos, BlockState> before = new HashMap<>();
            Vec3 bomb = Vec3.atCenterOf(corner.offset(2, 2, 2));
            int[] lost = {0};
            ItemStack[] popped = new ItemStack[1];
            Plan plan = new Plan();
            plan.then(20, () -> {
                before.putAll(look(sea, from, to));
                mason(sea, pos).setSchematic(schematic(sea, "place", from, to));
            });
            plan.then(30, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.WATCHING && mason(sea, pos).flights().isEmpty(), "does not watch: " + mason(sea, pos).status());
                sea.level.explode(null, bomb.x, bomb.y, bomb.z, 5, Level.ExplosionInteraction.TNT);
                lost[0] = different(sea, before, from);
                DevTest.LOG.info("MASON blast: {} gone, {} items", lost[0], items(sea).size());
                helper.assertTrue(lost[0] > 30, "nothing has broken: " + lost[0]);
                // What is below the hut is not on the schematic.
                items(sea).stream().filter(item -> item.getItem().is(Items.DIRT) || item.getItem().is(Items.STONE) || item.getItem().is(Items.COBBLESTONE)).forEach(ItemEntity::discard);
                helper.assertTrue(items(sea).isEmpty(), "something has dropped: " + items(sea));
            });
            plan.then(200, () -> {
                int left = different(sea, before, from);
                DevTest.LOG.info("MASON {} are missing 200 ticks later, {}", left, mason(sea, pos).message().getString());
                helper.assertTrue(left == 0, left + " are not back");
                helper.assertTrue(((ShulkerBoxBlockEntity) sea.level.getBlockEntity(box)).getItem(3).getCount() == 7, "the box is empty");
                // By hand.
                for (BlockPos one : List.of(sand, bed, corner.offset(2, 2, 0), corner.offset(0, 2, 2), corner.offset(4, 4, 4))) {
                    player.gameMode.destroyBlock(one);
                    helper.assertTrue(!sea.level.getBlockState(one).is(before.get(one.subtract(from)).getBlock()), "cannot mine " + one);
                }
            });
            plan.then(3, () -> {
                helper.assertTrue(sea.level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(sand).inflate(4)).isEmpty(), "sand falls");
                items(sea).forEach(item -> DevTest.LOG.info("MASON dropped: {}", item.getItem()));
                helper.assertTrue(items(sea).isEmpty(), "it drops");
            });
            plan.then(120, () -> {
                int left = different(sea, before, from);
                helper.assertTrue(left == 0 && mason(sea, pos).status() == Mason.Status.WATCHING, left + " are not back after mining, " + mason(sea, pos).status());
                // A container that breaks, with everything in it.
                barrel(sea, pos.west(), new ItemStack(Items.APPLE, 3));
                CreateTests.Inside.signal(sea, pos, false);
            });
            plan.then(20, () -> {
                popped[0] = popped(sea, pos);
                player.gameMode.destroyBlock(corner.offset(4, 4, 4));
                helper.assertTrue(items(sea).stream().anyMatch(item -> item.getItem().is(Items.OAK_STAIRS)), "keeps it while it is off");
                items(sea).forEach(ItemEntity::discard);
                CreateTests.Inside.signal(sea, pos, true);
                mason(sea, pos).setSchematic(popped[0]);
            });
            plan.then(80, () -> {
                Mason mason = mason(sea, pos);
                DevTest.LOG.info("MASON lacking: {}, {} runes", mason.message().getString(), mason.runes().size());
                helper.assertTrue(mason.status() == Mason.Status.LACKING && mason.wanted().is(Items.OAK_STAIRS) && mason.runes().size() == 1 && !mason.runes().getFirst().doom && mason.runes().getFirst().pos.equals(corner.offset(4, 4, 4)), "no red rune: " + mason.status());
                ((BarrelBlockEntity) sea.level.getBlockEntity(pos.west())).setItem(5, new ItemStack(Items.OAK_STAIRS, 2));
            });
            plan.then(60, () -> {
                helper.assertTrue(different(sea, before, from) == 1 && count(sea, pos.west(), Items.OAK_STAIRS) == 1 && mason(sea, pos).runes().isEmpty(), "does not take it from the barrel");
                // The pylon goes, and what it still has comes out.
                player.gameMode.destroyBlock(corner.offset(0, 2, 2));
                mason(sea, pos).setSchematic(ItemStack.EMPTY);
                helper.assertTrue(count(sea, pos.west(), Items.OAK_PLANKS) == 1 && count(sea, pos.west(), Items.TORCH) == 1, "what it still had is lost");
            });
            sea.run(890, plan::run);
        }

        static void beams(GameTestHelper helper) {
            Sea sea = sea(helper, 8);
            boolean caves = ModList.get().isLoaded("alexscaves");
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 8, 5, 4), corner = at(sea, 3, 0, 0), gone = corner.offset(4, 2, 2);
            hut(sea, corner);
            BlockPos pos = CreateTests.Inside.pylon(sea, sea.player(-8, YARD, -8), Metal.INVAR, 0, 0);
            fuel(sea, pos);
            Map<BlockPos, BlockState> before = new HashMap<>();
            Plan plan = new Plan();
            plan.then(20, () -> {
                before.putAll(look(sea, from, to));
                mason(sea, pos).setSchematic(schematic(sea, "beams", from, to));
                items(sea).forEach(ItemEntity::discard);
            });
            for (int i = 0; i < 2; i++) {
                boolean mine = i == 1;
                plan.then(30, () -> {
                    if (!caves) return;
                    Vec3 middle = Vec3.atCenterOf(corner.offset(2, 2, 2));
                    if (mine) Caves.mine(sea.level, middle);
                    else Caves.beam(sea.level, middle);
                    int lost = different(sea, before, from);
                    // What is below the hut is not on the schematic.
                    items(sea).stream().filter(item -> item.getItem().is(Items.DIRT) || item.getItem().is(Items.STONE) || item.getItem().is(Items.COBBLESTONE)).forEach(ItemEntity::discard);
                    DevTest.LOG.info("MASON {}: {} gone, {} items", mine ? "mine" : "beam", lost, items(sea).size());
                    helper.assertTrue(lost > 20 && items(sea).isEmpty(), "gone " + lost + ", dropped " + items(sea));
                });
                plan.then(200, () -> helper.assertTrue(different(sea, before, from) == 0, "not all of it is back"));
            }
            // Nobody has asked about this one, so it does not know where it is.
            plan.then(5, () -> sea.level.setBlockAndUpdate(gone, Blocks.AIR.defaultBlockState()));
            plan.then(60, () -> {
                DevTest.LOG.info("MASON without a trace: {}, {} runes", mason(sea, pos).status(), mason(sea, pos).runes().size());
                helper.assertTrue(sea.level.getBlockState(gone).is(Content.STAND_IN) && mason(sea, pos).status() == Mason.Status.LACKING && mason(sea, pos).runes().size() == 1 && !mason(sea, pos).runes().getFirst().doom, "no red rune: " + mason(sea, pos).status());
                barrel(sea, at(sea, -1, 0, 0), new ItemStack(Items.OAK_PLANKS, 3));
            });
            plan.then(80, () -> helper.assertTrue(sea.level.getBlockState(gone).is(Blocks.OAK_PLANKS), "it does not take it from the barrel"));
            sea.run(880, plan::run);
        }

        static void repairs(GameTestHelper helper) {
            Sea sea = sea(helper, 4);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 5, 3, 2);
            for (int x = 3; x <= 5; x++) for (int y = 0; y < 3; y++) put(sea, at(sea, x, y, 0), Blocks.BRICKS.defaultBlockState());
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0), wrong = at(sea, 4, 1, 0), other = at(sea, 5, 0, 0);
            fuel(sea, pos);
            Plan plan = new Plan();
            plan.then(10, () -> {
                // Those of the last time may only be there now.
                items(sea).forEach(ItemEntity::discard);
                mason(sea, pos).setSchematic(schematic(sea, "wall", from, to));
                CreateTests.Inside.signal(sea, pos, true);
            });
            plan.then(30, () -> {
                put(sea, wrong, Blocks.CHEST.defaultBlockState());
                put(sea, other, Blocks.DIRT.defaultBlockState());
            });
            plan.then(60, () -> {
                // It cannot replace them, so it leaves them alone.
                helper.assertTrue(mason(sea, pos).runes().isEmpty() && sea.level.getBlockState(wrong).is(Blocks.CHEST), "it cannot replace that");
                put(sea, pos.west(), Blocks.BARREL.defaultBlockState());
                ((BarrelBlockEntity) sea.level.getBlockEntity(pos.west())).setItem(0, new ItemStack(Items.BRICKS, 1));
            });
            plan.then(45, () -> {
                Mason mason = mason(sea, pos);
                DevTest.LOG.info("MASON {} runes on what is in the way, {}", mason.runes().size(), mason.message().getString());
                helper.assertTrue(mason.runes().size() == 1 && mason.runes().getFirst().doom && sea.level.getBlockState(other).is(Blocks.DIRT), "no rune on what is in the way");
            });
            plan.then(Mason.DOOM + 60, () -> {
                BarrelBlockEntity barrel = (BarrelBlockEntity) sea.level.getBlockEntity(pos.west());
                int bricks = (sea.level.getBlockState(other).is(Blocks.BRICKS) ? 1 : 0) + (sea.level.getBlockState(wrong).is(Blocks.BRICKS) ? 1 : 0);
                DevTest.LOG.info("MASON {} replaced, {} dirt, {} chests, {} bricks, on the ground {}", bricks, barrel.countItem(Items.DIRT), barrel.countItem(Items.CHEST), barrel.countItem(Items.BRICKS), items(sea).stream().map(ItemEntity::getItem).toList());
                helper.assertTrue(bricks == 1 && barrel.countItem(Items.BRICKS) == 0 && barrel.countItem(Items.DIRT) + barrel.countItem(Items.CHEST) == 1 && items(sea).isEmpty(), "replaced " + bricks);
                barrel.setItem(7, new ItemStack(Items.BRICKS, 5));
            });
            plan.then(Mason.DOOM + 100, () -> {
                BarrelBlockEntity barrel = (BarrelBlockEntity) sea.level.getBlockEntity(pos.west());
                helper.assertTrue(sea.level.getBlockState(other).is(Blocks.BRICKS) && sea.level.getBlockState(wrong).is(Blocks.BRICKS) && barrel.countItem(Items.DIRT) == 1 && barrel.countItem(Items.CHEST) == 1 && barrel.countItem(Items.BRICKS) == 4, "not all replaced");
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.WATCHING, "still something to do: " + mason(sea, pos).status());
                // Too large, and without the pylon.
                mason(sea, pos).setSchematic(schematic(sea, "large", from, from.offset(24, 2, 2)));
            });
            plan.then(5, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.TOO_LARGE, "takes a large one: " + mason(sea, pos).status());
                mason(sea, pos).setSchematic(schematic(sea, "without", at(sea, 3, 0, 0), to));
            });
            plan.then(5, () -> {
                sea.level.destroyBlock(at(sea, 5, 2, 0), true);
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.NOT_INSIDE && items(sea).size() == 1, "watches over something else: " + mason(sea, pos).status());
                items(sea).forEach(ItemEntity::discard);
            });
            sea.run(890, plan::run);
        }

        static void hanging(GameTestHelper helper) {
            Sea sea = sea(helper, 12);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 8, 3, 6), row = at(sea, 3, 0, 1), wall = at(sea, 3, 0, 4);
            for (int i = 0; i < 6; i++) {
                put(sea, row.east(i), Blocks.STONE_BRICKS.defaultBlockState());
                put(sea, wall.offset(i, 1, 0), Blocks.STONE_BRICKS.defaultBlockState());
            }
            BlockState[] top = {Blocks.RAIL.defaultBlockState(), Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.REPEATER.defaultBlockState(), Blocks.COMPARATOR.defaultBlockState(), Blocks.TORCH.defaultBlockState(), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState()};
            BlockState[] side = {Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.SOUTH),
                    Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH), Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH), Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.SOUTH)};
            for (int i = 0; i < 6; i++) {
                put(sea, row.offset(i, 1, 0), top[i]);
                put(sea, wall.offset(i, 1, 1), side[i]);
            }
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0), chest = barrel(sea, pos.west());
            fuel(sea, pos);
            Map<BlockPos, BlockState> before = new HashMap<>();
            Plan plan = new Plan();
            plan.then(20, () -> {
                before.putAll(look(sea, from, to));
                mason(sea, pos).setSchematic(schematic(sea, "hanging", from, to));
                // What a run that has failed may have left.
                items(sea).forEach(ItemEntity::discard);
            });
            plan.then(30, () -> {
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.WATCHING && different(sea, before, from) == 0, "does not watch: " + mason(sea, pos).status());
                for (int i = 0; i < 6; i++) {
                    sea.level.destroyBlock(row.east(i), true);
                    sea.level.destroyBlock(wall.offset(i, 1, 0), true);
                }
            });
            plan.then(4, () -> {
                DevTest.LOG.info("MASON hanging: {} gone, dropped {}", different(sea, before, from), items(sea).stream().map(ItemEntity::getItem).toList());
                helper.assertTrue(different(sea, before, from) > 20, "still there");
                helper.assertTrue(items(sea).isEmpty(), "something has dropped");
            });
            plan.then(200, () -> {
                helper.assertTrue(different(sea, before, from) == 0 && items(sea).isEmpty(), "not all of it is back");
                for (Item item : List.of(Items.RAIL, Items.STONE_BRICKS, Items.LADDER)) helper.assertTrue(count(sea, chest, item) == 0, "one too many of " + item);
                // Somebody else has its own way to break things. The other one belongs to a player.
                sea.level.removeBlock(row.offset(0, 1, 0), false);
                Block.popResource(sea.level, row.offset(0, 1, 0), new ItemStack(Items.RAIL));
                sea.level.removeBlock(row.offset(4, 1, 0), false);
                player.drop(new ItemStack(Items.TORCH), false, true);
                items(sea).stream().filter(item -> item.getItem().is(Items.TORCH)).forEach(item -> item.setPos(Vec3.atCenterOf(row.offset(4, 1, 1))));
            });
            plan.then(120, () -> {
                DevTest.LOG.info("MASON loose: {} still gone, there are {}", different(sea, before, from), items(sea).stream().map(ItemEntity::getItem).toList());
                helper.assertTrue(sea.level.getBlockState(row.offset(0, 1, 0)).is(Blocks.RAIL) && items(sea).stream().noneMatch(item -> item.getItem().is(Items.RAIL)), "has not picked it up");
                helper.assertTrue(!sea.level.getBlockState(row.offset(4, 1, 0)).is(Blocks.TORCH) && items(sea).stream().anyMatch(item -> item.getItem().is(Items.TORCH)), "takes what somebody has thrown away");
                // Or the next run would find it.
                items(sea).forEach(ItemEntity::discard);
            });
            sea.run(690, plan::run);
        }

        static void special(GameTestHelper helper) {
            Sea sea = sea(helper, 5);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 8, 3, 6), pipe = at(sea, 3, 0, 0), start = at(sea, 2, 0, 3), end = at(sea, 6, 0, 3), farm = at(sea, 3, 0, 5), spawner = at(sea, 7, 0, 0);
            for (int i = 0; i < 3; i++) put(sea, pipe.east(i), AllBlocks.FLUID_PIPE.getDefaultState());
            for (int i = 0; i < 3; i++) put(sea, pipe.east(i), Block.updateFromNeighbourShapes(sea.level.getBlockState(pipe.east(i)), sea.level, pipe.east(i)));
            BlockState shaft = AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.Z);
            put(sea, start, shaft);
            put(sea, end, shaft);
            BeltConnectorItem.createBelts(sea.level, start, end);
            put(sea, farm, Blocks.FARMLAND.defaultBlockState());
            put(sea, farm.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
            put(sea, spawner, Blocks.SPAWNER.defaultBlockState());
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            fuel(sea, pos);
            BlockState[] joint = {null};
            Supplier<Integer> belt = () -> {
                int count = 0;
                for (int i = 0; i <= 4; i++) if (AllBlocks.BELT.has(sea.level.getBlockState(start.east(i)))) count++;
                return count;
            };
            Plan plan = new Plan();
            plan.then(20, () -> {
                joint[0] = sea.level.getBlockState(pipe.east());
                helper.assertTrue(belt.get() == 5 && joint[0].getValue(FluidPipeBlock.EAST) && joint[0].getValue(FluidPipeBlock.WEST), "nothing to watch over: " + belt.get() + ", " + joint[0]);
                mason(sea, pos).setSchematic(schematic(sea, "machine", from, to));
            });
            plan.then(30, () -> {
                player.gameMode.destroyBlock(pipe);
                player.gameMode.destroyBlock(start.east(2));
                DevTest.LOG.info("MASON {} pieces of the belt left, {} items", belt.get(), items(sea).size());
                helper.assertTrue(belt.get() == 0 && items(sea).isEmpty(), "the belt drops: " + items(sea));
                sea.level.destroyBlock(farm.above(), true);
                List<ItemEntity> harvest = items(sea);
                harvest.forEach(item -> DevTest.LOG.info("MASON harvest: {}", item.getItem()));
                helper.assertTrue(harvest.stream().anyMatch(item -> item.getItem().is(Items.WHEAT)), "keeps the harvest");
                harvest.forEach(ItemEntity::discard);
                player.gameMode.destroyBlock(spawner);
            });
            plan.then(90, () -> {
                BlockState crop = sea.level.getBlockState(farm.above());
                DevTest.LOG.info("MASON pipe {}, belt {}, crop {}, {}", sea.level.getBlockState(pipe.east()), belt.get(), crop, mason(sea, pos).message().getString());
                helper.assertTrue(AllBlocks.FLUID_PIPE.has(sea.level.getBlockState(pipe)) && sea.level.getBlockState(pipe.east()) == joint[0], "the pipe is not back");
                helper.assertTrue(belt.get() == 5, "the belt is not back: " + belt.get());
                helper.assertTrue(crop.is(Blocks.WHEAT) && crop.getValue(CropBlock.AGE) < 7 && sea.level.getBlockState(spawner).is(Blocks.SPAWNER), "not sown again");
                // Its end this time.
                player.gameMode.destroyBlock(end);
                player.gameMode.destroyBlock(start);
            });
            plan.then(80, () -> {
                helper.assertTrue(belt.get() == 5 && items(sea).isEmpty(), "the belt is not back from its end: " + belt.get() + ", " + items(sea));
                player.gameMode.destroyBlock(spawner);
                mason(sea, pos).setSchematic(ItemStack.EMPTY);
                helper.assertTrue(items(sea).stream().noneMatch(item -> item.getItem().is(Items.SPAWNER)), "gives away a spawner");
            });
            sea.run(690, plan::run);
        }

        static void zinc(GameTestHelper helper) {
            Sea sea = sea(helper, 6);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 5, 3, 2), wall = at(sea, 4, 0, 0), free = at(sea, 6, 0, 4);
            put(sea, wall, Blocks.BRICKS.defaultBlockState());
            put(sea, free, Blocks.BRICKS.defaultBlockState());
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0), zinc = CreateTests.Inside.pylon(sea, player, Metal.ZINC, 0, 6);
            fuel(sea, pos);
            sea.helper.assertTrue(CreateTests.Inside.fill(sea, zinc, CreateTests.Inside.molten("zinc"), 1000) == 1000, "takes no zinc");
            Supplier<Plating> plating = () -> (Plating) CreateTests.Inside.working(sea, zinc).pylon().job();
            boolean[] seen = new boolean[3];
            Plan plan = new Plan();
            plan.then(20, () -> mason(sea, pos).setSchematic(schematic(sea, "bricks", from, to)));
            plan.then(20, () -> {
                // It does not get this one, and has none.
                CreateTests.Inside.signal(sea, pos, false);
            });
            plan.then(5, () -> {
                for (int i = 0; i < 2; i++) player.gameMode.destroyBlock(wall);
                helper.assertTrue(sea.level.getBlockState(wall).isAir(), "still there");
                ItemStack schematic = popped(sea, pos);
                items(sea).forEach(ItemEntity::discard);
                CreateTests.Inside.signal(sea, pos, true);
                mason(sea, pos).setSchematic(schematic);
            });
            plan.then(Plating.QUICK + Plating.STRIKE + Plating.GROWTH + Mason.BACK + 40, () -> {
                DevTest.LOG.info("MASON zinc: grabbed {}, shut {}, back {}, at the wall {}", seen[0], seen[1], seen[2], sea.level.getBlockState(wall));
                helper.assertTrue(seen[0] && seen[1] && mason(sea, pos).captive() == null, "does not hold it");
                helper.assertTrue(sea.level.getBlockState(wall).is(Content.STAND_IN), "the zinc blaze has filled it anyway");
                helper.assertTrue(CreateTests.Inside.isOpen(sea, zinc), "still shut");
                for (int i = 0; i < 2; i++) player.gameMode.destroyBlock(free);
                helper.assertTrue(sea.level.getBlockState(free).isAir(), "still there as well");
            });
            plan.then(Plating.QUICK + Plating.STRIKE + Plating.GROWTH + 30, () -> helper.assertTrue(!sea.level.getBlockState(free).isAir() && sea.level.getBlockState(wall).is(Content.STAND_IN), "does not fill the others any more"));
            sea.run(690, tick -> {
                Mason mason = mason(sea, pos);
                if (mason != null && zinc.equals(mason.captive())) {
                    seen[0] = true;
                    if (Pylon.at(sea.level, zinc).isShut(sea.level) && !CreateTests.Inside.isOpen(sea, zinc)) seen[1] = true;
                } else if (seen[0]) seen[2] = true;
                return plan.run(tick) && plating.get() != null;
            });
        }

        static void tools(GameTestHelper helper) {
            Sea sea = sea(helper, 11);
            ServerPlayer player = sea.player(-8, YARD, -8);
            BlockPos from = at(sea, -2, 0, -2), to = at(sea, 7, 3, 2);
            for (int x = 3; x < 8; x++) put(sea, at(sea, x, 0, 0), Blocks.BRICKS.defaultBlockState());
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.INVAR, 0, 0);
            fuel(sea, pos);
            IntSupplier there = () -> (int) BlockPos.betweenClosedStream(at(sea, 3, 0, 0), at(sea, 7, 0, 0)).filter(at -> sea.level.getBlockState(at).is(Blocks.BRICKS)).count();
            // Everything that a tool with a magnet or the like would have in its inventory now.
            int[] had = {0};
            Consumer<BlockDropsEvent> magnet = event -> {
                if (event.getLevel() != sea.level || !event.getPos().closerThan(pos, 12)) return;
                event.getDrops().forEach(drop -> had[0] += drop.getItem().getCount());
                event.getDrops().clear();
            };
            Consumer<BlockEvent.BreakEvent> greedy = event -> {
                if (!event.getPos().equals(at(sea, 4, 0, 0))) return;
                Block.getDrops(event.getState(), sea.level, event.getPos(), null).forEach(drop -> had[0] += drop.getCount());
            };
            Plan plan = new Plan();
            plan.then(20, () -> {
                items(sea).forEach(ItemEntity::discard);
                mason(sea, pos).setSchematic(schematic(sea, "tools", from, to));
            });
            plan.then(30, () -> {
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, magnet);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, greedy);
                // One that picks up all that drops, one that takes it before anything is broken, one that asks nobody, and one that breaks it afterwards.
                player.gameMode.destroyBlock(at(sea, 3, 0, 0));
                player.gameMode.destroyBlock(at(sea, 4, 0, 0));
                for (int x = 5; x < 7; x++) Block.getDrops(sea.level.getBlockState(at(sea, x, 0, 0)), sea.level, at(sea, x, 0, 0), null).forEach(drop -> had[0] += drop.getCount());
                sea.level.removeBlock(at(sea, 5, 0, 0), false);
                sea.level.destroyBlock(at(sea, 6, 0, 0), false);
                NeoForge.EVENT_BUS.unregister(magnet);
                NeoForge.EVENT_BUS.unregister(greedy);
            });
            plan.then(100, () -> {
                DevTest.LOG.info("MASON tools: {} there, {} taken, {}, {} runes, {}", there.getAsInt(), had[0], items(sea), mason(sea, pos).runes().size(), sea.level.getBlockState(at(sea, 4, 0, 0)));
                helper.assertTrue(items(sea).isEmpty() && had[0] >= 3 && mason(sea, pos).runes().size() == 5 - there.getAsInt() && sea.level.getBlockState(at(sea, 3, 0, 0)).is(Blocks.BRICKS), "not as it should be: " + had[0]);
                helper.assertTrue(there.getAsInt() + had[0] <= 5 + 1, "there are more than before: " + there.getAsInt() + " " + had[0]);
                // By hand, right into the rune.
                BlockPos hole = at(sea, 5, 0, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRICKS));
                player.gameMode.useItemOn(player, sea.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(hole).add(0, 0.375, 0), Direction.UP, hole, false));
                helper.assertTrue(sea.level.getBlockState(hole).is(Blocks.BRICKS) && sea.level.getBlockState(hole.above()).isAir(), "it goes next to it: " + sea.level.getBlockState(hole));
            });
            sea.run(690, plan::run);
        }

        static void dry(GameTestHelper helper) {
            Sea sea = sea(helper, 10);
            BlockPos wall = at(sea, 4, 0, 0);
            put(sea, wall, Blocks.BRICKS.defaultBlockState());
            BlockPos pos = CreateTests.Inside.pylon(sea, sea.player(-8, YARD, -8), Metal.INVAR, 0, 0);
            // One sip is all it gets.
            CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("invar"), 1);
            int[] seen = {0, 0};
            sea.run(890, tick -> {
                if (tick == 5) {
                    items(sea).forEach(ItemEntity::discard);
                    mason(sea, pos).setSchematic(schematic(sea, "dry", at(sea, -1, 0, -1), at(sea, 5, 2, 1)));
                }
                if (tick > 8 && seen[0] == 0 && mason(sea, pos).status() == Mason.Status.WATCHING) seen[0] = tick;
                if (seen[0] == 0 || CreateTests.Inside.working(sea, pos).pylon().isFueled()) return false;
                if (seen[1] == 0) {
                    seen[1] = tick;
                    return false;
                }
                if (tick < seen[1] + 5) return false;
                DevTest.LOG.info("MASON dry after {} ticks: {}", seen[1], mason(sea, pos).status());
                popped(sea, pos);
                helper.assertTrue(mason(sea, pos).status() == Mason.Status.EMPTY, "still at it: " + mason(sea, pos).status());
                return true;
            });
        }

        static void wings(GameTestHelper helper) {
            Sea sea = sea(helper, 9);
            ServerPlayer player = sea.player(0, YARD, -16);
            // The hull, one block, and the wing behind it.
            BlockPos first = at(sea, -2, 0, -2), last = at(sea, 7, 3, 2), start = at(sea, 0, 1, 0);
            for (BlockPos pos : BlockPos.betweenClosed(first, at(sea, 2, 0, 2))) put(sea, pos, Blocks.OAK_PLANKS.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, 4, 0, -2), at(sea, 7, 0, 2))) put(sea, pos, Blocks.BRICKS.defaultBlockState());
            put(sea, at(sea, 3, 0, 0), Blocks.IRON_BLOCK.defaultBlockState());
            put(sea, start.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            put(sea, start.west(), Blocks.BARREL.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.INVAR), start.below());
            BlockPos[] ship = new BlockPos[4];
            Vec3 around = Vec3.atCenterOf(at(sea, 0, 0, 0));
            Plan plan = new Plan();
            plan.then(5, () -> Wrecks.scrap(sea.level, around, 40));
            plan.then(10, () -> {
                ship[0] = CreateTests.Inside.assemble(sea, first, last);
                ship[1] = ship[0].offset(start.subtract(first));
                ship[2] = ship[0].offset(5, 0, 2);
                ship[3] = ship[1].west();
            });
            plan.then(20, () -> {
                CreateTests.Inside.fill(sea, ship[1], CreateTests.Inside.molten("invar"), 1000);
                items(sea).forEach(ItemEntity::discard);
                mason(sea, ship[1]).setSchematic(schematic(sea, "wing", ship[0], ship[0].offset(last.subtract(first))));
            });
            plan.then(30, () -> {
                helper.assertTrue(mason(sea, ship[1]).status() == Mason.Status.WATCHING && sea.level.getBlockState(ship[2]).is(Blocks.IRON_BLOCK), "does not watch: " + mason(sea, ship[1]).status());
                // Broken, so it has it and puts it back.
                player.gameMode.destroyBlock(ship[2]);
                if (!sea.level.getBlockState(ship[2]).is(Content.STAND_IN)) sea.level.destroyBlock(ship[2], true);
                helper.assertTrue(sea.level.getBlockState(ship[2]).is(Content.STAND_IN), "nothing holds it: " + sea.level.getBlockState(ship[2]));
            });
            plan.then(60, () -> {
                helper.assertTrue(sea.level.getBlockState(ship[2]).is(Blocks.IRON_BLOCK) && Wrecks.near(sea.level, around, 40).size() == 1, "not back, " + Wrecks.near(sea.level, around, 40).size() + " parts");
                // Gone without a word, so it needs a new one.
                sea.level.setBlockAndUpdate(ship[2], Blocks.AIR.defaultBlockState());
            });
            plan.then(100, () -> {
                int parts = Wrecks.near(sea.level, around, 40).size();
                DevTest.LOG.info("MASON wing: {} parts, {}, {}", parts, mason(sea, ship[1]).status(), sea.level.getBlockState(ship[2]));
                helper.assertTrue(parts == 1 && mason(sea, ship[1]).status() == Mason.Status.LACKING && sea.level.getBlockState(ship[2]).is(Content.STAND_IN), "falls apart: " + parts);
                sea.level.destroyBlock(ship[2], true);
                helper.assertTrue(sea.level.getBlockState(ship[2]).is(Content.STAND_IN), "somebody can take it away");
                ((BarrelBlockEntity) sea.level.getBlockEntity(ship[3])).setItem(0, new ItemStack(Items.IRON_BLOCK));
            });
            plan.then(60, () -> {
                helper.assertTrue(sea.level.getBlockState(ship[2]).is(Blocks.IRON_BLOCK) && count(sea, ship[3], Items.IRON_BLOCK) == 0, "does not take the new one");
                sea.level.setBlockAndUpdate(ship[2], Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(ship[1].below(), Blocks.OAK_PLANKS.defaultBlockState());
            });
            plan.then(40, () -> {
                int parts = Wrecks.near(sea.level, around, 40).size();
                List<ItemStack> dropped = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(at(sea, 0, 0, 0)).inflate(40)).stream().map(ItemEntity::getItem).toList();
                DevTest.LOG.info("MASON wing, off: {} parts, {}, {}", parts, sea.level.getBlockState(ship[2]), dropped);
                helper.assertTrue(parts == 2 && sea.level.getBlockState(ship[2]).isAir() && mason(sea, ship[1]).schematic().isEmpty(), "still held: " + parts);
                helper.assertTrue(dropped.size() == 1 && dropped.getFirst().getItem() instanceof SchematicItem, "drops " + dropped);
            });
            sea.run(690, plan::run);
        }

        static void aboard(GameTestHelper helper) {
            Sea sea = sea(helper, 7);
            ServerPlayer player = sea.player(0, YARD, -16);
            BlockPos first = at(sea, -3, 0, -3), last = at(sea, 3, 3, 3), start = at(sea, 0, 1, 0);
            for (BlockPos pos : BlockPos.betweenClosed(first, at(sea, 3, 0, 3))) put(sea, pos, Blocks.OAK_PLANKS.defaultBlockState());
            put(sea, start.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int y = 1; y <= 3; y++) put(sea, at(sea, 3, y, 0), Blocks.OAK_FENCE.defaultBlockState());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.INVAR), start.below());
            helper.assertTrue(mason(sea, start) != null, "not placed on what becomes a ship");
            BlockPos[] ship = new BlockPos[2];
            Map<BlockPos, BlockState> before = new HashMap<>();
            Plan plan = new Plan();
            plan.then(5, () -> Wrecks.scrap(sea.level, Vec3.atCenterOf(at(sea, 0, 0, 0)), 40));
            plan.then(10, () -> {
                ship[0] = CreateTests.Inside.assemble(sea, first, last);
                ship[1] = ship[0].offset(start.subtract(first));
            });
            plan.then(20, () -> {
                BlockPos far = ship[0].offset(last.subtract(first));
                before.putAll(look(sea, ship[0], far));
                helper.assertTrue(mason(sea, ship[1]) != null && before.values().stream().filter(state -> state.is(Blocks.OAK_PLANKS)).count() == 48, "not all aboard");
                // The tank is only open from below, and there is a block.
                CreateTests.Inside.fill(sea, ship[1], CreateTests.Inside.molten("invar"), 1000);
                mason(sea, ship[1]).setSchematic(schematic(sea, "ship", ship[0], far));
            });
            plan.then(30, () -> {
                helper.assertTrue(mason(sea, ship[1]).status() == Mason.Status.WATCHING, "does not watch aboard: " + mason(sea, ship[1]).status());
                Vec3 real = SubLevels.outside(sea.level, ship[0], Vec3.atCenterOf(ship[0].offset(6, 2, 4)));
                sea.level.explode(null, real.x, real.y, real.z, 3, Level.ExplosionInteraction.TNT);
                int lost = different(sea, before, ship[0]);
                DevTest.LOG.info("MASON ship: {} gone", lost);
                helper.assertTrue(lost > 3, "the blast does not reach it: " + lost);
            });
            plan.then(150, () -> {
                int left = different(sea, before, ship[0]);
                // What the blast has cut off from the rest is a ship of its own now, and not broken.
                int wrecks = Wrecks.near(sea.level, Vec3.atCenterOf(at(sea, 0, 0, 0)), 40).size() - 1;
                if (left > 0) DevTest.LOG.info("MASON ship: {} not back, {} wrecks, {}", left, wrecks, mason(sea, ship[1]).status());
                helper.assertTrue(left == 0 || wrecks > 0 && mason(sea, ship[1]).status() == Mason.Status.LACKING && mason(sea, ship[1]).runes().size() == left, left + " are not back aboard");
            });
            sea.run(690, plan::run);
        }
    }
}

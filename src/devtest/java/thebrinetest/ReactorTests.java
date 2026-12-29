package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.compat.create.Irradiated;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Reactor;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** The pylon of a uranium blaze with Create, and with Create Connected, Legendary Survival Overhaul, Alex's Caves and Sable if they are there. */
@GameTestHolder("the_brine_reactor")
@PrefixGameTestTemplate(false)
public final class ReactorTests {
    private ReactorTests() {
    }

    /** Another level of heat for each of them, no matter what is below. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void heatsBoilers(GameTestHelper helper) {
        Inside.boilers(helper);
    }

    /** The boilers of Create Connected lie on their side. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void heatsVessels(GameTestHelper helper) {
        Inside.vessels(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void heatsBasins(GameTestHelper helper) {
        Inside.basins(helper);
    }

    /** One every three seconds, and all of them stay hot. */
    @GameTest(template = "pad", timeoutTicks = 4900)
    public static void superheats(GameTestHelper helper) {
        Inside.superheats(helper);
    }

    /** With irons that make the heat last twice as long, it can look after twice as many. */
    @GameTest(template = "pad", timeoutTicks = 6500)
    public static void ironHelps(GameTestHelper helper) {
        Inside.iron(helper);
    }

    /** Nobody is shot at who is hot for another ten seconds, but one that is only hot from a cake is. */
    @GameTest(template = "pad", timeoutTicks = 2700)
    public static void sparesHotOnes(GameTestHelper helper) {
        Inside.spares(helper);
    }

    /** A burner goes on with its own fuel after that. */
    @GameTest(template = "pad", timeoutTicks = 800)
    public static void burnerFuel(GameTestHelper helper) {
        Inside.fuel(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void radiates(GameTestHelper helper) {
        Inside.radiates(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void veryHot(GameTestHelper helper) {
        Inside.hot(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void burnerClicks(GameTestHelper helper) {
        Inside.clicks(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 600, batch = "ships")
    public static void reactorAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        static Sea sea(GameTestHelper helper, int index, int size) {
            Sea sea = CreateTests.Inside.sea(helper, index, size);
            // Tanks and burners remember a lot, and those of the last time are still there.
            for (BlockPos pos : BlockPos.betweenClosed(at(sea, -size, 0, -size), at(sea, size, 10, size))) if (!sea.level.getBlockState(pos).isAir()) sea.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(at(sea, 0, 0, 0)).inflate(size + 2)).forEach(ItemEntity::discard);
            return sea;
        }

        static BlockPos at(Sea sea, int x, int y, int z) {
            return CreateTests.Inside.at(sea, x, z).above(y);
        }

        static ItemStack full(Sea sea, ServerPlayer player) {
            ItemStack full = MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, Metal.URANIUM, 0, -20)), Content.BLAZE_PYLON_ITEM.get());
            sea.helper.assertTrue(full.has(Content.SOUL.get()), "it did not go in");
            return full;
        }

        /** Puts one against this side of a block, like a player does. */
        static BlockPos attach(Sea sea, ServerPlayer player, BlockPos block, Direction side) {
            PylonTests.useOn(player, full(sea, player), block, side);
            BlockPos pos = block.relative(side);
            sea.helper.assertTrue(reactor(sea, pos) != null, "not placed: " + sea.level.getBlockState(pos));
            sea.helper.assertTrue(Pylon.at(sea.level, pos).mount().base() == side.getOpposite(), "wrong way round");
            return pos;
        }

        static Reactor reactor(Sea sea, BlockPos pos) {
            Pylon pylon = Pylon.at(sea.level, pos);
            return pylon != null && pylon.job() instanceof Reactor reactor ? reactor : null;
        }

        /** What it has of its own. */
        private static int fuel(BlazeBurnerBlockEntity burner) {
            return burner.saveWithoutMetadata(burner.getLevel().registryAccess()).getInt("burnTimeRemaining");
        }

        static void fuel(Sea sea, BlockPos pos) {
            Pylon pylon = Pylon.at(sea.level, pos);
            sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, pylon.mount().base()).fill(new FluidStack(CreateTests.Inside.molten("uranium"), 1000), IFluidHandler.FluidAction.EXECUTE);
            sea.helper.assertTrue(!CreateTests.Inside.working(sea, pos).fuel().isEmpty(), "takes no uranium");
        }

        /** One that stays this hot. */
        static BlazeBurnerBlockEntity burner(Sea sea, BlockPos pos, HeatLevel heat) {
            sea.level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, heat));
            BlazeBurnerBlockEntity burner = (BlazeBurnerBlockEntity) sea.level.getBlockEntity(pos);
            burner.isCreative = heat != HeatLevel.SMOULDERING;
            return burner;
        }

        static HeatLevel heat(Sea sea, BlockPos pos) {
            return BlazeBurnerBlock.getHeatLevelOf(sea.level.getBlockState(pos));
        }

        static int active(Sea sea, BlockPos tank) {
            return ((FluidTankBlockEntity) sea.level.getBlockEntity(tank)).getControllerBE().boiler.activeHeat;
        }

        static void engine(Sea sea, BlockPos tank, Direction side) {
            sea.level.setBlockAndUpdate(tank.relative(side), AllBlocks.STEAM_ENGINE.getDefaultState().setValue(SteamEngineBlock.FACE, AttachFace.WALL).setValue(SteamEngineBlock.FACING, side));
        }

        // Heat

        static void boilers(GameTestHelper helper) {
            Sea sea = sea(helper, 0, 24);
            ServerPlayer player = sea.player(10, YARD, 10);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) burner(sea, at(sea, x, 0, z), HeatLevel.KINDLED);
            for (int y = 1; y <= 6; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) sea.level.setBlockAndUpdate(at(sea, x, y, z), AllBlocks.FLUID_TANK.getDefaultState());
            BlockPos tank = at(sea, 0, 3, 0), lone = at(sea, 12, 2, 0);
            engine(sea, at(sea, 0, 3, -1), Direction.NORTH);
            // One without any fire.
            for (int y = 2; y <= 5; y++) sea.level.setBlockAndUpdate(at(sea, 12, y, 0), AllBlocks.FLUID_TANK.getDefaultState());
            engine(sea, at(sea, 12, 3, 0), Direction.NORTH);
            BlockPos[] pylons = new BlockPos[4];
            int[] seen = {-1, -1};
            sea.run(200, tick -> {
                if (active(sea, tank) != seen[0] || active(sea, lone) != seen[1]) DevTest.LOG.info("REACTOR boilers {}: heat {} and {}", tick, seen[0] = active(sea, tank), seen[1] = active(sea, lone));
                if (tick == 10) {
                    helper.assertTrue(active(sea, tank) == 9 && active(sea, lone) == 0, "usually " + active(sea, tank) + " and " + active(sea, lone));
                    pylons[0] = attach(sea, player, at(sea, 1, 4, 0), Direction.EAST);
                    pylons[1] = attach(sea, player, at(sea, -1, 6, 1), Direction.UP);
                    pylons[2] = attach(sea, player, lone, Direction.DOWN);
                }
                if (tick == 20) {
                    helper.assertTrue(active(sea, tank) == 9 && active(sea, lone) == 0, "without a signal " + active(sea, tank) + " and " + active(sea, lone));
                    for (Direction side : new Direction[]{Direction.EAST, Direction.WEST}) sea.level.setBlockAndUpdate(pylons[1].relative(side), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    sea.level.setBlockAndUpdate(pylons[0].below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    sea.level.setBlockAndUpdate(pylons[2].east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
                if (tick == 30) {
                    helper.assertTrue(active(sea, tank) == 11 && active(sea, lone) == 1, "with a signal " + active(sea, tank) + " and " + active(sea, lone));
                    // With fuel as well, but not more than that.
                    fuel(sea, pylons[1]);
                    fuel(sea, pylons[0]);
                }
                if (tick == 40) {
                    helper.assertTrue(active(sea, tank) == 11 && Pylon.at(sea.level, pylons[0]).isFueled(), "with fuel " + active(sea, tank));
                    sea.level.removeBlock(pylons[0].below(), false);
                }
                if (tick == 45) {
                    helper.assertTrue(active(sea, tank) == 10, "one off: " + active(sea, tank));
                    // Something new to look at does not make it forget the other one.
                    sea.level.setBlockAndUpdate(at(sea, 0, 0, 0), Blocks.STONE.defaultBlockState());
                }
                if (tick == 50) {
                    helper.assertTrue(active(sea, tank) == 9, "one burner less: " + active(sea, tank));
                    sea.level.removeBlock(pylons[1], false);
                }
                if (tick == 55) {
                    helper.assertTrue(active(sea, tank) == 8, "gone: " + active(sea, tank));
                    // There is another tank, and with that it is a different boiler.
                    sea.level.setBlockAndUpdate(at(sea, 12, 6, 0), AllBlocks.FLUID_TANK.getDefaultState());
                    // Never more than there can be.
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) burner(sea, at(sea, x, 0, z), HeatLevel.SEETHING);
                    sea.level.setBlockAndUpdate(pylons[0].below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
                if (tick < 85) return false;
                helper.assertTrue(active(sea, tank) == 18 && active(sea, lone) == 1, "in the end " + active(sea, tank) + " and " + active(sea, lone));
                return true;
            });
        }

        static void vessels(GameTestHelper helper) {
            Sea sea = sea(helper, 1, 16);
            if (!ModList.get().isLoaded("create_connected")) {
                sea.run(10, tick -> true);
                return;
            }
            ServerPlayer player = sea.player(6, YARD, 10);
            BlockState vessel = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create_connected:fluid_vessel")).defaultBlockState();
            for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) for (int along = 0; along < 5; along++) for (int y = 1; y <= 2; y++) for (int side = 0; side < 2; side++)
                sea.level.setBlockAndUpdate(axis == Direction.Axis.X ? at(sea, along - 8, y, side) : at(sea, 4 + side, y, along), vessel.setValue(BlockStateProperties.HORIZONTAL_AXIS, axis));
            BlockPos[] ends = {at(sea, -8, 1, 0), at(sea, 4, 1, 0)}, pylons = new BlockPos[2];
            for (int i = 0; i < 2; i++) for (int n = 0; n < 3; n++) burner(sea, i == 0 ? at(sea, n - 8, 0, 0) : at(sea, 4, 0, n), HeatLevel.KINDLED);
            engine(sea, at(sea, -6, 2, 0), Direction.NORTH);
            engine(sea, at(sea, 5, 2, 2), Direction.EAST);
            int[] before = new int[2];
            sea.run(100, tick -> {
                if (tick == 10) {
                    for (int i = 0; i < 2; i++) before[i] = active(sea, ends[i]);
                    helper.assertTrue(before[0] > 0 && before[0] == before[1], "no boilers: " + before[0] + " and " + before[1]);
                    // Far away from the block that knows about all of it.
                    pylons[0] = attach(sea, player, at(sea, -4, 2, 1), Direction.EAST);
                    pylons[1] = attach(sea, player, at(sea, 5, 2, 4), Direction.UP);
                    sea.level.setBlockAndUpdate(pylons[0].below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    sea.level.setBlockAndUpdate(pylons[1].east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
                if (tick == 20) {
                    DevTest.LOG.info("REACTOR vessels: {} and {} with 3 burners, {} and {} with a pylon", before[0], before[1], active(sea, ends[0]), active(sea, ends[1]));
                    for (int i = 0; i < 2; i++) helper.assertTrue(active(sea, ends[i]) == before[i] + 1, "heat " + i + ": " + active(sea, ends[i]));
                    for (BlockPos pos : pylons) sea.level.removeBlock(pos, false);
                }
                if (tick < 30) return false;
                for (int i = 0; i < 2; i++) helper.assertTrue(active(sea, ends[i]) == before[i], "still hot " + i + ": " + active(sea, ends[i]));
                return true;
            });
        }

        static Recipe<?> recipe(Sea sea, String name) {
            return sea.level.getRecipeManager().byKey(ResourceLocation.parse("create:mixing/" + name)).orElseThrow().value();
        }

        static void basins(GameTestHelper helper) {
            Sea sea = sea(helper, 2, 16);
            ServerPlayer player = sea.player(8, YARD, 8);
            BlockPos basin = at(sea, 0, 1, 0), hot = at(sea, 8, 1, 0);
            sea.level.setBlockAndUpdate(basin, AllBlocks.BASIN.getDefaultState());
            sea.level.setBlockAndUpdate(hot, AllBlocks.BASIN.getDefaultState());
            burner(sea, hot.below(), HeatLevel.SEETHING);
            // A mixer above it with a motor next to it.
            sea.level.setBlockAndUpdate(basin.above(2), AllBlocks.MECHANICAL_MIXER.getDefaultState());
            sea.level.setBlockAndUpdate(basin.offset(0, 1, -1), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP));
            sea.level.setBlockAndUpdate(basin.offset(0, 2, -1), AllBlocks.COGWHEEL.getDefaultState());
            ((SmartBlockEntity) sea.level.getBlockEntity(basin.offset(0, 1, -1))).getBehaviour(ScrollValueBehaviour.TYPE).setValue(128);
            BasinBlockEntity one = (BasinBlockEntity) sea.level.getBlockEntity(basin), other = (BasinBlockEntity) sea.level.getBlockEntity(hot);
            for (BasinBlockEntity entity : List.of(one, other)) {
                entity.inputInventory.insertItem(0, new ItemStack(Items.COPPER_INGOT, 4), false);
                entity.inputInventory.insertItem(1, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:zinc_ingot")), 4), false);
            }
            BlockPos[] pylon = new BlockPos[2];
            int[] seen = {-1};
            sea.run(900, tick -> {
                int brass = CreateTests.Inside.count(sea, basin, BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:brass_ingot"))) + 100 * CreateTests.Inside.count(sea, basin, Items.COPPER_INGOT);
                if (brass != seen[0]) DevTest.LOG.info("REACTOR basin {}: {} copper, {} brass", tick, (seen[0] = brass) / 100, brass % 100);
                if (tick == 60) {
                    MechanicalMixerBlockEntity mixer = (MechanicalMixerBlockEntity) sea.level.getBlockEntity(basin.above(2));
                    helper.assertTrue(Math.abs(mixer.getSpeed()) >= 30, "the mixer does not turn: " + mixer.getSpeed());
                    helper.assertTrue(!BasinRecipe.match(one, recipe(sea, "brass_ingot")), "hot without anything");
                    pylon[0] = attach(sea, player, basin, Direction.EAST);
                    pylon[1] = attach(sea, player, hot, Direction.EAST);
                    for (BlockPos pos : pylon) sea.level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                }
                if (tick < 64) return false;
                if (tick == 64) {
                    helper.assertTrue(BasinRecipe.match(one, recipe(sea, "brass_ingot")), "not hot");
                    // It does not cool down one that is even hotter, but it does not get any hotter from it either.
                    helper.assertTrue(BasinRecipe.match(other, recipe(sea, "brass_ingot")) && heat(sea, hot.below()) == HeatLevel.SEETHING, "the other one is not hot any more");
                }
                int made = CreateTests.Inside.count(sea, basin, BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:brass_ingot")));
                if (made < 8) return false;
                DevTest.LOG.info("REACTOR basins: 8 brass by {}", tick);
                sea.level.removeBlock(pylon[0].below(), false);
                return true;
            });
        }

        // The beam

        static void superheats(GameTestHelper helper) {
            Sea sea = sea(helper, 3, 24);
            ServerPlayer player = sea.player(20, YARD, 20);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.URANIUM, 0, 0);
            List<BlockPos> burners = new ArrayList<>();
            for (int i = 0; i < 18; i++) {
                BlockPos at = at(sea, i % 9 - 4, i % 3, i < 9 ? -8 : 7);
                burner(sea, at, HeatLevel.SMOULDERING);
                burners.add(at);
            }
            // Out of reach, and one behind a wall.
            BlockPos far = at(sea, 17, 0, 0);
            burner(sea, far, HeatLevel.SMOULDERING);
            for (int x = -6; x <= 6; x++) for (int y = 0; y < 4; y++) sea.level.setBlockAndUpdate(at(sea, x, y, 4), Blocks.OBSIDIAN.defaultBlockState());
            List<BlockPos> all = new ArrayList<>(burners);
            all.add(3, far);
            ArmPlacement.assignBurners(sea.level, pos, all);
            helper.assertTrue(reactor(sea, pos).burners().size() == 18, "takes " + reactor(sea, pos).burners().size());
            int[] state = {0, 0, 0, 0};
            sea.run(4600, tick -> {
                if (tick == 40) {
                    helper.assertTrue(burners.stream().allMatch(burner -> heat(sea, burner) == HeatLevel.SMOULDERING), "hot without fuel");
                    fuel(sea, pos);
                }
                int hot = (int) burners.stream().filter(burner -> heat(sea, burner) == HeatLevel.SEETHING).count();
                if (hot > state[0]) {
                    if (state[0] > 0) helper.assertTrue(tick - state[1] == 60, "it took " + (tick - state[1]) + " ticks");
                    state[0] = hot;
                    state[1] = tick;
                    // In that order.
                    helper.assertTrue(heat(sea, burners.get(hot - 1)) == HeatLevel.SEETHING, "wrong one");
                }
                // They never go out again, even if it is not the beam that they are waiting for.
                helper.assertTrue(hot == state[0] || tick > 3300, "one went out at " + tick);
                helper.assertTrue(heat(sea, far) == HeatLevel.SMOULDERING, "it reaches the one far away");
                if (hot == 18 && state[2] == 0) DevTest.LOG.info("REACTOR all 18 are superheated by {}", state[2] = tick);
                if (tick > 40 && tick < 2600 && tick % 500 == 0) CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("uranium"), 1000);
                if (tick < 2600) return false;
                if (state[3] == 0) {
                    helper.assertTrue(hot == 18, "only " + hot);
                    state[3] = tick;
                    CompoundTag tag = CreateTests.Inside.working(sea, pos).saveWithFullMetadata(sea.level.registryAccess());
                    CreateTests.Inside.working(sea, pos).loadWithComponents(tag, sea.level.registryAccess());
                    helper.assertTrue(reactor(sea, pos).burners().size() == 18, "forgot its burners");
                    // Two of them are gone, and it goes on with the others.
                    sea.level.removeBlock(burners.get(17), false);
                    sea.level.removeBlock(burners.get(16), false);
                    burners.subList(16, 18).clear();
                    state[0] = 16;
                }
                // They are all hot for as long as there is a signal, and for another minute.
                if (tick == 3300) CreateTests.Inside.signal(sea, pos, false);
                if (tick == 3300 + 1100) helper.assertTrue(hot > 0 && hot < 16, "still " + hot);
                if (tick > 3300) state[0] = hot;
                if (tick < 3300 + 1210) return false;
                helper.assertTrue(hot == 0, "they do not cool down: " + hot);
                return true;
            });
        }

        static void spares(GameTestHelper helper) {
            Sea sea = sea(helper, 9, 16);
            ServerPlayer player = sea.player(12, YARD, 12);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.URANIUM, 0, 0);
            List<BlockPos> burners = List.of(at(sea, 4, 0, 0), at(sea, -4, 0, 0), at(sea, 0, 0, 6));
            for (BlockPos burner : burners) burner(sea, burner, burner == burners.get(2) ? HeatLevel.SEETHING : HeatLevel.SMOULDERING);
            ArmPlacement.assignBurners(sea.level, pos, burners);
            int[] left = new int[3], hits = new int[3], idle = {0, Integer.MAX_VALUE};
            sea.run(2500, tick -> {
                if (tick % 500 == 1) CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("uranium"), 1000);
                for (int i = 0; i < 3; i++) {
                    int now = ((Irradiated) sea.level.getBlockEntity(burners.get(i))).theBrine$irradiation();
                    if (now > left[i]) {
                        helper.assertTrue(left[i] < 200 && (hits[i] == 0 || left[i] > 0), "hit " + i + " with " + left[i] + " ticks left");
                        if (hits[i]++ > 0) idle[1] = Math.min(idle[1], left[i]);
                    }
                    left[i] = now;
                }
                if (reactor(sea, pos).ticks(0) < 0) idle[0]++;
                if (tick < 2450) return false;
                DevTest.LOG.info("REACTOR three burners were hit {} times, with at least {} ticks left, and nothing to do for {} ticks", Arrays.toString(hits), idle[1], idle[0]);
                helper.assertTrue(Arrays.equals(hits, new int[]{3, 3, 3}) && idle[0] > 1700, "hit " + Arrays.toString(hits) + ", idle for " + idle[0]);
                return true;
            });
        }

        /** Four irons with fuel look after nine burners each, and one uranium keeps all of them hot. */
        static void iron(GameTestHelper helper) {
            Sea sea = sea(helper, 10, 16);
            ServerPlayer player = sea.player(14, YARD, 0);
            BlockPos pos = CreateTests.Inside.pylon(sea, player, Metal.URANIUM, 0, 0);
            List<BlockPos> burners = new ArrayList<>(), irons = new ArrayList<>();
            for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
                List<BlockPos> own = new ArrayList<>(List.of(at(sea, 7 * x, 0, 7 * z)));
                for (int i = -2; i <= 2; i += 2) for (int j = -2; j <= 2; j += 2) if (i != 0 || j != 0) own.add(at(sea, 4 * x + i, 0, 4 * z + j));
                own.forEach(burner -> burner(sea, burner, HeatLevel.SMOULDERING));
                BlockPos iron = CreateTests.Inside.pylon(sea, player, Metal.IRON, 4 * x, 4 * z);
                ArmPlacement.assignBurners(sea.level, iron, own);
                irons.add(iron);
                burners.addAll(own);
            }
            ArmPlacement.assignBurners(sea.level, pos, burners);
            int[] fewest = {99};
            sea.run(6300, tick -> {
                if (tick % 500 == 1 && tick < 5500) {
                    CreateTests.Inside.fill(sea, pos, CreateTests.Inside.molten("uranium"), 1000);
                    for (BlockPos iron : irons) CreateTests.Inside.fill(sea, iron, CreateTests.Inside.molten("iron"), 1000);
                }
                int hot = (int) burners.stream().filter(burner -> heat(sea, burner) == HeatLevel.SEETHING).count();
                if (tick > 2300 && tick < 5000) fewest[0] = Math.min(fewest[0], hot);
                if (tick % 600 == 0) DevTest.LOG.info("REACTOR with irons: {} of {} are hot after {}", hot, burners.size(), tick);
                if (tick == 5000) {
                    helper.assertTrue(fewest[0] == 36, "only " + fewest[0]);
                    // Without the irons it goes back to what it can do alone.
                    for (BlockPos iron : irons) CreateTests.Inside.signal(sea, iron, false);
                }
                if (tick < 6250) return false;
                helper.assertTrue(hot >= 16 && hot <= 21, "still " + hot + " without the irons");
                return true;
            });
        }

        static void fuel(GameTestHelper helper) {
            Sea sea = sea(helper, 4, 12);
            sea.player(8, YARD, 8);
            BlockPos[] at = {at(sea, 0, 0, 0), at(sea, 2, 0, 0), at(sea, 4, 0, 0), at(sea, 6, 0, 0)};
            BlazeBurnerBlockEntity[] burners = new BlazeBurnerBlockEntity[4];
            for (int i = 0; i < 4; i++) burners[i] = burner(sea, at[i], i == 3 ? HeatLevel.KINDLED : HeatLevel.SMOULDERING);
            ItemStack coal = new ItemStack(Items.COAL, 64), cake = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:blaze_cake")), 64);
            BlazeBurnerBlock.tryInsert(sea.level.getBlockState(at[1]), sea.level, at[1], coal, false, false, false);
            BlazeBurnerBlock.tryInsert(sea.level.getBlockState(at[2]), sea.level, at[2], cake, false, false, false);
            int[] left = new int[4];
            HeatLevel[] usual = {HeatLevel.SMOULDERING, HeatLevel.KINDLED, HeatLevel.SEETHING, HeatLevel.KINDLED};
            sea.run(300, tick -> {
                if (tick == 5) for (int i = 0; i < 4; i++) {
                    helper.assertTrue(heat(sea, at[i]) == usual[i], "burner " + i + " starts as " + heat(sea, at[i]));
                    left[i] = fuel(burners[i]);
                    ((Irradiated) burners[i]).theBrine$irradiate(100);
                    CompoundTag shown = burners[i].getUpdateTag(sea.level.registryAccess());
                    helper.assertTrue(shown.getInt("TheBrineIrradiated") > 0, "nobody sees it: " + shown);
                    // This is what Jade Addons shows.
                    helper.assertTrue(burners[i].getActiveFuel() == BlazeBurnerBlockEntity.FuelType.SPECIAL && burners[i].getRemainingBurnTime() == 100, "shows the wrong time: " + burners[i].getRemainingBurnTime());
                }
                if (tick > 5 && tick < 104) for (int i = 0; i < 4; i++) helper.assertTrue(heat(sea, at[i]) == HeatLevel.SEETHING && ((Irradiated) burners[i]).theBrine$isIrradiated(), "burner " + i + " is " + heat(sea, at[i]) + " at " + tick);
                // More fuel does not change that, but it is there afterwards.
                if (tick == 50) {
                    BlazeBurnerBlock.tryInsert(sea.level.getBlockState(at[0]), sea.level, at[0], coal, false, false, false);
                    helper.assertTrue(fuel(burners[0]) == 1600, "no room for coal");
                    // Saved and loaded again.
                    CompoundTag tag = burners[1].saveWithFullMetadata(sea.level.registryAccess());
                    burners[1].loadWithComponents(tag, sea.level.registryAccess());
                }
                if (tick < 108) return false;
                if (tick == 108) DevTest.LOG.info("REACTOR burners: {} {} {} {}, fuel {} {} {} (before {} {})", heat(sea, at[0]), heat(sea, at[1]), heat(sea, at[2]), heat(sea, at[3]), fuel(burners[0]), fuel(burners[1]), fuel(burners[2]), left[1], left[2]);
                usual[0] = HeatLevel.KINDLED;
                for (int i = 0; i < 4; i++) helper.assertTrue(heat(sea, at[i]) == usual[i] && !((Irradiated) burners[i]).theBrine$isIrradiated(), "burner " + i + " ends as " + heat(sea, at[i]));
                for (int i = 1; i < 3; i++) helper.assertTrue(left[i] - fuel(burners[i]) < 12, "burner " + i + " has used up " + (left[i] - fuel(burners[i])));
                return true;
            });
        }

        // Radiation

        static boolean isIll(LivingEntity entity) {
            return Content.IRRADIATED.isBound() ? entity.hasEffect(Content.IRRADIATED) : entity.hasEffect(MobEffects.POISON);
        }

        static int power(LivingEntity entity) {
            return Content.IRRADIATED.isBound() ? entity.getEffect(Content.IRRADIATED).getAmplifier() : entity.getEffect(MobEffects.POISON).getAmplifier();
        }

        static void radiates(GameTestHelper helper) {
            Sea sea = sea(helper, 5, 20);
            ServerPlayer owner = sea.player(3, YARD, 0);
            BlockPos pos = CreateTests.Inside.pylon(sea, owner, Metal.URANIUM, 0, 0);
            CreateTests.Inside.signal(sea, pos, false);
            LivingEntity near = sea.still(EntityType.COW, -3.5, YARD, 0.5), middle = sea.still(EntityType.COW, -9.5, YARD, 0.5), far = sea.still(EntityType.COW, -15.5, YARD, 0.5), other = MetalTests.blaze(sea, Metal.URANIUM, 0.5, 3.5);
            ((Mob) other).setNoAi(true);
            for (int y = 0; y < 3; y++) for (int z = -2; z <= 2; z++) sea.level.setBlockAndUpdate(at(sea, -2, y, z), Blocks.STONE.defaultBlockState());
            int[] weak = {0};
            sea.run(300, tick -> {
                if (tick == 60) {
                    helper.assertTrue(!isIll(near) && !isIll(owner), "idle, but not safe");
                    CreateTests.Inside.signal(sea, pos, true);
                }
                if (tick == 110) {
                    helper.assertTrue(isIll(near) && isIll(owner) && !isIll(middle) && !isIll(far) && !isIll(other), "without fuel: " + isIll(near) + isIll(owner) + isIll(middle) + isIll(far) + isIll(other));
                    weak[0] = power(near);
                    fuel(sea, pos);
                }
                if (tick < 160) return false;
                helper.assertTrue(isIll(near) && isIll(owner) && isIll(middle) && !isIll(far) && !isIll(other), "with fuel: " + isIll(near) + isIll(owner) + isIll(middle) + isIll(far) + isIll(other));
                DevTest.LOG.info("REACTOR radiation: {} without fuel, {} with it, Alex's Caves {}", weak[0], power(near), Content.IRRADIATED.isBound());
                helper.assertTrue(power(near) > weak[0], "not worse: " + power(near));
                return true;
            });
        }

        static void hot(GameTestHelper helper) {
            Sea sea = sea(helper, 6, 12);
            ServerPlayer owner = sea.player(8, YARD, 8);
            BlockPos pos = CreateTests.Inside.pylon(sea, owner, Metal.URANIUM, 0, 0), lava = at(sea, -8, 0, 0);
            CreateTests.Inside.signal(sea, pos, false);
            boolean loaded = ModList.get().isLoaded("legendarysurvivaloverhaul");
            float[] before = {0};
            sea.run(60, tick -> {
                if (!loaded) return true;
                if (tick == 10) {
                    before[0] = Outside.temperature(sea, pos.offset(2, 0, 0));
                    CreateTests.Inside.signal(sea, pos, true);
                    sea.level.setBlockAndUpdate(lava, Blocks.CAMPFIRE.defaultBlockState());
                }
                if (tick < 20) return false;
                float now = Outside.temperature(sea, pos.offset(2, 0, 0)), fire = Outside.temperature(sea, lava.offset(2, 0, 0));
                DevTest.LOG.info("REACTOR temperature: {} next to an idle one, {} while it is at work, {} next to a campfire", before[0], now, fire);
                helper.assertTrue(now > before[0] + 8 && now > fire, "not hot");
                return true;
            });
        }

        // Choosing

        static void clicks(GameTestHelper helper) {
            Sea sea = sea(helper, 7, 12);
            ServerPlayer player = sea.player(3, YARD, 0);
            BlockPos full = at(sea, 0, 0, 0), empty = at(sea, 0, 0, 4);
            burner(sea, full, HeatLevel.SMOULDERING);
            sea.level.setBlockAndUpdate(empty, AllBlocks.BLAZE_BURNER.getDefaultState());
            ItemStack uranium = full(sea, player);
            helper.assertTrue(ArmPlacement.isChoosing(uranium, sea.level, full) && !ArmPlacement.isChoosing(uranium, sea.level, empty) && !ArmPlacement.isChoosing(new ItemStack(Content.BLAZE_PYLON_ITEM.get()), sea.level, full), "takes the wrong ones for burners");
            PylonTests.useOn(player, uranium, full, Direction.UP);
            helper.assertTrue(sea.level.getBlockState(full.above()).isAir() && uranium.getCount() == 1, "placed it on the burner");
            sea.run(20, tick -> tick > 3);
        }

        /** Together with everything around it on a sub-level. */
        static void aboard(GameTestHelper helper) {
            Sea sea = sea(helper, 8, 16);
            if (!ModList.get().isLoaded("sable")) {
                sea.run(10, tick -> true);
                return;
            }
            ServerPlayer player = sea.player(0, YARD, 12);
            BlockPos start = at(sea, -4, 0, -4), end = at(sea, 4, 5, 4);
            for (BlockPos pos : BlockPos.betweenClosed(start, end.atY(start.getY()))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            for (int y = 1; y <= 4; y++) sea.level.setBlockAndUpdate(at(sea, 0, y, 0), AllBlocks.FLUID_TANK.getDefaultState());
            engine(sea, at(sea, 0, 2, 0), Direction.NORTH);
            BlockPos burner = at(sea, 3, 1, 3), pylon = attach(sea, player, at(sea, 0, 1, 0), Direction.EAST);
            burner(sea, burner, HeatLevel.SMOULDERING);
            sea.level.setBlockAndUpdate(pylon.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            ArmPlacement.assignBurners(sea.level, pylon, List.of(burner));
            LivingEntity[] cow = {null};
            BlockPos[] there = {null};
            sea.run(400, tick -> {
                if (tick == 10) {
                    helper.assertTrue(active(sea, at(sea, 0, 1, 0)) == 1, "not hot at first");
                    there[0] = CreateTests.Inside.assemble(sea, start, end);
                }
                if (tick < 20) return false;
                BlockPos moved = there[0].offset(pylon.subtract(start)), hot = there[0].offset(burner.subtract(start));
                if (tick == 20) {
                    helper.assertTrue(reactor(sea, moved) != null && active(sea, moved.west()) == 1, "not hot aboard");
                    fuel(sea, moved);
                    cow[0] = sea.still(EntityType.COW, 8.5, YARD, 0.5);
                }
                if (tick < 120) return false;
                DevTest.LOG.info("REACTOR aboard: burner {}, somebody next to it is ill: {}", heat(sea, hot), isIll(cow[0]));
                helper.assertTrue(heat(sea, hot) == HeatLevel.SEETHING && isIll(cow[0]), "does not work aboard");
                return true;
            });
        }
    }

    /** Only loaded while Legendary Survival Overhaul is there. */
    private static final class Outside {
        static float temperature(Sea sea, BlockPos pos) {
            return TemperatureUtil.getWorldTemperature(sea.level, pos);
        }
    }
}

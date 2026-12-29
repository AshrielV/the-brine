package thebrinetest;

import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Pipework;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import static thebrinetest.Sea.YARD;

/** What copper blazes carry around in their pylons, between the containers of Create, Embers, Supplementaries and the game itself. At no time may there be more or less of it. */
@GameTestHolder("the_brine_create")
@PrefixGameTestTemplate(false)
public final class CopperPylonTests {
    private CopperPylonTests() {
    }

    /** From a tank into spouts and another tank, one after the other. Without fuel only from the first input and only nearby. */
    @GameTest(template = "pad", timeoutTicks = 2500)
    public static void copper(GameTestHelper helper) {
        Inside.copper(helper);
    }

    /** All outputs have less than a bucket of space: they are filled up, the rest goes back, and nobody moves until there is space again. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void copperTopsUp(GameTestHelper helper) {
        Inside.copperTopsUp(helper);
    }

    /** A cauldron only gives a whole bucket and takes nothing less back, so the rod keeps the rest. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void copperKeeps(GameTestHelper helper) {
        Inside.copperKeeps(helper);
    }

    /** If they have to take turns, the rod waits at the full one. If the first one is preferred, the others only get what does not fit in there. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void copperModes(GameTestHelper helper) {
        Inside.copperModes(helper);
    }

    /** Without a redstone signal they return what they have, and only lose it if nobody takes it. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void copperStops(GameTestHelper helper) {
        Inside.copperStops(helper);
    }

    /** What they have is saved, and goes back where it came from if the pylon breaks. */
    @GameTest(template = "pad", timeoutTicks = 600)
    public static void copperBreaks(GameTestHelper helper) {
        Inside.copperBreaks(helper);
    }

    /** One input with several fluids, of which one goes nowhere. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void copperMixture(GameTestHelper helper) {
        Inside.copperMixture(helper);
    }

    /** Two parts of the same tank, walls around the containers, and one that goes away. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void copperOddities(GameTestHelper helper) {
        Inside.copperOddities(helper);
    }

    /** Gold and silver go into the same mixer, and each of them stays on its own side of it. */
    @GameTest(template = "pad", timeoutTicks = 2500)
    public static void copperMixer(GameTestHelper helper) {
        Inside.copperMixer(helper);
    }

    /** Copper and gold are mixed to dawnstone, and another pylon takes that out of there. */
    @GameTest(template = "pad", timeoutTicks = 2500)
    public static void copperDawnstone(GameTestHelper helper) {
        Inside.copperDawnstone(helper);
    }

    /** All other containers of Embers. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void copperEmbers(GameTestHelper helper) {
        Inside.copperEmbers(helper);
    }

    /** Other pylons get what they burn, whichever input that is in and whichever one they have been assigned to. */
    @GameTest(template = "pad", timeoutTicks = 3000)
    public static void copperFeeds(GameTestHelper helper) {
        Inside.copperFeeds(helper);
    }

    /** Two rods that have to wait at the same pylon do not wait for each other. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void copperQueue(GameTestHelper helper) {
        Inside.copperQueue(helper);
    }

    /** Jars count in bottles. Only with Supplementaries in the folder. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void copperJars(GameTestHelper helper) {
        if (ModList.get().isLoaded("supplementaries")) Inside.copperJars(helper);
        else helper.succeed();
    }

    /** A click with a copper pylon in the hand is about what it pours, and does nothing else. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void copperClicks(GameTestHelper helper) {
        Inside.copperClicks(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        /** A pylon with everything around it that holds a fluid. */
        private static final class Plant {
            final GameTestHelper helper;
            final Sea sea;
            final ServerPlayer player;
            final BlockPos pylon;
            final Map<String, BlockPos> places = new HashMap<>();
            private final Pipework pipes = new Pipework();
            private Map<Fluid, Integer> all;
            private boolean spills;

            Plant(GameTestHelper helper, int index, int size) {
                this.helper = helper;
                this.sea = CreateTests.Inside.sea(helper, index, size);
                this.player = this.sea.player(2, YARD, -8);
                this.pylon = CreateTests.Inside.pylon(this.sea, this.player, Metal.COPPER, 0, 0);
            }

            BlockPos put(String name, BlockState block, int x, int y, int z) {
                BlockPos pos = CreateTests.Inside.at(this.sea, x, z).above(y);
                this.sea.level.setBlockAndUpdate(pos, block);
                this.places.put(name, pos);
                return pos;
            }

            BlockPos put(String name, String block, int x, int z) {
                return this.put(name, block(block), x, 0, z);
            }

            BlockPos tank(String name, int x, int z, Fluid fluid, int amount) {
                BlockPos pos = this.put(name, "create:fluid_tank", x, z);
                this.fill(name, fluid, amount);
                return pos;
            }

            /** The first one is an input, and all others are where that goes. */
            void route(String input, String... outputs) {
                if (this.pipes.click(this.places.get(input)) != Pipework.Click.INPUT) this.pipes.click(this.places.get(input));
                for (String output : outputs) this.pipes.click(this.places.get(output));
            }

            void connect() {
                ArmPlacement.assign(this.sea.level, this.pylon, this.pipes);
                this.helper.assertTrue(this.job().pipes().routes().equals(this.pipes.map(pos -> pos.subtract(this.pylon)).routes()), "connected in another way: " + this.job().pipes().routes());
                this.all = this.count();
            }

            /** The tank on this side, or on the first one that has any. */
            IFluidHandler tank(String name) {
                BlockPos pos = this.places.get(name);
                for (Direction side : Direction.values()) {
                    IFluidHandler tank = this.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
                    if (tank != null) return tank;
                }
                IFluidHandler tank = this.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
                return tank != null ? tank : io.github.ashrielv.thebrine.compat.Jars.tank(this.sea.level.getBlockEntity(pos));
            }

            void fill(String name, Fluid fluid, int amount) {
                if (amount > 0) this.helper.assertTrue(this.tank(name).fill(new FluidStack(fluid, amount), FluidAction.EXECUTE) == amount, name + " does not take " + amount);
            }

            /** What somebody else takes out of it. */
            void drain(String name, int amount) {
                FluidStack drained = this.tank(name).drain(amount, FluidAction.EXECUTE);
                this.helper.assertTrue(drained.getAmount() == amount, name + " does not give " + amount);
                this.all.merge(drained.getFluid(), -amount, Integer::sum);
            }

            /** Another pylon has burned all but this. */
            void leave(String name, int amount) {
                this.all.merge(this.fluid(name), amount - this.amount(name), Integer::sum);
                BlockEntity entity = this.sea.level.getBlockEntity(this.places.get(name));
                CompoundTag tag = entity.saveWithFullMetadata(this.sea.level.registryAccess());
                tag.getCompound("Tank").getCompound("Fluid").putInt("amount", amount);
                entity.loadWithComponents(tag, this.sea.level.registryAccess());
                this.helper.assertTrue(this.amount(name) == amount, name + " has " + this.amount(name));
            }

            int amount(String name) {
                IFluidHandler tank = this.tank(name);
                return tank == null ? 0 : IntStream.range(0, tank.getTanks()).map(i -> tank.getFluidInTank(i).getAmount()).sum();
            }

            Fluid fluid(String name) {
                return this.tank(name).getFluidInTank(0).getFluid();
            }

            Cupbearers job() {
                return (Cupbearers) CreateTests.Inside.working(this.sea, this.pylon).pylon().job();
            }

            int carried() {
                return IntStream.range(0, Cupbearers.RODS).map(i -> this.job().rod(i).load().getAmount()).sum();
            }

            boolean isQuiet() {
                return IntStream.range(0, Cupbearers.RODS).allMatch(i -> this.job().rod(i).isHome());
            }

            /** Of each fluid, in all containers and on all rods. */
            Map<Fluid, Integer> count() {
                Map<Fluid, Integer> all = new HashMap<>();
                List<IFluidHandler> seen = new ArrayList<>();
                for (BlockPos pos : this.places.values()) {
                    List<IFluidHandler> tanks = new ArrayList<>();
                    if (this.sea.level.getBlockEntity(pos) != null) for (Direction side : Direction.values()) tanks.add(this.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side));
                    if (tanks.stream().noneMatch(Objects::nonNull)) tanks.add(this.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null));
                    if (tanks.stream().noneMatch(Objects::nonNull)) tanks.add(io.github.ashrielv.thebrine.compat.Jars.tank(this.sea.level.getBlockEntity(pos)));
                    for (IFluidHandler tank : tanks) {
                        if (tank == null || seen.stream().anyMatch(other -> other == tank)) continue;
                        seen.add(tank);
                        for (int i = 0; i < tank.getTanks(); i++) if (!tank.getFluidInTank(i).isEmpty()) all.merge(tank.getFluidInTank(i).getFluid(), tank.getFluidInTank(i).getAmount(), Integer::sum);
                    }
                }
                if (this.sea.level.getBlockEntity(this.pylon) != null) for (int i = 0; i < Cupbearers.RODS; i++) if (!this.job().rod(i).load().isEmpty()) all.merge(this.job().rod(i).load().getFluid(), this.job().rod(i).load().getAmount(), Integer::sum);
                return all;
            }

            /** Nothing is ever lost or made. */
            void run(int ticks, IntPredicate step) {
                this.sea.run(ticks, tick -> {
                    Map<Fluid, Integer> now = this.count();
                    this.all.values().removeIf(amount -> amount == 0);
                    // Without a signal it is lost if there is no room for it anywhere.
                    if (this.spills && this.places.keySet().stream().allMatch(name -> this.amount(name) == this.tank(name).getTankCapacity(0)) && now.values().stream().mapToInt(i -> i).sum() < this.all.values().stream().mapToInt(i -> i).sum()) this.all = new HashMap<>(now);
                    this.helper.assertTrue(now.equals(this.all), "there is " + now + " instead of " + this.all + " on tick " + tick + ", " + (this.sea.level.getBlockEntity(this.pylon) == null ? "" : this.job()));
                    return step.test(tick);
                });
            }

            void fuel() {
                this.helper.assertTrue(CreateTests.Inside.fill(this.sea, this.pylon, CreateTests.Inside.molten("copper"), 1000) == 1000, "does not take fuel");
            }

            void signal(boolean on) {
                CreateTests.Inside.signal(this.sea, this.pylon, on);
            }

            String text() {
                return String.join(" ", this.places.keySet().stream().sorted().map(name -> name + " " + this.amount(name)).toList()) + " " + this.job();
            }
        }

        private static BlockState block(String id) {
            return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("There is no " + id)).defaultBlockState();
        }

        private static Fluid molten(String metal) {
            return CreateTests.Inside.molten(metal);
        }

        static void copper(GameTestHelper helper) {
            Plant plant = new Plant(helper, 13, 24);
            plant.tank("gold", 4, -2, molten("gold"), 5500);
            plant.tank("water", 4, 3, Fluids.WATER, 3000);
            plant.put("spout1", "create:spout", -3, -2);
            plant.put("spout2", "create:spout", -3, 2);
            plant.tank("rest", 0, 5, null, 0);
            plant.tank("near", 0, -5, null, 0);
            plant.tank("far", 20, 0, null, 0);
            plant.route("gold", "spout1", "spout2", "rest");
            plant.route("water", "near", "far");
            plant.connect();
            List<String> order = new ArrayList<>();
            Map<String, Integer> before = new HashMap<>();
            int[] fueled = {0};
            plant.run(2400, tick -> {
                for (String name : List.of("spout1", "spout2", "rest")) {
                    if (plant.amount(name) > before.getOrDefault(name, 0)) order.add(name);
                    before.put(name, plant.amount(name));
                }
                if (fueled[0] == 0) {
                    helper.assertTrue(plant.amount("water") == 3000, "takes the second input without fuel");
                    if (tick % 7 == 0) {
                        // As if the world had been saved and loaded again.
                        BlockEntity entity = plant.sea.level.getBlockEntity(plant.pylon);
                        int carried = plant.carried();
                        CompoundTag saved = entity.saveWithFullMetadata(plant.sea.level.registryAccess());
                        if (tick == 77) entity.loadWithComponents(saved, plant.sea.level.registryAccess());
                        helper.assertTrue(plant.carried() == carried, "forgot what it carries");
                    }
                    if (plant.amount("gold") > 0 || !plant.isQuiet()) return false;
                    DevTest.LOG.info("COPPER gold is there on tick {}, in this order: {}. {}", tick, order, plant.text());
                    helper.assertTrue(plant.amount("spout1") == 1000 && plant.amount("spout2") == 1000 && plant.amount("rest") == 3500, "in the wrong places");
                    helper.assertTrue(order.subList(0, 3).equals(List.of("spout1", "spout2", "rest")), "does not take turns");
                    plant.fuel();
                    fueled[0] = tick;
                }
                if (plant.amount("water") > 0 || !plant.isQuiet()) return false;
                DevTest.LOG.info("COPPER water took {} ticks with fuel. {}", tick - fueled[0], plant.text());
                helper.assertTrue(plant.amount("near") + plant.amount("far") == 3000 && plant.amount("near") >= 1000 && plant.amount("far") >= 1000, "in the wrong places");
                return true;
            });
        }

        static void copperTopsUp(GameTestHelper helper) {
            Plant plant = new Plant(helper, 14, 20);
            plant.tank("in", 3, 0, molten("lead"), 5000);
            plant.put("spout1", "create:spout", -3, 0);
            plant.put("spout2", "create:spout", 0, 4);
            plant.fill("spout1", molten("lead"), 700);
            plant.fill("spout2", molten("lead"), 950);
            plant.route("in", "spout1", "spout2");
            plant.connect();
            int[] since = {0, 0};
            plant.run(1100, tick -> {
                if (since[1] < 2 && plant.amount("spout1") == 1000 && plant.amount("spout2") == 1000 && plant.isQuiet()) {
                    helper.assertTrue(plant.amount("in") == (since[1] == 0 ? 4650 : 4300), "did not take the rest back: " + plant.text());
                    if (since[0] == 0) since[0] = tick;
                    if (tick < since[0] + 60) return false;
                    DevTest.LOG.info("COPPER all full on tick {}, and nothing for 60 ticks: {}", since[0], plant.text());
                    since[0] = 0;
                    if (since[1]++ == 1) return true;
                    plant.drain("spout2", 350);
                } else if (since[0] > 0) helper.fail("does not stay at home: " + plant.text());
                return false;
            });
        }

        static void copperKeeps(GameTestHelper helper) {
            Plant plant = new Plant(helper, 15, 20);
            plant.put("in", Blocks.LAVA_CAULDRON.defaultBlockState(), 3, 0, 0);
            plant.put("spout", "create:spout", -3, 0);
            plant.fill("spout", Fluids.LAVA, 600);
            plant.route("in", "spout");
            plant.connect();
            int[] since = {0, 0};
            plant.run(1100, tick -> {
                if (since[1] == 0) {
                    if (plant.amount("spout") < 1000 || tick < 200) return false;
                    helper.assertTrue(plant.carried() == 600 && !plant.isQuiet(), "does not keep the rest: " + plant.text());
                    if (tick < 300) return false;
                    DevTest.LOG.info("COPPER waits with the rest: {}", plant.text());
                    plant.drain("spout", 250);
                    since[1] = tick;
                }
                if (since[1] > 0 && tick == since[1] + 100) {
                    helper.assertTrue(plant.amount("spout") == 1000 && plant.carried() == 350, "does not go on with it: " + plant.text());
                    plant.drain("spout", 1000);
                }
                if (tick < since[1] + 220) return false;
                helper.assertTrue(plant.amount("spout") == 350 && plant.isQuiet(), "does not come home after that: " + plant.text());
                return true;
            });
        }

        static void copperModes(GameTestHelper helper) {
            Plant plant = new Plant(helper, 16, 20);
            plant.tank("in", 3, 0, molten("tin"), 8000);
            plant.put("spout1", "create:spout", -3, -2);
            plant.put("spout2", "create:spout", -3, 2);
            plant.route("in", "spout1", "spout2");
            plant.connect();
            CreateTests.Inside.set(plant.sea, plant.pylon, com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode.PREFER_FIRST);
            int[] stage = {0, 0};
            plant.run(1400, tick -> {
                if (stage[0] == 0) {
                    helper.assertTrue(plant.amount("spout2") == 0 || plant.amount("spout1") == 1000, "does not prefer the first one");
                    if (plant.amount("spout2") < 1000 || !plant.isQuiet()) return false;
                    CreateTests.Inside.set(plant.sea, plant.pylon, com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode.FORCED_ROUND_ROBIN);
                    stage[0] = 1;
                    stage[1] = tick;
                }
                // The first of them stays full.
                if (stage[0] == 1 && tick == stage[1] + 10) plant.drain("spout2", 1000);
                if (tick < stage[1] + 250) return false;
                if (stage[0] == 1) {
                    DevTest.LOG.info("COPPER takes turns by force: {}", plant.text());
                    long waiting = IntStream.range(0, Cupbearers.RODS).filter(i -> plant.job().rod(i).stage() == Cupbearers.Stage.HOLD && plant.job().rod(i).load().getAmount() == 1000).count();
                    helper.assertTrue(waiting >= 1 && plant.amount("spout1") == 1000, "nobody waits for the full one: " + plant.text());
                    plant.drain("spout1", 1000);
                    stage[0] = 2;
                    stage[1] = tick;
                    return false;
                }
                DevTest.LOG.info("COPPER goes on after that: {}", plant.text());
                helper.assertTrue(plant.amount("spout1") == 1000 && plant.amount("spout2") == 1000, "does not go on: " + plant.text());
                return true;
            });
        }

        static void copperStops(GameTestHelper helper) {
            Plant plant = new Plant(helper, 17, 20);
            plant.tank("in", 3, 0, Fluids.LAVA, 8000);
            plant.tank("out", -9, 0, null, 0);
            plant.route("in", "out");
            plant.connect();
            int[] stage = {0, 0, 0};
            plant.run(1400, tick -> {
                switch (stage[0]) {
                    case 0 -> {
                        if (plant.carried() < 2000) return false;
                        plant.signal(false);
                        stage[0] = 1;
                        stage[1] = tick;
                    }
                    case 1 -> {
                        if (!plant.isQuiet()) return false;
                        if (stage[2] == 0) DevTest.LOG.info("COPPER stopped within {} ticks: {}", stage[2] = tick - stage[1], plant.text());
                        helper.assertTrue(plant.amount("in") + plant.amount("out") == 8000 && plant.amount("out") <= 1000 && stage[2] < 150, "did not bring it back: " + plant.text());
                        if (tick < stage[1] + 200) return false;
                        helper.assertTrue(plant.isQuiet() && !CreateTests.Inside.isOpen(plant.sea, plant.pylon), "goes on without a signal");
                        plant.signal(true);
                        stage[0] = 2;
                    }
                    case 2 -> {
                        if (plant.carried() < 1000) return false;
                        // Now nobody takes it back.
                        for (String name : List.of("in", "out")) {
                            int more = 8000 - plant.amount(name);
                            plant.fill(name, Fluids.LAVA, more);
                            plant.all.merge(Fluids.LAVA, more, Integer::sum);
                        }
                        plant.signal(false);
                        plant.spills = true;
                        stage[0] = 3;
                        stage[1] = tick;
                    }
                    default -> {
                        if (!plant.isQuiet()) return false;
                        DevTest.LOG.info("COPPER lost it within {} ticks: {}", tick - stage[1], plant.text());
                        helper.assertTrue(plant.amount("in") == 8000 && plant.amount("out") == 8000 && plant.carried() == 0, "still there: " + plant.text());
                        return true;
                    }
                }
                return false;
            });
        }

        static void copperBreaks(GameTestHelper helper) {
            Plant plant = new Plant(helper, 18, 20);
            plant.tank("in", 3, 0, Fluids.WATER, 6000);
            plant.tank("out", -9, 0, null, 0);
            plant.route("in", "out");
            plant.connect();
            plant.run(500, tick -> {
                if (plant.sea.level.getBlockEntity(plant.pylon) == null) {
                    helper.assertTrue(plant.amount("in") + plant.amount("out") == 6000, "not all of it: " + plant.amount("in"));
                    return true;
                }
                if (plant.carried() < 2000) return false;
                plant.sea.level.destroyBlock(plant.pylon, true);
                return false;
            });
        }

        static void copperMixture(GameTestHelper helper) {
            Plant plant = new Plant(helper, 19, 20);
            plant.put("in", "create:basin", 3, 0);
            plant.fill("in", Fluids.LAVA, 1000);
            plant.fill("in", Fluids.WATER, 1000);
            plant.put("full", "create:spout", -3, -2);
            plant.fill("full", Fluids.LAVA, 1000);
            plant.tank("water", -3, 2, Fluids.WATER, 100);
            plant.route("in", "full", "water");
            plant.connect();
            int[] since = {0};
            plant.run(1400, tick -> {
                if (since[0] == 0) {
                    if (plant.amount("water") < 1100 || !plant.isQuiet()) return false;
                    DevTest.LOG.info("COPPER sorted a mixture by tick {}: {}", tick, plant.text());
                    helper.assertTrue(plant.fluid("water") == Fluids.WATER && plant.amount("in") == 1000, "took the wrong one");
                    plant.drain("full", 400);
                    since[0] = tick;
                }
                if (tick < since[0] + 200) return false;
                helper.assertTrue(plant.amount("full") == 1000 && plant.fluid("full") == Fluids.LAVA && plant.amount("in") == 600 && plant.isQuiet(), "does not bring what is needed: " + plant.text());
                return true;
            });
        }

        static void copperOddities(GameTestHelper helper) {
            Plant plant = new Plant(helper, 20, 20);
            plant.put("in", block("create:fluid_tank"), 4, 0, 0);
            plant.put("upper", block("create:fluid_tank"), 4, 1, 0);
            plant.put("walled", "create:spout", -4, 0);
            plant.put("gone", "create:spout", 0, 4);
            for (Direction side : Direction.values()) if (side != Direction.DOWN) plant.sea.level.setBlockAndUpdate(plant.places.get("walled").relative(side), Blocks.STONE.defaultBlockState());
            plant.route("in", "upper", "walled", "gone");
            int[] since = {0};
            plant.all = new HashMap<>();
            plant.run(800, tick -> {
                if (tick == 10) {
                    plant.fill("in", Fluids.WATER, 5000);
                    plant.connect();
                }
                if (tick < 20) return false;
                if (since[0] == 0 && plant.carried() >= 2000) {
                    BlockPos gone = plant.places.remove("gone");
                    IFluidHandler tank = plant.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, gone, Direction.UP);
                    int inside = tank.getFluidInTank(0).getAmount();
                    if (inside > 0) plant.all.merge(Fluids.WATER, -inside, Integer::sum);
                    plant.sea.level.removeBlock(gone, false);
                    since[0] = tick;
                }
                if (since[0] == 0 || tick < since[0] + 250) return false;
                DevTest.LOG.info("COPPER odd ones: {}", plant.text());
                helper.assertTrue(plant.isQuiet() && plant.amount("walled") == 1000, "goes around in circles, or does not reach through walls: " + plant.text());
                return true;
            });
        }

        // Embers

        private static BlockState half(String id, DoubleBlockHalf half) {
            BlockState state = block(id);
            for (var property : state.getProperties()) if (property.getName().equals("half") && property.getValue(half.getSerializedName()).isPresent()) return with(state, property, half.getSerializedName());
            throw new IllegalStateException(id + " has " + state.getProperties());
        }

        private static <T extends Comparable<T>> BlockState with(BlockState state, net.minecraft.world.level.block.state.properties.Property<T> property, String value) {
            return state.setValue(property, property.getValue(value).orElseThrow());
        }

        private static void mixer(Plant plant, int x, int z) {
            plant.put("top", half("embers:mixer_centrifuge", DoubleBlockHalf.UPPER), x, 1, z);
            plant.put("mixer", half("embers:mixer_centrifuge", DoubleBlockHalf.LOWER), x, 0, z);
            plant.put("top", half("embers:mixer_centrifuge", DoubleBlockHalf.UPPER), x, 1, z);
        }

        /** What is on the four sides of the mixer. */
        private static Map<Direction, FluidStack> sides(Plant plant) {
            Map<Direction, FluidStack> sides = new HashMap<>();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                FluidStack fluid = plant.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, plant.places.get("mixer"), side).getFluidInTank(0);
                if (!fluid.isEmpty()) sides.put(side, fluid.copy());
            }
            return sides;
        }

        static void copperMixer(GameTestHelper helper) {
            Plant plant = new Plant(helper, 21, 20);
            plant.tank("gold", 3, -3, molten("gold"), 8000);
            plant.tank("silver", 3, 3, molten("silver"), 8000);
            mixer(plant, -4, 0);
            plant.route("gold", "mixer");
            plant.route("silver", "mixer");
            plant.connect();
            plant.fuel();
            Map<Fluid, Direction> usual = new HashMap<>();
            int[] taken = {0};
            plant.run(2400, tick -> {
                sides(plant).forEach((side, fluid) -> helper.assertTrue(usual.computeIfAbsent(fluid.getFluid(), some -> side) == side, fluid + " is on another side now, " + side + " instead of " + usual));
                helper.assertTrue(usual.size() <= 2 && usual.values().stream().distinct().count() == usual.size(), "mixed them up: " + usual);
                // As if it was at work. Once it uses up all that is there.
                if (tick % 50 == 0 && taken[0] < 6 && usual.size() == 2 && sides(plant).size() == 2) {
                    taken[0]++;
                    for (Direction side : usual.values()) {
                        FluidStack used = plant.sea.level.getCapability(Capabilities.FluidHandler.BLOCK, plant.places.get("mixer"), side).drain(taken[0] == 3 ? 8000 : 500, FluidAction.EXECUTE);
                        plant.all.merge(used.getFluid(), -used.getAmount(), Integer::sum);
                    }
                }
                if (taken[0] < 6 || plant.amount("gold") + plant.amount("silver") > 0 || !plant.isQuiet()) return false;
                DevTest.LOG.info("COPPER into the mixer by tick {}: {}, sides {}", tick, usual, sides(plant));
                return true;
            });
        }

        static void copperDawnstone(GameTestHelper helper) {
            Plant plant = new Plant(helper, 22, 24);
            plant.tank("copper", 3, -3, molten("copper"), 1500);
            plant.tank("gold", 3, 3, molten("gold"), 1500);
            mixer(plant, -4, 0);
            plant.tank("dawnstone", -12, 0, null, 0);
            plant.route("copper", "mixer");
            plant.route("gold", "mixer");
            plant.connect();
            plant.fuel();
            BlockPos second = CreateTests.Inside.pylon(plant.sea, plant.player, Metal.COPPER, -8, 0);
            Pipework out = new Pipework();
            out.click(plant.places.get("top"));
            out.click(plant.places.get("dawnstone"));
            ArmPlacement.assign(plant.sea.level, second, out);
            Object ember;
            java.lang.reflect.Method give;
            try {
                BlockEntity top = plant.sea.level.getBlockEntity(plant.places.get("top"));
                ember = top.getClass().getField("capability").get(top);
                give = ember.getClass().getMethod("setEmber", double.class);
                give.setAccessible(true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            plant.sea.run(2400, tick -> {
                try {
                    give.invoke(ember, 1000.0);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                if (plant.amount("dawnstone") < 3000) {
                    if (tick % 500 == 499) DevTest.LOG.info("COPPER dawnstone on tick {}: {}, sides {}", tick, plant.text(), sides(plant));
                    return false;
                }
                DevTest.LOG.info("COPPER made dawnstone by tick {}: {}", tick, plant.text());
                helper.assertTrue(plant.fluid("dawnstone") == molten("dawnstone") && sides(plant).isEmpty(), "something else came out");
                return true;
            });
        }

        /** The way that a player does it, since it takes more than one block. */
        private static void build(Plant plant, String id, BlockPos pos) {
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            plant.player.setItemInHand(hand, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
            ((net.minecraft.world.item.BlockItem) plant.player.getMainHandItem().getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(plant.player, hand, plant.player.getMainHandItem(),
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos), Direction.UP, pos, true)));
            plant.helper.assertTrue(BuiltInRegistries.BLOCK.getKey(plant.sea.level.getBlockState(pos).getBlock()).toString().equals(id), "no " + id + ": " + plant.sea.level.getBlockState(pos));
        }

        static void copperEmbers(GameTestHelper helper) {
            Plant plant = new Plant(helper, 23, 24);
            plant.tank("in", 3, 0, molten("iron"), 8000);
            plant.put("vessel", "embers:fluid_vessel", -3, -4);
            plant.put("stamp", "embers:stamp_base", -3, 0);
            // A reservoir holds nothing without a ring on top of it, and what comes and goes has to pass its underside or a valve.
            BlockPos reservoir = CreateTests.Inside.at(plant.sea, -6, 6).above(), valve = reservoir.above();
            build(plant, "embers:reservoir", reservoir);
            build(plant, "embers:caminite_valve", valve);
            plant.places.put("reservoir", reservoir);
            // The middle of it is empty, and the valve is on each of its sides.
            BlockPos side = Direction.Plane.HORIZONTAL.stream().map(valve::relative).filter(pos -> io.github.ashrielv.thebrine.metal.Vessel.isOne(plant.sea.level, pos)).findFirst().orElse(null);
            DevTest.LOG.info("COPPER valve: {}, {} above {}", side, plant.sea.level.getBlockState(valve), plant.sea.level.getBlockState(reservoir));
            plant.route("in", "vessel", "stamp", "reservoir");
            if (side != null) plant.pipes.click(side);
            plant.connect();
            plant.run(1900, tick -> {
                if (plant.amount("in") > 0 || !plant.isQuiet()) return false;
                DevTest.LOG.info("COPPER into the containers of Embers by tick {}: {}", tick, plant.text());
                helper.assertTrue(plant.amount("vessel") > 1000 && plant.amount("stamp") > 0 && plant.amount("reservoir") > 1000, "not everywhere");
                return true;
            });
        }

        // Supplementaries

        static void copperFeeds(GameTestHelper helper) {
            Plant plant = new Plant(helper, 46, 24);
            Map<String, Fluid> meals = Map.of("lead", molten("lead"), "platinum", molten("platinum"), "ordinary", Fluids.LAVA, "nickel", molten("nickel"), "second lead", molten("lead"));
            Map<String, int[]> spots = Map.of("lead", new int[]{-4, -4}, "platinum", new int[]{-4, 0}, "ordinary", new int[]{-4, 4}, "nickel", new int[]{0, 5}, "second lead", new int[]{-20, 0});
            spots.forEach((name, at) -> {
                BlockPos pos = name.equals("ordinary") ? CreateTests.Inside.pylon(plant.sea, plant.player, PylonTests.give(plant.player, plant.sea.add(EntityType.BLAZE, at[0], YARD, at[1])), at[0], at[1])
                        : CreateTests.Inside.pylon(plant.sea, plant.player, Metal.valueOf(name.replace("second ", "").toUpperCase(java.util.Locale.ROOT)), at[0], at[1]);
                // Without a signal they burn nothing.
                CreateTests.Inside.signal(plant.sea, pos, false);
                plant.places.put(name, pos);
            });
            plant.tank("in lead", 4, -4, molten("lead"), 8000);
            plant.tank("in platinum", 4, 0, molten("platinum"), 6000);
            plant.tank("in lava", 4, 4, Fluids.LAVA, 6000);
            plant.tank("rest", 0, -5, null, 0);
            // All of them belong to the wrong input, one is out of reach without fuel, and the last input has nothing of its own.
            plant.route("in lead", "platinum", "nickel");
            plant.route("in platinum", "ordinary", "lead", "second lead", "rest");
            plant.route("in lava");
            helper.assertTrue(plant.pipes.routes().size() == 3, "there are " + plant.pipes.routes());
            plant.connect();
            int[] stage = {0, 0};
            plant.run(2900, tick -> {
                meals.forEach((name, meal) -> helper.assertTrue(plant.amount(name) == 0 || plant.fluid(name) == meal, name + " has got " + plant.fluid(name)));
                if (tick % 400 == 399) DevTest.LOG.info("COPPER feeds on tick {}: {}", tick, plant.text());
                if (stage[0] == 0) {
                    // Only the first input counts, but that has something for one that belongs to the second.
                    helper.assertTrue(plant.amount("in platinum") == 6000 && plant.amount("in lava") == 6000 && plant.amount("second lead") == 0, "takes too much without fuel: " + plant.text());
                    if (plant.amount("lead") < 1000 || !plant.isQuiet()) return false;
                    helper.assertTrue(plant.amount("in lead") == 7000, "lead went somewhere else: " + plant.text());
                    plant.fuel();
                    stage[0] = 1;
                    stage[1] = tick;
                    return false;
                }
                if (stage[0] == 1) {
                    // The empty tank takes all that is in its own input.
                    if (plant.amount("rest") < 5000 || plant.amount("in lava") > 5000 || plant.amount("second lead") < 1000 || !plant.isQuiet()) return false;
                    helper.assertTrue(plant.text().contains("in lava 5000 in lead 6000 in platinum 0 lead 1000 nickel 0 ordinary 1000 platinum 1000 rest 5000 second lead 1000"), "fed in another way: " + plant.text());
                    DevTest.LOG.info("COPPER fed all pylons {} ticks after it has got fuel", tick - stage[1]);
                    // It sees that there is something else in one of them now.
                    plant.drain("in lead", 6000);
                    plant.fill("in lead", molten("nickel"), 2500);
                    plant.all.merge(molten("nickel"), 2500, Integer::sum);
                    stage[0] = 2;
                    return false;
                }
                if (stage[0] == 2) {
                    if (plant.amount("nickel") < 1000 || !plant.isQuiet()) return false;
                    helper.assertTrue(plant.amount("in lead") == 1500, "nickel went somewhere else: " + plant.text());
                    // Half of it is still enough.
                    plant.leave("nickel", 500);
                    stage[0] = 3;
                    stage[1] = tick;
                    return false;
                }
                if (stage[0] == 3) {
                    helper.assertTrue(plant.isQuiet() && plant.amount("nickel") == 500, "tops up one that has enough: " + plant.text());
                    if (tick < stage[1] + 200) return false;
                    plant.leave("nickel", 499);
                    stage[0] = 4;
                    return false;
                }
                if (plant.amount("nickel") == 499 || !plant.isQuiet()) return false;
                helper.assertTrue(plant.amount("nickel") == 1000 && plant.amount("in lead") == 999, "does not fill it up at once: " + plant.text());
                return true;
            });
        }

        static void copperQueue(GameTestHelper helper) {
            Plant plant = new Plant(helper, 47, 20);
            for (int i = 0; i < 2; i++) {
                BlockPos pos = CreateTests.Inside.pylon(plant.sea, plant.player, Metal.LEAD, -4, i * 4 - 2);
                CreateTests.Inside.signal(plant.sea, pos, false);
                plant.places.put("lead" + i, pos);
            }
            plant.tank("in", 4, 0, molten("lead"), 8000);
            plant.route("in", "lead0", "lead1");
            plant.connect();
            CreateTests.Inside.set(plant.sea, plant.pylon, com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.SelectionMode.FORCED_ROUND_ROBIN);
            int[] stage = {0, 0};
            plant.run(1400, tick -> {
                if (stage[0] == 0) {
                    if (plant.amount("lead0") < 1000 || plant.amount("lead1") < 1000 || !plant.isQuiet()) return false;
                    plant.leave("lead1", 400);
                    stage[0] = 1;
                    stage[1] = tick;
                    return false;
                }
                if (tick < stage[1] + 300) return false;
                if (stage[0] == 1) {
                    long waiting = IntStream.range(0, Cupbearers.RODS).filter(i -> plant.job().rod(i).stage() == Cupbearers.Stage.HOLD && !plant.job().rod(i).load().isEmpty()).count();
                    DevTest.LOG.info("COPPER {} rods wait: {}", waiting, plant.text());
                    helper.assertTrue(waiting > 1 && plant.amount("lead0") == 1000 && plant.amount("lead1") == 1000, "nobody waits for the full one: " + plant.text());
                    plant.leave("lead0", 100);
                    stage[0] = 2;
                    stage[1] = tick;
                    return false;
                }
                DevTest.LOG.info("COPPER they go on: {}", plant.text());
                helper.assertTrue(plant.amount("lead0") >= 500, "all of them go on waiting: " + plant.text());
                return true;
            });
        }

        static void copperJars(GameTestHelper helper) {
            Plant plant = new Plant(helper, 24, 20);
            plant.tank("in", 3, 0, Fluids.WATER, 2600);
            plant.put("jar1", "supplementaries:jar", -3, -3);
            plant.put("jar2", "supplementaries:jar", -3, 3);
            plant.tank("lava", 0, 5, Fluids.LAVA, 1000);
            plant.route("in", "jar1", "jar2");
            plant.route("lava", "jar1", "jar2");
            plant.connect();
            plant.fuel();
            int[] stage = {0, 0};
            plant.run(1900, tick -> {
                if (stage[0] == 0) {
                    if (plant.amount("in") >= 250 || !plant.isQuiet()) return false;
                    DevTest.LOG.info("COPPER into jars by tick {}: {}", tick, plant.text());
                    helper.assertTrue(plant.amount("in") == 100, "a jar took less than a bottle");
                    // Now the other way round. What is in the jars goes back into the tank.
                    plant.pipes.clear();
                    plant.route("jar1", "in");
                    plant.route("jar2", "in");
                    ArmPlacement.assign(plant.sea.level, plant.pylon, plant.pipes);
                    stage[0] = 1;
                    stage[1] = tick;
                }
                if (tick < stage[1] + 300) return false;
                DevTest.LOG.info("COPPER out of jars again: {}", plant.text());
                helper.assertTrue(plant.amount("in") == 2600 && plant.fluid("in") == Fluids.WATER, "not all of it");
                return true;
            });
        }

        static void copperClicks(GameTestHelper helper) {
            Plant plant = new Plant(helper, 25, 20);
            BlockPos tank = plant.tank("tank", 4, 0, Fluids.WATER, 1000), cauldron = plant.put("cauldron", Blocks.CAULDRON.defaultBlockState(), 4, 0, 4), chest = plant.put("chest", Blocks.CHEST.defaultBlockState(), -4, 0, 0);
            ItemStack copper = PylonTests.unscrew(plant.player, plant.pylon);
            helper.assertTrue(ArmPlacement.isChoosing(copper, plant.sea.level, tank) && ArmPlacement.isChoosing(copper, plant.sea.level, cauldron) && !ArmPlacement.isChoosing(copper, plant.sea.level, chest), "takes the wrong ones for containers");
            PylonTests.place(plant.player, copper, tank);
            helper.assertTrue(plant.sea.level.getBlockState(tank.above()).isAir() && copper.getCount() == 1, "placed it on a container that it should choose");
            PylonTests.place(plant.player, copper, cauldron.north(2).below());
            helper.assertTrue(plant.sea.level.getBlockEntity(cauldron.north(2)) != null, "does not place it");
            plant.sea.run(20, tick -> tick > 3);
        }
    }
}

package thebrinetest;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Couriers;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.GoldTender;
import io.github.ashrielv.thebrine.metal.HurledRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Pipework;
import io.github.ashrielv.thebrine.metal.Scavengers;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** Pylons with their base on a wall and on the ceiling do the same as those on the ground. They have their turn after all the others, because the areas of all tests at once do not fit into the memory. */
@GameTestHolder("the_brine_create")
@PrefixGameTestTemplate(false)
public final class MountTests {
    private MountTests() {
    }

    /** Fuel only comes in through the base, and contraptions can turn a pylon in any way. */
    @GameTest(template = "pad", timeoutTicks = 100, batch = "mounts")
    public static void mountTurns(GameTestHelper helper) {
        Inside.turns(helper);
    }

    /** Its head comes out of the cage, and shines at them from there. */
    @GameTest(template = "pad", timeoutTicks = 700, batch = "mounts")
    public static void mountPlatinum(GameTestHelper helper) {
        Inside.platinum(helper);
    }

    /** The whirl is around the cage, so that on a wall it goes up and down, and the rod comes out of it as well. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "mounts")
    public static void mountLead(GameTestHelper helper) {
        Inside.lead(helper);
    }

    /** Items and fluids, and what the rods still have lies at the top of the cage when it is over. */
    @GameTest(template = "pad", timeoutTicks = 900, batch = "mounts")
    public static void mountCarriers(GameTestHelper helper) {
        Inside.carriers(helper);
    }

    /** They find back up to a wall and to a ceiling. */
    @GameTest(template = "pad", timeoutTicks = 1500, batch = "mounts")
    public static void mountTin(GameTestHelper helper) {
        Inside.tin(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 500, batch = "mounts")
    public static void mountGold(GameTestHelper helper) {
        Inside.gold(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        /** Its base is on a block of redstone. */
        private static BlockPos pylon(Sea sea, ServerPlayer player, Metal metal, int x, int y, int z, Direction top) {
            ItemStack full = MetalTests.use(player, PylonTests.give(player, MetalTests.blaze(sea, metal, x, z)), Content.BLAZE_PYLON_ITEM.get());
            BlockPos pos = CreateTests.Inside.at(sea, x, z).above(y), base = pos.relative(top.getOpposite());
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            PylonTests.useOn(player, full, base, top);
            player.getInventory().clearContent();
            sea.helper.assertTrue(sea.level.getBlockState(pos).is(Content.BLAZE_PYLON.get()) && Mount.of(sea.level.getBlockState(pos)).top() == top && job(sea, pos) != null, "is not there, or does not point to " + top);
            return pos;
        }

        private static io.github.ashrielv.thebrine.pet.PylonJob job(Sea sea, BlockPos pos) {
            Pylon pylon = Pylon.at(sea.level, pos);
            return pylon == null ? null : pylon.job();
        }

        private static void fill(Sea sea, BlockPos pos, Fluid fluid) {
            Direction base = Mount.of(sea.level.getBlockState(pos)).base();
            sea.helper.assertTrue(sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, base).fill(new FluidStack(fluid, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "takes nothing through its base");
        }

        private static void unplug(Sea sea, BlockPos pos) {
            sea.level.setBlockAndUpdate(pos.relative(Mount.of(sea.level.getBlockState(pos)).base()), Blocks.STONE.defaultBlockState());
        }

        static void turns(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 40, 10);
            ServerPlayer player = sea.player(6, YARD, 6);
            int i = 0;
            for (Direction top : Direction.values()) {
                BlockPos pos = pylon(sea, player, Metal.PLATINUM, i++ * 3 - 8, 3, 0, top);
                for (Direction side : Direction.values()) helper.assertTrue((sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side) != null) == (side == top.getOpposite()), "with its top " + top + " it is wrong about fluid from " + side);
                BlockState state = sea.level.getBlockState(pos);
                Mount before = Mount.of(state);
                for (Direction.Axis axis : Direction.Axis.values()) {
                    for (Rotation rotation : Rotation.values()) {
                        StructureTransform transform = new StructureTransform(BlockPos.ZERO, axis, rotation, Mirror.NONE);
                        Mount after = Mount.of(transform.apply(state));
                        helper.assertTrue(after.top() == transform.rotateFacing(before.top()), "with its top " + top + " it points to " + after.top() + " after " + rotation + " around " + axis);
                        if (!after.isOnWall() && !before.isOnWall()) helper.assertTrue(after.front() == transform.rotateFacing(before.front()), "with its top " + top + " it looks to " + after.front() + " after " + rotation + " around " + axis);
                    }
                }
            }
            sea.run(5, tick -> true);
        }

        static void platinum(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 41, 30);
            ServerPlayer player = sea.player(0, YARD, 8);
            List<BlockPos> pylons = List.of(pylon(sea, player, Metal.PLATINUM, -20, 2, 0, Direction.EAST), pylon(sea, player, Metal.PLATINUM, 20, 5, 0, Direction.DOWN));
            List<Mob> husks = List.of(MetalTests.dummy(sea, -14, 0, 400), MetalTests.dummy(sea, 24, 0, 400));
            for (Mob husk : husks) husk.setNoAi(true);
            float[] weak = new float[2];
            sea.run(600, tick -> {
                for (int i = 0; i < 2; i++) {
                    if (tick == 200) {
                        weak[i] = 400 - husks.get(i).getHealth();
                        helper.assertTrue(weak[i] > 0, "does nothing to the " + i + ". husk");
                        fill(sea, pylons.get(i), CreateTests.Inside.molten("platinum"));
                    }
                    if (tick == 500) {
                        float strong = 400 - husks.get(i).getHealth() - weak[i];
                        DevTest.LOG.info("CREATE platinum on a {}: {} damage in 200 ticks, {} in 300 with fuel", i == 0 ? "wall" : "ceiling", weak[i], strong);
                        helper.assertTrue(strong > weak[i] * 1.5, "fuel makes no difference");
                    }
                }
                return tick >= 500;
            });
        }

        static void lead(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 42, 30);
            ServerPlayer player = sea.player(0, YARD, 8);
            // Next to the first one along the wall, below the second one, and next to the third one, where neither the cage nor the wall is.
            BlockPos wall = pylon(sea, player, Metal.LEAD, -20, 1, 0, Direction.EAST), high = pylon(sea, player, Metal.LEAD, 0, 2, -20, Direction.EAST), ceiling = pylon(sea, player, Metal.LEAD, 20, 1, 0, Direction.DOWN);
            Vec3[] places = {Vec3.atBottomCenterOf(wall).add(0, -1, 1.8), Vec3.atBottomCenterOf(high).add(0, -2, 0), Vec3.atBottomCenterOf(ceiling).add(1.8, -1, 0)};
            List<Mob> husks = new ArrayList<>();
            for (Vec3 place : places) {
                Mob husk = MetalTests.dummy(sea, 0, 0, 400);
                husk.setNoAi(true);
                husk.setPos(place);
                husks.add(husk);
            }
            int[] rods = {0};
            sea.run(1400, tick -> {
                for (int i = 0; i < 3; i++) if (tick < 300) husks.get(i).setPos(places[i]);
                if (tick == 300) {
                    for (int i = 0; i < 3; i++) {
                        DevTest.LOG.info("CREATE lead: the whirl at {} did {} damage", i, 400 - husks.get(i).getHealth());
                        helper.assertTrue(husks.get(i).getHealth() < 390, "does not hit the " + i + ". one");
                    }
                    // Out of reach for the whirls, and in front of the walls.
                    husks.get(0).setPos(sea.origin.add(-4, YARD, 0));
                    husks.get(1).setPos(sea.origin.add(14, YARD, -20));
                    husks.get(2).setPos(sea.origin.add(20, YARD, 16));
                    for (Mob husk : husks) husk.setHealth(400);
                    for (BlockPos pos : List.of(wall, high, ceiling)) fill(sea, pos, CreateTests.Inside.molten("lead"));
                }
                if (tick < 300) return false;
                rods[0] = Math.max(rods[0], sea.level.getEntitiesOfClass(HurledRod.class, MetalTests.around(sea).inflate(40)).size());
                if (husks.stream().anyMatch(husk -> husk.getHealth() == 400)) return false;
                DevTest.LOG.info("CREATE lead: rods from walls and a ceiling hit by tick {}, up to {} at a time", tick, rods[0]);
                return true;
            });
        }

        static void carriers(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 43, 30);
            ServerPlayer player = sea.player(0, YARD, 12);
            int[] x = {-20, -7, 7, 20};
            Direction[] tops = {Direction.EAST, Direction.DOWN, Direction.EAST, Direction.DOWN};
            BlockPos[] pylons = new BlockPos[4], from = new BlockPos[4], to = new BlockPos[4];
            for (int i = 0; i < 4; i++) {
                pylons[i] = pylon(sea, player, i < 2 ? Metal.NICKEL : Metal.COPPER, x[i], 3, 0, tops[i]);
                from[i] = CreateTests.Inside.at(sea, x[i] + 2, -2);
                to[i] = CreateTests.Inside.at(sea, x[i] + 2, 2);
                if (i < 2) {
                    CreateTests.Inside.depot(sea, from[i], new ItemStack(Items.APPLE, 40));
                    CreateTests.Inside.depot(sea, to[i], ItemStack.EMPTY);
                    List<ArmInteractionPoint> points = List.of(CreateTests.Inside.point(sea, from[i], true), CreateTests.Inside.point(sea, to[i], false));
                    ArmPlacement.assign(sea.level, pylons[i], points);
                } else {
                    for (BlockPos pos : List.of(from[i], to[i])) sea.level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:fluid_tank")).defaultBlockState());
                    tank(sea, from[i]).fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
                    Pipework pipes = new Pipework();
                    pipes.click(from[i]);
                    pipes.click(to[i]);
                    ArmPlacement.assign(sea.level, pylons[i], pipes);
                }
            }
            int[] done = new int[4];
            sea.run(800, tick -> {
                boolean over = true;
                for (int i = 0; i < 4; i++) {
                    int there = i < 2 ? CreateTests.Inside.count(sea, to[i], Items.APPLE) : tank(sea, to[i]).getFluidInTank(0).getAmount(), all = i < 2 ? 40 : 4000;
                    if (there == all && isHome(sea, pylons[i]) && done[i] == 0) done[i] = tick;
                    over &= done[i] > 0;
                }
                if (!over) return false;
                for (int i = 0; i < 4; i++) DevTest.LOG.info("CREATE {} with its top {} is done and home by tick {}", i < 2 ? "nickel" : "copper", tops[i], done[i]);
                return true;
            });
        }

        private static IFluidHandler tank(Sea sea, BlockPos pos) {
            return sea.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        }

        private static boolean isHome(Sea sea, BlockPos pos) {
            for (int i = 0; i < 3; i++) if (job(sea, pos) instanceof Couriers couriers ? !couriers.rod(i).isHome() || couriers.rod(i).at(0).distanceTo(couriers.home()) > 0.001 : !((Cupbearers) job(sea, pos)).rod(i).isHome()) return false;
            return true;
        }

        static void tin(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 44, 34);
            ServerPlayer player = sea.player(0, YARD, 12);
            // The last one hangs so high that they need to jump a long way.
            BlockPos[] pylons = {pylon(sea, player, Metal.TIN, -20, 2, 0, Direction.EAST), pylon(sea, player, Metal.TIN, 0, 3, 0, Direction.DOWN), pylon(sea, player, Metal.TIN, 20, 11, 0, Direction.DOWN)}, chests = new BlockPos[3];
            for (int i = 0; i < 3; i++) {
                chests[i] = pylons[i].atY(CreateTests.Inside.at(sea, 0, 0).getY()).offset(3, 0, -2);
                sea.level.setBlockAndUpdate(chests[i], Blocks.CHEST.defaultBlockState());
                ArmPlacement.assign(sea.level, pylons[i], chests[i]);
                if (i == 2) fill(sea, pylons[i], CreateTests.Inside.molten("tin"));
                for (int n = 0; n < 5; n++) {
                    Vec3 at = Vec3.atBottomCenterOf(chests[i]).add(n - 4, 0.1, 3 + n % 2 * 1.4);
                    sea.level.addFreshEntity(new ItemEntity(sea.level, at.x, at.y, at.z, new ItemStack(Items.APPLE, 3), 0, 0, 0));
                }
            }
            int[] done = new int[3];
            boolean[] out = new boolean[3];
            double[] highest = new double[3];
            sea.run(1300, tick -> {
                boolean over = true;
                for (int i = 0; i < 3; i++) {
                    BlockPos pylon = pylons[i];
                    Scavengers crew = (Scavengers) job(sea, pylon);
                    boolean home = true;
                    for (int rod = 0; rod < Scavengers.RODS; rod++) home &= crew.slot(rod).state() == Scavengers.State.HOME;
                    out[i] |= !home;
                    for (TinRod rod : sea.level.getEntitiesOfClass(TinRod.class, new AABB(pylon).inflate(12))) highest[i] = Math.max(highest[i], rod.getY() - pylon.getY());
                    if (done[i] == 0 && out[i] && home && CreateTests.Inside.count(sea, chests[i], Items.APPLE) == 15) done[i] = tick;
                    over &= done[i] > 0;
                }
                if (tick % 200 == 0 && !over) DevTest.LOG.info("CREATE tin on tick {}: done {}, out {}, in the chests {}", tick, java.util.Arrays.toString(done), java.util.Arrays.toString(out), java.util.Arrays.stream(chests).map(chest -> CreateTests.Inside.count(sea, chest, Items.APPLE)).toList());
                if (tick % 200 == 0 && !over) for (TinRod rod : sea.level.getEntitiesOfClass(TinRod.class, MetalTests.around(sea).inflate(30))) DevTest.LOG.info("CREATE tin on tick {}: {} {} at {}", tick, rod.slot(), rod.state(), sea.offset(rod));
                if (!over) return false;
                DevTest.LOG.info("CREATE tin: home on the wall, under a ceiling and under a high one by {}, {} and {}, up to {} above it", done[0], done[1], done[2], highest);
                return true;
            });
        }

        static void gold(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 45, 30);
            ServerPlayer player = sea.player(-16, YARD, 2);
            BlockPos[] pylons = {pylon(sea, player, Metal.GOLD, -20, 2, 0, Direction.EAST), pylon(sea, player, Metal.GOLD, 20, 5, 0, Direction.DOWN)};
            for (BlockPos pos : pylons) fill(sea, pos, CreateTests.Inside.molten("gold"));
            boolean[] tied = new boolean[2];
            sea.run(400, tick -> {
                int i = tick < 100 ? 0 : 1;
                if (tick == 100) sea.put(player, 24, YARD, 0);
                tied[i] |= ((GoldTender) job(sea, pylons[i])).isTied(player);
                if (tick == 99) helper.assertTrue(tied[0], "no tether from the wall");
                if (tick == 200) helper.assertTrue(tied[1], "no tether from the ceiling");
                return tick > 200;
            });
        }
    }
}

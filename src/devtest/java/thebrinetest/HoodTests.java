package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.Prism;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.create.WorkingPylon;
import io.github.ashrielv.thebrine.compat.tether.TetherParts;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.hood.BlazeCombinerator;
import io.github.ashrielv.thebrine.hood.CagedPipe;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import io.github.ashrielv.thebrine.metal.LeadBolt;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.hood.PipeEnd;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static thebrinetest.Sea.YARD;

/** Blazes that go to their prism through caged pipes, casings, and the numbers that redstone sets, with Create and Sable. */
@GameTestHolder("the_brine_prism")
@PrefixGameTestTemplate(false)
public final class HoodTests {
    private HoodTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 1000)
    public static void hoodsShareAPrism(GameTestHelper helper) {
        Inside.shared(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 600)
    public static void hoodsAgreeOnSettings(GameTestHelper helper) {
        Inside.settings(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 200)
    public static void casingsGoAroundPrisms(GameTestHelper helper) {
        Inside.cased(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void redstoneTunesValues(GameTestHelper helper) {
        Inside.tunes(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 700)
    public static void otherModsFirePrisms(GameTestHelper helper) {
        Inside.fires(helper);
    }

    /** Two networks want the same prism. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void lastNetworkGetsThePrism(GameTestHelper helper) {
        Inside.rivals(helper);
    }

    /** Two networks of the same kind go through a combinerator. */
    @GameTest(template = "pad", timeoutTicks = 900)
    public static void combineratorAddsUp(GameTestHelper helper) {
        Inside.combined(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void combineratorsChain(GameTestHelper helper) {
        Inside.chained(helper);
    }

    /** All powers at four times their size, with and without fuel. */
    @GameTest(template = "pad", timeoutTicks = 1200)
    public static void largePowers(GameTestHelper helper) {
        Inside.large(helper);
    }

    /** The prism is there before its pylons are. Nothing that hangs on it may fall down, and with fuel only those with some of it count. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void hoodsComeBack(GameTestHelper helper) {
        Inside.comesBack(helper);
    }

    /** Some powers stop growing at some point. */
    @GameTest(template = "pad", timeoutTicks = 700)
    public static void powersHaveLimits(GameTestHelper helper) {
        Inside.limited(helper);
    }

    /** The wall of a constantan blaze without any pylon behind its prism stops the same things, also where it only is because there are two of them. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void hoodedWallsHold(GameTestHelper helper) {
        Inside.walled(helper);
    }

    /** One can only click on a combinerator where there is something of it, whichever way it points, and it is as bright as a beacon with or without a blaze. */
    @GameTest(template = "pad", timeoutTicks = 40)
    public static void combineratorsFillTheirShape(GameTestHelper helper) {
        for (Direction top : Direction.values()) {
            net.minecraft.world.level.block.state.BlockState state = Content.COMBINERATOR.get().defaultBlockState().setValue(io.github.ashrielv.thebrine.hood.BlazeCombinerator.FACING, top);
            net.minecraft.world.phys.shapes.VoxelShape shape = state.getShape(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
            java.util.function.BiPredicate<Double, Double> holds = (up, aside) -> {
                net.minecraft.world.phys.Vec3 at = new net.minecraft.world.phys.Vec3(0.5, 0.5, 0.5).relative(top, up / 16 - 0.5).relative(top.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP, aside / 16);
                return shape.toAabbs().stream().anyMatch(box -> box.contains(at));
            };
            // The crystal, beside that, a ring for a pipe, below that, and the foot.
            helper.assertTrue(holds.test(15.5, 0D) && !holds.test(15.5, 4D) && holds.test(8D, 7.5) && !holds.test(2.5, 7.5) && holds.test(1D, 6.5) && !holds.test(1D, 7.5), "wrong shape towards " + top);
            helper.assertTrue(state.getLightEmission() == Blocks.BEACON.defaultBlockState().getLightEmission(), "not as bright as a beacon");
        }
        helper.succeed();
    }

    /** However many pylons a prism has behind it, a side takes only one of them. It also works without any hood. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void sidesTakeOnePylon(GameTestHelper helper) {
        Inside.capped(helper);
    }

    /** Every kind of blaze flies up to a combinerator, and keeps its power to itself. */
    @GameTest(template = "pad", timeoutTicks = 400)
    public static void allBlazesFeedCombinerators(GameTestHelper helper) {
        Inside.all(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 400)
    public static void coilsOnlyHoldOneOutput(GameTestHelper helper) {
        Inside.clashes(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 60)
    public static void casingsGoAroundPipes(GameTestHelper helper) {
        Inside.wrapped(helper);
    }

    static final class Inside {
        static void capped(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 71, 14);
            ServerPlayer player = sea.player(5, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -5, 0), two = CreateTests.Inside.at(sea, -5, 4), below = CreateTests.Inside.at(sea, 0, 0), middle = below.above(3), end = middle.north(2);
            for (BlockPos pos : new BlockPos[]{one, two, below}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), pos.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            hood(sea, player, two, tuned(player, first));
            // This one lies on its side, so that a prism on top of its pylon points into it.
            sea.level.setBlockAndUpdate(middle, Content.COMBINERATOR.get().defaultBlockState().setValue(BlazeCombinerator.FACING, Direction.NORTH));
            PrismEntity own = (PrismEntity) sea.level.getBlockEntity(prism(sea, below.above(), Direction.UP));
            pipe(sea, player, one.above(2), one.above(3));
            pipe(sea, player, two.above(2), two.above(3));
            pipe(sea, player, one.above(3).south(), two.above(3).north());
            PrismEntity west = feed(sea, player, one.above(3).east(), middle, Direction.WEST), goal = (PrismEntity) sea.level.getBlockEntity(prism(sea, end, Direction.NORTH));
            pipe(sea, player, middle.north(), middle.north());
            CombineratorEntity hub = (CombineratorEntity) sea.level.getBlockEntity(middle);
            for (BlockPos pos : new BlockPos[]{one, two, below}) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            plan.then(10, () -> {
                link(sea, player, west.getBlockPos(), first.getBlockPos(), Direction.SOUTH);
                link(sea, player, end, middle, Direction.EAST);
                // Used in the air, a link forgets what it knows.
                PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), end, Direction.WEST);
                ItemStack stack = player.getMainHandItem();
                helper.assertTrue(stack.has(TetherParts.PRISM.get()) && stack.use(sea.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction() && !stack.has(TetherParts.PRISM.get()), "still tuned");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
            plan.then(200, () -> {
                DevTest.LOG.info("CAPPED {} inside, might {}, {} pylons behind the prism, {}", hub.inside(), goal.magnitude(), west.guest().crowd(), hub.lines());
                helper.assertTrue(west.guest().crowd() == 2 && hub.inside() == 2 && goal.magnitude() == 2, "takes " + hub.inside());
                PrismTests.Inside.wake(sea, one, false);
            });
            plan.then(60, () -> {
                helper.assertTrue(hub.inside() == 2, "the other one does not take over: " + hub.inside());
                PrismTests.Inside.wake(sea, below, false);
            });
            plan.then(60, () -> helper.assertTrue(hub.inside() == 1 && goal.magnitude() == 1, "still " + hub.inside()));
            sea.run(390, plan::run);
        }

        static void all(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 74, 24);
            ServerPlayer player = sea.player(-20, YARD, 20);
            java.util.Map<Metal, BlockPos> all = new java.util.EnumMap<>(Metal.class);
            java.util.Map<HoodEntity, PrismEntity> hoods = new java.util.HashMap<>();
            for (Metal metal : Metal.values()) {
                int i = metal.ordinal();
                BlockPos pos = PrismTests.Inside.standing(sea, player, metal, i % 5 * 8 - 16, i / 5 * 8 - 12), middle = pos.above(3);
                all.put(metal, pos);
                sea.level.setBlockAndUpdate(middle, Content.COMBINERATOR.get().defaultBlockState().setValue(BlazeCombinerator.FACING, Direction.SOUTH));
                prism(sea, middle.south(2), Direction.SOUTH);
                pipe(sea, player, middle.south(), middle.south());
                link(sea, player, middle.south(2), middle, Direction.WEST);
                // Another one of the same kind, through a hood.
                BlockPos second = pos.east(3);
                PylonTests.place(player, CreateTests.Inside.packed(sea, player, metal), second.below());
                HoodEntity hood = hood(sea, player, second, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
                hoods.put(hood, feed(sea, player, second.above(2), middle, Direction.EAST));
                for (BlockPos one : new BlockPos[]{pos, second}) PrismTests.Inside.wake(sea, one, true);
            }
            Plan plan = new Plan();
            plan.then(10, () -> hoods.forEach((hood, prism) -> link(sea, player, prism.getBlockPos(), hood.getBlockPos(), Direction.SOUTH)));
            plan.then(250, () -> {
                List<Metal> wrong = new java.util.ArrayList<>();
                all.forEach((metal, pos) -> {
                    CombineratorEntity hub = (CombineratorEntity) sea.level.getBlockEntity(pos.above(3));
                    Pylon pylon = PrismTests.Inside.pylon(sea, pos);
                    boolean right = pylon.ascent().isThere() && pylon.shown() == null && hub.inside() == 2 && ((PrismEntity) sea.level.getBlockEntity(pos.above(3).south(2))).magnitude() == 2;
                    DevTest.LOG.info("FEEDS {}: {}, {} ticks up, {} inside, {}, cage {}", metal, right, pylon.ascent().ticks(), hub.inside(), hub.status(), sea.level.getBlockState(pos));
                    // That one only comes when there is something to etch.
                    if (right == (metal == Metal.INVAR)) wrong.add(metal);
                });
                helper.assertTrue(wrong.isEmpty(), "do not get there: " + wrong);
            });
            sea.run(390, plan::run);
        }

        static void clashes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 72, 14);
            ServerPlayer player = sea.player(5, YARD, 10);
            BlockPos one = CreateTests.Inside.at(sea, -4, 0), left = one.above(3), right = CreateTests.Inside.at(sea, 4, 0).above(3), next = left.north(3), goal = next.above(2);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), one.below());
            sea.level.setBlockAndUpdate(next, Content.COMBINERATOR.get().defaultBlockState());
            for (BlockPos pos : new BlockPos[]{left, right}) sea.level.setBlockAndUpdate(pos, Content.COMBINERATOR.get().defaultBlockState().setValue(BlazeCombinerator.FACING, Direction.NORTH));
            prism(sea, one.above(), Direction.UP);
            prism(sea, goal, Direction.UP);
            pipe(sea, player, next.above(), next.above());
            coil(sea, player, left.north(), left.north(2));
            coil(sea, player, left.north(2).east(), left.north(2).east(3));
            coil(sea, player, right.north(), right.north(2));
            coil(sea, player, right.north(2).west(3), right.north(2).west());
            // And another one through a hood.
            BlockPos two = one.west(3);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), two.below());
            HoodEntity hood = hood(sea, player, two, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            PrismEntity west = feed(sea, player, two.above(2), left, Direction.WEST);
            CombineratorEntity hub = (CombineratorEntity) sea.level.getBlockEntity(left);
            BlockPos gap = left.north(2).east(4);
            java.util.function.LongSupplier left0 = () -> BlockPos.betweenClosedStream(left.north(2), right.north(1)).filter(pos -> sea.level.getBlockState(pos).is(Content.COILED_PIPE.get())).count();
            Plan plan = new Plan();
            // Without any blaze nothing happens.
            plan.then(10, () -> {
                link(sea, player, goal, next, Direction.DOWN);
                link(sea, player, west.getBlockPos(), hood.getBlockPos(), Direction.SOUTH);
                coil(sea, player, gap, gap);
            });
            plan.then(30, () -> {
                helper.assertTrue(left0.getAsLong() == 11, "it breaks without a blaze: " + left0.getAsLong());
                sea.level.destroyBlock(gap, false);
                for (BlockPos pos : new BlockPos[]{one, two}) PrismTests.Inside.wake(sea, pos, true);
            });
            plan.then(120, () -> {
                helper.assertTrue(hub.inside() == 2 && left0.getAsLong() == 10, "no blaze in there: " + hub.inside() + " " + hub.status());
                coil(sea, player, gap, gap);
            });
            plan.then(12, () -> {
                DevTest.LOG.info("CLASH leaves {} pipes", left0.getAsLong());
                helper.assertTrue(sea.level.getBlockState(gap).isAir() && left0.getAsLong() <= 8 && left0.getAsLong() > 0, "the pipes hold: " + left0.getAsLong());
                helper.assertTrue(sea.level.getBlockState(left).is(Content.COMBINERATOR.get()) && sea.level.getBlockState(right).is(Content.COMBINERATOR.get()), "a combinerator is gone");
            });
            sea.run(300, plan::run);
        }

        static void wrapped(GameTestHelper helper) {
            // With electrum wires this would be another one.
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(AllItems.BRASS_SHEET.asStack(), new ItemStack(Content.CAGED_PIPE_ITEM.get())));
            var found = helper.getLevel().getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, helper.getLevel());
            helper.assertTrue(found.size() == 1 && found.getFirst().value().assemble(grid, helper.getLevel().registryAccess()).is(Content.COILED_PIPE_ITEM.get()), "recipes: " + found);
            Sea sea = CreateTests.Inside.sea(helper, 73, 10);
            ServerPlayer player = sea.player(0, YARD, 7);
            int row = 0;
            for (io.github.ashrielv.thebrine.hood.CagedPipe kind : List.of(Content.CAGED_PIPE.get(), Content.COILED_PIPE.get())) {
                BlockPos pos = CreateTests.Inside.at(sea, 0, row++ * 4 - 4).above();
                pipe(sea, player, pos.west(), pos.east(), kind);
                PylonTests.useOn(player, AllBlocks.BRASS_CASING.asStack(3), pos, Direction.NORTH);
                java.util.function.Supplier<net.minecraft.world.level.block.state.BlockState> state = () -> sea.level.getBlockState(pos);
                helper.assertTrue(io.github.ashrielv.thebrine.hood.Cased.at(sea.level, pos) == AllBlocks.BRASS_CASING.get() && player.getMainHandItem().getCount() == 3 && state.get().getShape(sea.level, pos) == Shapes.block(), "no casing: " + state.get());
                pipe(sea, player, pos.above(), pos.above(), kind);
                helper.assertTrue(!io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(state.get(), Direction.UP) && !io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(sea.level.getBlockState(pos.above()), Direction.DOWN), "connects through the casing");
                sea.level.removeBlock(pos.east(), false);
                helper.assertTrue(io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(state.get(), Direction.EAST), "closes in the casing");
                PylonTests.useOn(player, new ItemStack(AllItems.WRENCH.get()), pos, Direction.NORTH);
                helper.assertTrue(state.get().is(kind) && sea.level.getBlockEntity(pos) == null && state.get().getShape(sea.level, pos) != Shapes.block() && io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(state.get(), Direction.UP), "the wrench does not take it off: " + state.get());
            }
            // They do not care for each other, nor do the ordinary ones for the sides of a combinerator.
            BlockPos at = CreateTests.Inside.at(sea, 4, 4).above();
            sea.level.setBlockAndUpdate(at, Content.COMBINERATOR.get().defaultBlockState());
            pipe(sea, player, at.west(), at.west());
            coil(sea, player, at.west(2), at.west(2));
            coil(sea, player, at.east(), at.east());
            helper.assertTrue(!io.github.ashrielv.thebrine.hood.CagedPipe.leads(sea.level.getBlockState(at.west()), sea.level.getBlockState(at), Direction.EAST) && !io.github.ashrielv.thebrine.hood.CagedPipe.leads(sea.level.getBlockState(at.west(2)), sea.level.getBlockState(at.west()), Direction.EAST)
                    && io.github.ashrielv.thebrine.hood.CagedPipe.leads(sea.level.getBlockState(at.east()), sea.level.getBlockState(at), Direction.WEST), "fits where it should not");
            // Both fit onto the output. Only the ordinary ones go on to prisms and through tethers.
            java.util.function.BiPredicate<BlockPos, Direction> opens = (pos, side) -> io.github.ashrielv.thebrine.hood.CagedPipe.isOpen(sea.level.getBlockState(pos), side);
            BlockPos up = at.above();
            for (io.github.ashrielv.thebrine.hood.CagedPipe kind : List.of(Content.CAGED_PIPE.get(), Content.COILED_PIPE.get())) {
                boolean plain = kind == Content.CAGED_PIPE.get();
                sea.level.setBlockAndUpdate(up, Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(up.above(), TetherParts.BLAZE_TETHER.get().defaultBlockState());
                pipe(sea, player, up, up, kind);
                helper.assertTrue(opens.test(up, Direction.DOWN) && io.github.ashrielv.thebrine.hood.CagedPipe.leads(sea.level.getBlockState(up), sea.level.getBlockState(at), Direction.DOWN), kind + " does not fit onto the output");
                pipe(sea, player, up.east(), up.east(), kind);
                helper.assertTrue(opens.test(up, Direction.EAST) && opens.test(up, Direction.UP) == plain, kind + " and the tether: " + sea.level.getBlockState(up));
                sea.level.setBlockAndUpdate(up.east(), Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(up.above(), Blocks.AIR.defaultBlockState());
                prism(sea, up.above(), Direction.UP);
                helper.assertTrue(plain == io.github.ashrielv.thebrine.hood.CagedPipe.leads(sea.level.getBlockState(up), sea.level.getBlockState(up.above()), Direction.UP), kind + " and the prism");
                sea.level.setBlockAndUpdate(up.above(), Blocks.AIR.defaultBlockState());
            }
            helper.succeed();
        }

        static void walled(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 70, 28);
            ServerPlayer player = sea.player(-14, YARD, 12);
            BlockPos one = CreateTests.Inside.at(sea, -14, 0), two = CreateTests.Inside.at(sea, -9, 5), middle = CreateTests.Inside.at(sea, -9, 0).above(2), end = middle.above(2).east();
            for (BlockPos pos : new BlockPos[]{one, two}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.CONSTANTAN), pos.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), second = hood(sea, player, two, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            sea.level.setBlockAndUpdate(middle, Content.COMBINERATOR.get().defaultBlockState());
            prism(sea, end, Direction.EAST);
            PrismEntity west = feed(sea, player, one.above(2), middle, Direction.WEST), south = feed(sea, player, two.above(2), middle, Direction.SOUTH);
            pipe(sea, player, middle.above(), middle.above(2));
            for (BlockPos pos : new BlockPos[]{one, two}) PrismTests.Inside.wake(sea, pos, true);
            WorkingPylon own = (WorkingPylon) sea.level.getBlockEntity(one);
            net.minecraft.world.entity.Mob husk = sea.still(net.minecraft.world.entity.EntityType.HUSK, 27, YARD, 0.5);
            java.util.function.DoubleSupplier walk = () -> {
                net.minecraft.world.phys.Vec3 before = husk.position();
                for (int i = 0; i < 30; i++) husk.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(-0.5, 0, 0));
                double way = before.x - husk.getX();
                husk.moveTo(before);
                return way;
            };
            net.minecraft.world.entity.Entity[] shots = new net.minecraft.world.entity.Entity[3];
            java.util.function.Supplier<io.github.ashrielv.thebrine.metal.Bastion> shield = () -> ((io.github.ashrielv.thebrine.metal.Bulwark) ((PrismEntity) sea.level.getBlockEntity(end)).pylon().power()).shield();
            Plan plan = new Plan();
            plan.then(10, () -> {
                link(sea, player, west.getBlockPos(), first.getBlockPos(), Direction.SOUTH);
                link(sea, player, end, middle, Direction.DOWN);
                link(sea, player, south.getBlockPos(), second.getBlockPos(), Direction.SOUTH);
            });
            plan.then(120, () -> sea.level.setBlockAndUpdate(end.east().above(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
            plan.then(60, () -> {
                helper.assertTrue(shield.get().stands(Direction.EAST) && shield.get().health(Direction.EAST) == 60, "no wall: " + shield.get().health(Direction.EAST));
                double y = end.getY() - sea.origin.y + 0.5;
                // At its middle, at an edge that one alone would not reach, and past it.
                for (int i = 0; i < 3; i++) shots[i] = PrismPowerTests.Inside.arrow(sea, player, new net.minecraft.world.phys.Vec3(28, y, 0.5 + new double[]{0, 5.8, 8}[i]), new net.minecraft.world.phys.Vec3(-2, 0, 0));
            });
            plan.then(6, () -> {
                DevTest.LOG.info("HOODED WALL has {} left, arrows {} {} {}", shield.get().health(Direction.EAST), shots[0].isRemoved(), shots[1].isRemoved(), shots[2].isRemoved());
                helper.assertTrue(shots[0].isRemoved() && shots[1].isRemoved() && shield.get().health(Direction.EAST) < 60, "arrows go through");
                helper.assertTrue(!shots[2].isRemoved(), "stops what does not touch it");
                own.setPrismSetting(io.github.ashrielv.thebrine.compat.create.ShieldMode.ENTITIES.ordinal());
            });
            plan.then(20, () -> {
                double way = walk.getAsDouble();
                DevTest.LOG.info("HOODED WALL lets a husk {} far", way);
                // The lower edge of the larger wall is below the ground.
                helper.assertTrue(way < 6, "a husk gets through: " + way);
            });
            sea.run(400, plan::run);
        }

        /** As if the world had been saved and loaded. */
        private static void loadAgain(Sea sea, BlockPos pos) {
            net.minecraft.nbt.CompoundTag tag = sea.level.getBlockEntity(pos).saveWithFullMetadata(sea.level.registryAccess());
            sea.level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, sea.level.getBlockState(pos), tag, sea.level.registryAccess()));
        }

        static void comesBack(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 66, 20);
            ServerPlayer player = sea.player(5, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -5, 0), two = CreateTests.Inside.at(sea, 0, 5), middle = CreateTests.Inside.at(sea, 0, 0).above(2), end = middle.above(2);
            // It has its turn before the pylons.
            prism(sea, end, Direction.UP);
            for (BlockPos pos : new BlockPos[]{one, two}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.NICKEL), pos.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), second = hood(sea, player, two, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            sea.level.setBlockAndUpdate(middle, Content.COMBINERATOR.get().defaultBlockState());
            PrismEntity west = feed(sea, player, one.above(2), middle, Direction.WEST), south = feed(sea, player, two.above(2), middle, Direction.SOUTH);
            pipe(sea, player, middle.above(), middle.above());
            for (BlockPos pos : BlockPos.betweenClosed(end.offset(-2, 10, -2), end.offset(2, 10, 2))) sea.level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            for (BlockPos pos : new BlockPos[]{one, two}) PrismTests.Inside.wake(sea, pos, true);
            java.util.function.Supplier<Pylon> guest = () -> ((PrismEntity) sea.level.getBlockEntity(end)).pylon();
            Plan plan = new Plan();
            plan.then(10, () -> {
                link(sea, player, west.getBlockPos(), first.getBlockPos(), Direction.SOUTH);
                link(sea, player, end, middle, Direction.DOWN);
                link(sea, player, south.getBlockPos(), second.getBlockPos(), Direction.SOUTH);
            });
            plan.then(120, () -> sea.level.setBlockAndUpdate(end.above().east(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
            plan.then(60, () -> {
                for (BlockPos pos : new BlockPos[]{end, middle, west.getBlockPos(), south.getBlockPos(), first.getBlockPos(), second.getBlockPos(), one, two}) loadAgain(sea, pos);
            });
            plan.then(60, () -> PrismTests.Inside.fuel(sea, one, "nickel"));
            plan.then(20, () -> {
                int inside = ((CombineratorEntity) sea.level.getBlockEntity(middle)).inside();
                DevTest.LOG.info("COMES BACK fuel in one: {} {} {}", guest.get().isFueled(), guest.get().magnitude(), inside);
                helper.assertTrue(guest.get().isFueled() && guest.get().magnitude() == 1 && inside == 1, "one of them has fuel, and " + guest.get().magnitude() + " count");
                PrismTests.Inside.fuel(sea, two, "nickel");
            });
            plan.then(20, () -> {
                helper.assertTrue(guest.get().isFueled() && guest.get().magnitude() == 2, "both have fuel, and " + guest.get().magnitude() + " count");
                for (BlockPos pos : new BlockPos[]{one, two}) sea.level.destroyBlock(pos, false);
            });
            plan.then(5, () -> helper.assertTrue(!(guest.get() instanceof Pylon pylon && pylon.power() instanceof io.github.ashrielv.thebrine.metal.NickelTether tether && tether.isBusy()), "goes on without any pylon"));
            sea.run(400, tick -> {
                if (tick >= 185 && tick < 290) {
                    boolean holds = guest.get() != null && guest.get().power() instanceof io.github.ashrielv.thebrine.metal.NickelTether tether && tether.phase() == io.github.ashrielv.thebrine.metal.NickelTether.Phase.HELD;
                    helper.assertTrue(holds && (tick > 240 || guest.get().magnitude() == 2), "lets go in tick " + tick);
                }
                return plan.run(tick);
            });
        }

        static void limited(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 67, 20);
            ServerPlayer player = sea.player(-15, YARD, 15);
            BlockPos uranium = PrismTests.Inside.standing(sea, player, Metal.URANIUM, 0, 0), platinum = PrismTests.Inside.standing(sea, player, Metal.PLATINUM, 10, 0), tin = PrismTests.Inside.standing(sea, player, Metal.TIN, -10, 0);
            for (BlockPos pos : BlockPos.betweenClosed(uranium.offset(-1, 10, -1), uranium.offset(1, 10, 1))) sea.level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            Husk near = PrismTests.Inside.target(sea, 0.5, 0.5, 100), far = PrismTests.Inside.target(sea, 0.5, 0.5, 100);
            near.setNoGravity(true);
            far.setNoGravity(true);
            near.setPos(near.getX(), uranium.getY() + 10 + 36, near.getZ());
            far.setPos(far.getX(), uranium.getY() + 10 + 44, far.getZ());
            PrismTests.Inside.fuel(sea, uranium, "uranium");
            for (BlockPos pos : new BlockPos[]{uranium, platinum, tin}) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            plan.then(330, () -> PrismTests.Inside.trigger(sea, uranium, true));
            plan.then(20, () -> {
                double wide = ((io.github.ashrielv.thebrine.metal.PrismPower) PrismTests.Inside.pylon(sea, platinum).power()).swell();
                int cry = ((io.github.ashrielv.thebrine.metal.PrismPower) PrismTests.Inside.pylon(sea, tin).power()).whole();
                DevTest.LOG.info("LIMITS near {} far {}, platinum {}, tin {}", near.isAlive(), far.isAlive(), wide, cry);
                helper.assertTrue(!near.isAlive() && far.isAlive(), "the blast is not 40 blocks wide");
                helper.assertTrue(Math.abs(wide * wide - 8) < 0.01, "the tunnel is " + wide + " times as wide");
                helper.assertTrue(cry == 28, "a cry every " + cry);
            });
            sea.run(450, tick -> {
                for (BlockPos pos : new BlockPos[]{uranium, platinum}) PrismTests.Inside.pylon(sea, pos).setMagnitude(16);
                PrismTests.Inside.pylon(sea, tin).setHelpers(16);
                return plan.run(tick);
            });
        }

        /** Puts one of these on top of a pylon. Returns what it knows. */
        static HoodEntity hood(Sea sea, ServerPlayer player, BlockPos pylon, ItemStack stack) {
            PylonTests.useOn(player, stack, pylon, Direction.NORTH);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return BlazeHood.at(sea.level, pylon, sea.level.getBlockState(pylon));
        }

        /** A new one that knows the network of this one. */
        static ItemStack tuned(ServerPlayer player, HoodEntity hood) {
            PylonTests.useOn(player, new ItemStack(Content.BLAZE_HOOD_ITEM.get()), hood.getBlockPos(), Direction.NORTH);
            ItemStack stack = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return stack;
        }

        static void pipe(Sea sea, ServerPlayer player, BlockPos from, BlockPos to) {
            pipe(sea, player, from, to, Content.CAGED_PIPE.get());
        }

        /** The other kind, for what comes out of a combinerator. */
        static void coil(Sea sea, ServerPlayer player, BlockPos from, BlockPos to) {
            pipe(sea, player, from, to, Content.COILED_PIPE.get());
        }

        /** A prism that points into a combinerator, and a pipe to it. */
        static PrismEntity feed(Sea sea, ServerPlayer player, BlockPos from, BlockPos combinerator, Direction side) {
            BlockPos chamber = prism(sea, combinerator.relative(side, 2), side.getOpposite());
            pipe(sea, player, from, combinerator.relative(side, 3));
            return (PrismEntity) sea.level.getBlockEntity(chamber);
        }

        private static void pipe(Sea sea, ServerPlayer player, BlockPos from, BlockPos to, io.github.ashrielv.thebrine.hood.CagedPipe kind) {
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
                BlockPos at = pos.immutable();
                sea.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                sea.level.setBlockAndUpdate(at, kind.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(kind), new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), Direction.UP, at, false))));
            }
        }

        static void link(Sea sea, ServerPlayer player, BlockPos prism, HoodEntity hood) {
            PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), prism, Direction.NORTH);
            sea.helper.assertTrue(player.getMainHandItem().has(TetherParts.PRISM.get()), "is not tuned to the prism");
            PylonTests.useOn(player, player.getMainHandItem(), hood.getBlockPos(), Direction.SOUTH);
            sea.helper.assertTrue(player.getMainHandItem().isEmpty() && sea.level.getBlockState(hood.getBlockPos().south()).is(TetherParts.TETHER_LINK.get()), "no link on the hood");
        }

        static BlockPos prism(Sea sea, BlockPos pos, Direction way) {
            sea.level.setBlockAndUpdate(pos, Content.BLAZE_PRISM.get().defaultBlockState().setValue(BlazePrism.FACING, way));
            sea.level.setBlockAndUpdate(pos.relative(way), Content.BLAZE_PRISM.get().defaultBlockState().setValue(BlazePrism.FACING, way).setValue(BlazePrism.PART, BlazePrism.Part.BURNER));
            sea.level.setBlockAndUpdate(pos, sea.level.getBlockState(pos));
            sea.helper.assertTrue(sea.level.getBlockEntity(pos) instanceof PrismEntity, "no prism there");
            return pos;
        }

        static void shared(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 57, 20);
            ServerPlayer player = sea.player(-4, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -10, 0), two = CreateTests.Inside.at(sea, -6, 0), other = CreateTests.Inside.at(sea, -2, 0), end = CreateTests.Inside.at(sea, 2, 0).above(2);
            for (BlockPos pos : new BlockPos[]{one, two}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.SILVER), pos.below());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), other.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            helper.assertTrue(first != null && first.network() != null && first.status() == HoodEntity.Status.NO_OUTPUT, "no new network: " + first);
            // Only one kind of blaze fits in.
            helper.assertTrue(hood(sea, player, other, tuned(player, first)) == null, "lead goes into a network of silver");
            HoodEntity second = hood(sea, player, two, tuned(player, first)), third = hood(sea, player, other, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            helper.assertTrue(second.network().equals(first.network()) && !third.network().equals(first.network()), "wrong networks");
            prism(sea, end, Direction.EAST);
            pipe(sea, player, one.above(2), end.west());
            helper.assertTrue(sea.level.getBlockState(two.above(2)).getValue(CagedPipe.SIDES.get(Direction.DOWN)) == PipeEnd.END && sea.level.getBlockState(two.above(2)).getValue(CagedPipe.SIDES.get(Direction.EAST)) == PipeEnd.PIPE
                    && sea.level.getBlockState(two.above(2)).getValue(CagedPipe.SIDES.get(Direction.UP)) == PipeEnd.NONE && sea.level.getBlockState(end.west()).getValue(CagedPipe.SIDES.get(Direction.EAST)) == PipeEnd.END, "bends the wrong way: " + sea.level.getBlockState(two.above(2)));
            PrismEntity prism = (PrismEntity) sea.level.getBlockEntity(end);
            Husk target = PrismTests.Inside.target(sea, 14.5, 0.5, 1000);
            target.setNoGravity(true);
            target.setPos(target.getX(), end.getY() - 0.8 , target.getZ());
            BlockPos trigger = end.east().below();
            for (BlockPos pos : new BlockPos[]{one, two, other}) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            List<Integer> hits = new ArrayList<>();
            plan.then(60, () -> {
                helper.assertTrue(first.status() == HoodEntity.Status.UNLINKED && second.size() == 2 && !PrismTests.Inside.pylon(sea, one).ascent().isAway() && prism.pylon() == null, "goes somewhere without a link: " + first.status() + " " + second.size());
                link(sea, player, end, second);
            });
            plan.then(150, () -> {
                Pylon guest = prism.pylon();
                DevTest.LOG.info("HOOD: {} {} {}, guest {} helpers {} up {}", first.status(), second.status(), third.status(), guest, guest == null ? 0 : guest.helpers(), guest == null ? 0 : guest.ascent().ticks());
                helper.assertTrue(first.status() == HoodEntity.Status.LINKED && second.status() == HoodEntity.Status.LINKED && third.status() == HoodEntity.Status.UNLINKED, "wrong: " + first.status() + " " + third.status());
                helper.assertTrue(guest != null && guest.isGuest() && guest.ascent().isThere() && guest.helpers() == 2 && guest.soul().metal() == Metal.SILVER, "nobody comes");
                helper.assertTrue(!PrismTests.Inside.pylon(sea, other).ascent().isAway(), "the lead blaze goes as well");
                sea.level.setBlockAndUpdate(trigger, Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
            float[] last = {1000};
            plan.then(180, () -> {
                DevTest.LOG.info("HOOD hits at {}", hits);
                helper.assertTrue(hits.size() >= 3 && Math.abs(hits.get(2) - hits.get(1) - 40) <= 1, "not twice as fast: " + hits);
                // One of them leaves.
                PrismTests.Inside.wake(sea, one, false);
            });
            plan.then(80, () -> {
                helper.assertTrue(prism.pylon().helpers() == 1 && prism.pylon().ascent().isThere() && !PrismTests.Inside.pylon(sea, one).ascent().isAway(), "still two of them");
                sea.level.destroyBlock(two.above(2).east(), false);
            });
            plan.then(120, () -> {
                helper.assertTrue(second.status() == HoodEntity.Status.NO_OUTPUT && prism.pylon() == null && !PrismTests.Inside.pylon(sea, two).ascent().isAway(), "still there with a broken pipe: " + second.status());
                // Without its blaze a pylon is out of the network.
                sea.level.destroyBlock(one, false);
            });
            plan.then(20, () -> helper.assertTrue(first.network() == null && first.status() == HoodEntity.Status.NO_PYLON && second.size() == 1, "still in the network: " + first.status() + " " + second.size()));
            sea.run(900, tick -> {
                if (target.getHealth() < last[0]) hits.add(tick);
                last[0] = target.getHealth();
                return plan.run(tick);
            });
        }

        static void settings(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 58, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -6, 0), two = CreateTests.Inside.at(sea, -3, 0), wrong = CreateTests.Inside.at(sea, -3, 4).above(2), right = CreateTests.Inside.at(sea, 2, 0).above(2);
            for (BlockPos pos : new BlockPos[]{one, two}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.NICKEL), pos.below());
            WorkingPylon a = (WorkingPylon) sea.level.getBlockEntity(one), b = (WorkingPylon) sea.level.getBlockEntity(two);
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), second = hood(sea, player, two, tuned(player, first));
            prism(sea, right, Direction.EAST);
            prism(sea, wrong, Direction.SOUTH);
            pipe(sea, player, two.above(2), right.west());
            pipe(sea, player, one.above(2), one.above(2).south(4));
            pipe(sea, player, one.above(2).south(4).above(), one.above(2).south(4).above());
            Plan plan = new Plan();
            plan.then(20, () -> {
                a.setPrismSetting(5);
                link(sea, player, right, second);
            });
            plan.then(10, () -> {
                helper.assertTrue(b.prismSetting() == 5, "the other one says " + b.prismSetting());
                helper.assertTrue(second.status() == HoodEntity.Status.LINKED && first.status() == HoodEntity.Status.NO_OUTPUT, second.status() + " " + first.status());
                b.setPrismSetting(3);
                // This leads to a prism, but not to theirs.
                sea.level.setBlockAndUpdate(one.above(2).south(4).above(), Blocks.AIR.defaultBlockState());
                pipe(sea, player, one.above(2).south(4).east(), wrong.north().south());
                prism(sea, wrong.south(), Direction.SOUTH);
            });
            plan.then(50, () -> {
                DevTest.LOG.info("HOOD settings {} {}, {} {}", a.prismSetting(), b.prismSetting(), first.status(), second.status());
                helper.assertTrue(a.prismSetting() == 3 && first.status() == HoodEntity.Status.UNREACHABLE, "says " + a.prismSetting() + " " + first.status());
                // Without the link there is no prism for any of them.
                sea.level.destroyBlock(second.getBlockPos().south(), false);
            });
            plan.then(50, () -> helper.assertTrue(second.status() == HoodEntity.Status.UNLINKED, "still linked"));
            sea.run(400, plan::run);
        }

        static void cased(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 59, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos pos = PrismTests.Inside.standing(sea, player, Metal.IRON, 0, 0), chamber = pos.above(), burner = pos.above(2);
            PrismEntity prism = (PrismEntity) sea.level.getBlockEntity(chamber);
            ItemStack iron = AllBlocks.INDUSTRIAL_IRON_BLOCK.asStack(), sheet = AllItems.BRASS_SHEET.asStack(), glass = new ItemStack(net.minecraft.world.item.Items.TINTED_GLASS);
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(iron, glass, iron, sheet, new ItemStack(net.minecraft.world.item.Items.SOUL_SAND), sheet, iron, AllItems.PROPELLER.asStack(), iron));
            var found = sea.level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, sea.level);
            helper.assertTrue(found.size() == 1 && found.getFirst().value().assemble(grid, sea.level.registryAccess()).is(Content.BLAZE_HOOD_ITEM.get()), "recipes: " + found);
            PylonTests.useOn(player, AllBlocks.ANDESITE_CASING.asStack(3), burner, Direction.NORTH);
            helper.assertTrue(prism.casing() == AllBlocks.ANDESITE_CASING.get() && sea.level.getBlockState(chamber).getValue(BlazePrism.CASED) && sea.level.getBlockState(burner).getValue(BlazePrism.CASED) && player.getMainHandItem().getCount() == 3, "no casing: " + sea.level.getBlockState(burner));
            helper.assertTrue(sea.level.getBlockState(burner).getShape(sea.level, burner) == Shapes.block(), "is no whole block");
            PylonTests.useOn(player, AllBlocks.BRASS_CASING.asStack(), chamber, Direction.NORTH);
            helper.assertTrue(prism.casing() == AllBlocks.BRASS_CASING.get() && prism.getUpdateTag(sea.level.registryAccess()).getString("Casing").equals("create:brass_casing"), "still the old one");
            PylonTests.useOn(player, new ItemStack(AllItems.WRENCH.get()), burner, Direction.NORTH);
            helper.assertTrue(prism.casing() == null && !sea.level.getBlockState(burner).getValue(BlazePrism.CASED) && !sea.level.getBlockState(chamber).getValue(BlazePrism.CASED), "the wrench does not take it off");
            helper.succeed();
        }

        /** Puts a link from there onto that side of something else. */
        static void link(Sea sea, ServerPlayer player, BlockPos from, BlockPos to, Direction side) {
            PylonTests.useOn(player, new ItemStack(TetherParts.TETHER_LINK_ITEM.get()), from, Direction.NORTH);
            sea.helper.assertTrue(player.getMainHandItem().has(TetherParts.PRISM.get()), "is not tuned");
            PylonTests.useOn(player, player.getMainHandItem(), to, side);
            sea.helper.assertTrue(sea.level.getBlockState(to.relative(side)).is(TetherParts.TETHER_LINK.get()), "no link there: " + sea.level.getBlockState(to.relative(side)));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }

        static void combined(GameTestHelper helper) {
            net.minecraft.world.item.Item iron = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "industrial_iron_block")), glass = net.minecraft.world.item.Items.TINTED_GLASS;
            net.minecraft.world.item.crafting.CraftingInput grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.stream.Stream.of(iron, net.minecraft.world.item.Items.SMOOTH_QUARTZ, iron, glass, net.minecraft.world.item.Items.BEACON, glass, iron, glass, iron).map(ItemStack::new).toList());
            helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, helper.getLevel()).map(recipe -> recipe.value().assemble(grid, helper.getLevel().registryAccess()).is(Content.COMBINERATOR_ITEM.get())).orElse(false), "no combinerator out of that");
            Sea sea = CreateTests.Inside.sea(helper, 63, 14);
            ServerPlayer player = sea.player(5, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -5, 0), two = CreateTests.Inside.at(sea, 0, 5), other = CreateTests.Inside.at(sea, 5, 0), middle = CreateTests.Inside.at(sea, 0, 0).above(2), end = middle.above(2);
            for (BlockPos pos : new BlockPos[]{one, two}) PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), pos.below());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.SILVER), other.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), second = hood(sea, player, two, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), third = hood(sea, player, other, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            sea.level.setBlockAndUpdate(middle, Content.COMBINERATOR.get().defaultBlockState());
            CombineratorEntity hub = (CombineratorEntity) sea.level.getBlockEntity(middle);
            prism(sea, end, Direction.UP);
            PrismEntity west = feed(sea, player, one.above(2), middle, Direction.WEST), south = feed(sea, player, two.above(2), middle, Direction.SOUTH), east = feed(sea, player, other.above(2), middle, Direction.EAST);
            pipe(sea, player, middle.above(), middle.above());
            PrismEntity prism = (PrismEntity) sea.level.getBlockEntity(end);
            for (BlockPos pos : new BlockPos[]{one, two, other}) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            float[] bulk = new float[1];
            plan.then(20, () -> {
                helper.assertTrue(hub.status() == HoodEntity.Status.UNLINKED && first.status() == HoodEntity.Status.UNLINKED, "before: " + hub.status() + " " + first.status());
                helper.assertTrue(west.sink() == hub, "does not point into it");
                link(sea, player, west.getBlockPos(), first.getBlockPos(), Direction.SOUTH);
            });
            plan.then(20, () -> {
                helper.assertTrue(first.status() == HoodEntity.Status.BEYOND && prism.pylon() == null, "without a prism: " + first.status());
                // A hood that has the prism to itself loses it, and does not get it back.
                io.github.ashrielv.thebrine.hood.HoodNetworks networks = io.github.ashrielv.thebrine.hood.HoodNetworks.of(sea.level);
                link(sea, player, end, third.getBlockPos(), Direction.SOUTH);
                helper.assertTrue(prism.id().equals(networks.get(third.network()).prism()), "no direct link");
                link(sea, player, end, middle, Direction.DOWN);
                helper.assertTrue(networks.get(third.network()).prism() == null && prism.id().equals(networks.get(hub.network()).prism()), "the direct link is still there");
                sea.level.destroyBlock(third.getBlockPos().south(), false);
                link(sea, player, end, third.getBlockPos(), Direction.SOUTH);
                helper.assertTrue(networks.get(third.network()).prism() == null && prism.id().equals(networks.get(hub.network()).prism()), "a hood next to a combinerator");
                sea.level.destroyBlock(third.getBlockPos().south(), false);
                link(sea, player, south.getBlockPos(), second.getBlockPos(), Direction.SOUTH);
            });
            plan.then(150, () -> {
                Pylon guest = prism.pylon();
                DevTest.LOG.info("COMBINED {} {} {}, {} inside, guest {} helpers {} might {}", hub.status(), first.status(), second.status(), hub.inside(), guest, guest == null ? 0 : guest.helpers(), prism.magnitude());
                helper.assertTrue(hub.status() == HoodEntity.Status.LINKED && first.status() == HoodEntity.Status.LINKED && second.status() == HoodEntity.Status.LINKED && hub.inside() == 2 && sea.level.getBlockState(middle).getValue(BlazeCombinerator.LIT), "wrong: " + hub.status() + " " + first.status() + " " + second.status());
                helper.assertTrue(guest != null && guest.ascent().isThere() && guest.helpers() == 1 && prism.magnitude() == 2, "not one that is twice as strong");
                sea.level.setBlockAndUpdate(end.above().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                sea.level.setBlockAndUpdate(end.above().west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
            plan.then(60, () -> {
                helper.assertTrue(Math.abs(bulk[0] - 1.587F) < 0.01, "its bolts are this large: " + bulk[0]);
                PrismTests.Inside.wake(sea, one, false);
            });
            plan.then(60, () -> {
                helper.assertTrue(prism.magnitude() == 1 && hub.inside() == 1 && prism.pylon().ascent().isThere(), "still " + prism.magnitude());
                // Another kind has to stay outside.
                link(sea, player, east.getBlockPos(), third.getBlockPos(), Direction.SOUTH);
            });
            plan.then(60, () -> {
                helper.assertTrue(!hub.accepts(HoodEntity.kind(Pylon.at(sea.level, other).soul())) && hub.inside() == 1 && prism.pylon().soul().metal() == Metal.LEAD && (east.pylon() == null || !east.pylon().ascent().isAway()), "another kind gets in");
                for (BlockPos pos : new BlockPos[]{one, two}) sea.level.destroyBlock(pos, false);
            });
            plan.then(200, () -> {
                DevTest.LOG.info("COMBINED then {} {}, {}", third.status(), hub.inside(), prism.pylon());
                helper.assertTrue(third.status() == HoodEntity.Status.LINKED && hub.inside() == 1 && prism.pylon() != null && prism.pylon().soul().metal() == Metal.SILVER, "does not get in later: " + third.status());
                sea.level.destroyBlock(middle, false);
            });
            plan.then(110, () -> helper.assertTrue(prism.pylon() == null && east.sink() == null, "still there without it"));
            sea.run(850, tick -> {
                for (LeadBolt pin : sea.level.getEntitiesOfClass(LeadBolt.class, new net.minecraft.world.phys.AABB(end).inflate(20))) bulk[0] = pin.bulk();
                return plan.run(tick);
            });
        }

        /** One after the other: two pylons into the first one, and that one and a third pylon into the second one. */
        static void chained(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 65, 14);
            ServerPlayer player = sea.player(5, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -8, 0), two = CreateTests.Inside.at(sea, -4, 4), other = CreateTests.Inside.at(sea, 0, 4), low = CreateTests.Inside.at(sea, -4, 0).above(2), high = CreateTests.Inside.at(sea, 0, 0).above(4), end = high.above(2);
            HoodEntity[] hoods = new HoodEntity[3];
            for (BlockPos pos : new BlockPos[]{one, two, other}) {
                PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.NICKEL), pos.below());
                hoods[java.util.List.of(one, two, other).indexOf(pos)] = hood(sea, player, pos, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
                PrismTests.Inside.wake(sea, pos, true);
            }
            sea.level.setBlockAndUpdate(low, Content.COMBINERATOR.get().defaultBlockState());
            sea.level.setBlockAndUpdate(high, Content.COMBINERATOR.get().defaultBlockState());
            prism(sea, end, Direction.UP);
            PrismEntity west = feed(sea, player, one.above(2), low, Direction.WEST), south = feed(sea, player, two.above(2), low, Direction.SOUTH);
            pipe(sea, player, other.above(2), other.above(3));
            PrismEntity last = feed(sea, player, other.above(4), high, Direction.SOUTH);
            coil(sea, player, low.above(), low.above(2));
            coil(sea, player, low.above(2).east(), high.west());
            // To another side of it as well. Nobody counts twice because of that.
            coil(sea, player, high.west().north(), high.north());
            pipe(sea, player, high.above(), high.above());
            CombineratorEntity first = (CombineratorEntity) sea.level.getBlockEntity(low), second = (CombineratorEntity) sea.level.getBlockEntity(high);
            PrismEntity prism = (PrismEntity) sea.level.getBlockEntity(end);
            Plan plan = new Plan();
            plan.then(10, () -> {
                // In any order, and the first one of them does not need any.
                link(sea, player, west.getBlockPos(), hoods[0].getBlockPos(), Direction.SOUTH);
                link(sea, player, end, high, Direction.DOWN);
                link(sea, player, last.getBlockPos(), hoods[2].getBlockPos(), Direction.SOUTH);
                link(sea, player, south.getBlockPos(), hoods[1].getBlockPos(), Direction.SOUTH);
                ((WorkingPylon) sea.level.getBlockEntity(one)).setPrismSetting(7);
            });
            plan.then(150, () -> {
                int c = ((WorkingPylon) sea.level.getBlockEntity(other)).prismSetting();
                DevTest.LOG.info("CHAINED {} {}, {} and {} inside, might {}, setting {}", first.status(), second.status(), first.inside(), second.inside(), prism.magnitude(), c);
                helper.assertTrue(first.status() == HoodEntity.Status.LINKED && second.status() == HoodEntity.Status.LINKED && first.inside() == 2 && second.inside() == 3 && prism.magnitude() == 3, "does not add up");
                helper.assertTrue(c == 7, "the settings differ: " + c);
            });
            sea.run(300, plan::run);
        }

        static void large(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 64, 24);
            ServerPlayer player = sea.player(-20, YARD, 20);
            java.util.Map<Metal, BlockPos> all = new java.util.EnumMap<>(Metal.class);
            for (Metal metal : Metal.values()) {
                int i = metal.ordinal();
                BlockPos pos = PrismTests.Inside.standing(sea, player, metal, i % 5 * 8 - 16, i / 5 * 8 - 12);
                all.put(metal, pos);
                for (BlockPos roof : BlockPos.betweenClosed(pos.offset(-3, 9, -3), pos.offset(3, 11, 3))) sea.level.setBlockAndUpdate(roof, Blocks.DIRT.defaultBlockState());
            }
            java.util.function.ToIntFunction<Metal> hole = metal -> (int) BlockPos.betweenClosedStream(all.get(metal).offset(-3, 10, -3), all.get(metal).offset(3, 10, 3)).filter(pos -> sea.level.getBlockState(pos).isAir()).count();
            Runnable roofs = () -> all.forEach((metal, pos) -> {
                DevTest.LOG.info("LARGE {}: might {}, fueled {}, hole {}", metal, PrismTests.Inside.pylon(sea, pos).magnitude(), PrismTests.Inside.pylon(sea, pos).isFueled(), hole.applyAsInt(metal));
                for (BlockPos roof : BlockPos.betweenClosed(pos.offset(-3, 9, -3), pos.offset(3, 11, 3))) sea.level.setBlockAndUpdate(roof, Blocks.DIRT.defaultBlockState());
            });
            Plan plan = new Plan();
            plan.then(80, () -> all.values().forEach(pos -> PrismTests.Inside.trigger(sea, pos, true)));
            plan.then(200, () -> {
                int drilled = hole.applyAsInt(Metal.PLATINUM);
                roofs.run();
                helper.assertTrue(drilled == 49, "platinum makes a hole of " + drilled);
                all.forEach((metal, pos) -> PrismTests.Inside.trigger(sea, pos, false));
                all.forEach((metal, pos) -> {
                    String name = metal.name().toLowerCase(java.util.Locale.ROOT);
                    // Some of them only come with other mods.
                    boolean known = net.minecraft.core.registries.BuiltInRegistries.FLUID.getTag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "molten_" + name))).filter(tag -> tag.size() > 0).isPresent();
                    DevTest.LOG.info("LARGE fuel {}: {}", name, known);
                    if (known) PrismTests.Inside.fuel(sea, pos, name);
                });
            });
            plan.then(60, () -> all.values().forEach(pos -> PrismTests.Inside.trigger(sea, pos, true)));
            plan.then(260, () -> {
                int lead = hole.applyAsInt(Metal.LEAD);
                roofs.run();
                helper.assertTrue(lead >= 0, "lead makes a hole of " + lead);
            });
            sea.run(1100, tick -> {
                all.values().forEach(pos -> {
                    if (PrismTests.Inside.pylon(sea, pos) instanceof Pylon pylon) pylon.setMagnitude(4);
                });
                if (tick == 2) all.values().forEach(pos -> PrismTests.Inside.wake(sea, pos, true));
                return plan.run(tick);
            });
        }

        static void rivals(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 62, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos one = CreateTests.Inside.at(sea, -6, 0), two = CreateTests.Inside.at(sea, -3, 0), end = CreateTests.Inside.at(sea, 2, 0).above(2);
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.SILVER), one.below());
            PylonTests.place(player, CreateTests.Inside.packed(sea, player, Metal.LEAD), two.below());
            HoodEntity first = hood(sea, player, one, new ItemStack(Content.BLAZE_HOOD_ITEM.get())), second = hood(sea, player, two, new ItemStack(Content.BLAZE_HOOD_ITEM.get()));
            prism(sea, end, Direction.EAST);
            pipe(sea, player, one.above(2), end.west());
            Plan plan = new Plan();
            int[] wrong = new int[1];
            boolean[] both = new boolean[1];
            plan.then(10, () -> link(sea, player, end, first));
            plan.then(20, () -> {
                helper.assertTrue(first.status() == HoodEntity.Status.LINKED, "the first one is " + first.status());
                link(sea, player, end, second);
            });
            plan.then(10, () -> both[0] = true);
            plan.then(60, () -> {
                both[0] = false;
                DevTest.LOG.info("HOOD rivals: {} {}, wrong for {} ticks", first.status(), second.status(), wrong[0]);
                helper.assertTrue(wrong[0] == 0, "they take it from each other, wrong for " + wrong[0]);
                sea.level.destroyBlock(second.getBlockPos().south(), false);
            });
            // The link of the first one is still there.
            plan.then(30, () -> helper.assertTrue(first.status() == HoodEntity.Status.LINKED && second.status() == HoodEntity.Status.UNLINKED, "after that: " + first.status() + " " + second.status()));
            sea.run(300, tick -> {
                if (both[0] && (first.status() != HoodEntity.Status.UNLINKED || second.status() != HoodEntity.Status.LINKED)) wrong[0]++;
                return plan.run(tick);
            });
        }

        static void fires(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 61, 14);
            ServerPlayer player = sea.player(0, YARD, 12);
            BlockPos iron = PrismTests.Inside.standing(sea, player, Metal.IRON, -6, 0), silver = PrismTests.Inside.standing(sea, player, Metal.SILVER, 0, 0), nickel = PrismTests.Inside.standing(sea, player, Metal.NICKEL, 6, 0), uranium = PrismTests.Inside.standing(sea, player, Metal.URANIUM, 0, -8), copper = PrismTests.Inside.hanging(sea, player, Metal.COPPER, -10, 6);
            Prism[] all = new Prism[5];
            BlockPos[] places = {iron, silver, nickel, uranium, copper};
            for (int i = 0; i < 5; i++) {
                PrismTests.Inside.wake(sea, places[i], true);
                all[i] = Prism.at(sea.level, places[i].relative(io.github.ashrielv.thebrine.pet.Mount.of(sea.level.getBlockState(places[i])).top(), 2));
                helper.assertTrue(all[i] == PrismTests.Inside.chamber(sea, places[i]) && !all[i].isReady(), "no prism, or already ready: " + i);
            }
            // Some water in front of the copper one, in a trough.
            BlockPos water = copper.east(6);
            for (Direction side : Direction.values()) if (side != Direction.WEST) sea.level.setBlockAndUpdate(water.relative(side), Blocks.GLASS.defaultBlockState());
            sea.level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            sea.level.setBlockAndUpdate(water.west(), Blocks.AIR.defaultBlockState());
            all[0].setHeldBack(true);
            java.util.function.IntSupplier charge = () -> {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                PrismTests.Inside.pylon(sea, iron).power().save(tag, sea.level.registryAccess());
                return tag.getInt("Charge");
            };
            Plan plan = new Plan();
            plan.then(PrismTests.Inside.UP + 85, () -> {
                PrismTests.Inside.fuel(sea, iron, "iron");
                helper.assertTrue(all[0].isReady() && all[1].isReady() && all[1].isFullyCharged() && !all[3].isFullyCharged(), "ready: " + all[0].isReady() + all[1].isReady() + all[3].isFullyCharged());
                helper.assertTrue(all[1].fire(15) && all[2].fire(7, Direction.NORTH, Direction.UP) && all[4].fire(15), "nobody there");
            });
            plan.then(5, () -> {
                helper.assertTrue(!all[1].isReady() && all[1].reloading() > 60, "does not reload: " + all[1].reloading());
                helper.assertTrue(all[2].strength() == 7 && all[2].sides().equals(java.util.Set.of(Direction.NORTH)), "wrong side: " + all[2].strength() + " " + all[2].sides());
                all[1].fire(0);
                all[2].release();
            });
            plan.then(60, () -> {
                DevTest.LOG.info("PRISM api: charge {}, copper {} of {}, silver again in {}", charge.getAsInt(), all[4].fetched(), all[4].fetchedCapacity(), all[1].reloading());
                helper.assertTrue(all[2].strength() == 0 && all[2].sides().isEmpty(), "still on");
                helper.assertTrue(charge.getAsInt() == 0, "builds up " + charge.getAsInt());
                all[0].setHeldBack(false);
            });
            plan.then(60, () -> {
                DevTest.LOG.info("PRISM api: charge {}, copper {}", charge.getAsInt(), all[4].fetched());
                helper.assertTrue(charge.getAsInt() > 30 && all[1].isReady() && all[1].strength() == 0, "charge " + charge.getAsInt() + ", silver in " + all[1].reloading());
                helper.assertTrue(all[4].fetched().is(net.minecraft.world.level.material.Fluids.WATER) && all[4].fetched().getAmount() == 1000, "has fetched " + all[4].fetched());
            });
            plan.then(60, () -> helper.assertTrue(all[3].isReady() && all[3].isFullyCharged(), "uranium does not get ready"));
            sea.run(500, plan::run);
        }

        static void tunes(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 60, 12);
            ServerPlayer player = sea.player(0, YARD, 8);
            BlockPos glass = CreateTests.Inside.at(sea, -4, 0), pos = PrismTests.Inside.standing(sea, player, Metal.ZINC, 2, 0);
            sea.level.setBlockAndUpdate(glass, Content.FOOLGLASS.get().defaultBlockState());
            Tunable arc = Tunable.at(sea.level, glass, TheBrine.id("foolglass_arc"));
            arc.set(15);
            helper.assertTrue(arc.signal() == 0 && arc.value() == 0 && arc.setting() == 15 && arc.canSet() && arc.most() == 80, "without a signal: " + arc.value());
            for (int signal = 1; signal <= 15; signal++) {
                arc.force(signal);
                helper.assertTrue(arc.value() == signal && arc.isForced(), signal + " makes " + arc.value());
            }
            arc.release();
            io.github.ashrielv.thebrine.api.ArcGlass jar = io.github.ashrielv.thebrine.api.ArcGlass.at(sea.level, glass);
            jar.setArc(42.5);
            helper.assertTrue(jar.arc() == 42.5, "is " + jar.arc());
            jar.releaseArc();
            helper.assertTrue(jar.arc() == 0, "still " + jar.arc());
            helper.assertTrue(io.github.ashrielv.thebrine.api.SpeedGlass.at(sea.level, glass) == null, "has a velocity");
            sea.level.setBlockAndUpdate(glass.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            helper.assertTrue(arc.value() == 15, "with a real one: " + arc.value());
            // One with a soul sparkling on top of that gets its signal through the lower one.
            sea.level.setBlockAndUpdate(glass.above(), Content.FOOLGLASS.get().defaultBlockState().setValue(io.github.ashrielv.thebrine.deck.Foolglass.SOUL, true));
            Tunable velocity = Tunable.at(sea.level, glass.above(), TheBrine.id("foolglass_velocity"));
            velocity.set(300);
            helper.assertTrue(velocity.value() == 300 && velocity.most() == 400 && Tunable.at(sea.level, glass.above()).size() == 1, "velocity " + velocity.value());
            velocity.force(5);
            helper.assertTrue(velocity.value() == 100, "a third is " + velocity.value());
            velocity.release();
            io.github.ashrielv.thebrine.api.SpeedGlass blue = io.github.ashrielv.thebrine.api.SpeedGlass.at(sea.level, glass.above());
            blue.setVelocity(62.5);
            helper.assertTrue(blue.velocity() == 62.5 && io.github.ashrielv.thebrine.api.ArcGlass.at(sea.level, glass.above()) == null, "is " + blue.velocity());
            blue.releaseVelocity();
            net.minecraft.nbt.CompoundTag saved = sea.level.getBlockEntity(glass.above()).saveWithoutMetadata(sea.level.registryAccess());
            velocity.set(0);
            sea.level.getBlockEntity(glass.above()).loadWithComponents(saved, sea.level.registryAccess());
            helper.assertTrue(velocity.value() == 300, "loaded " + velocity.value());
            sea.run(200, tick -> {
                if (tick < 20) return false;
                Tunable distance = Tunable.at(sea.level, pos, TheBrine.id("prism_distance"));
                distance.set(10);
                distance.force(6);
                helper.assertTrue(distance.setting() == 10 && distance.value() == 4, "distance " + distance.value());
                distance.force(15);
                helper.assertTrue(distance.value() == 10 && Tunable.at(sea.level, pos, TheBrine.id("pylon_signal")).signal() == 15, "distance " + distance.value());
                helper.assertTrue(Tunable.at(sea.level, pos.above()).size() == 1 && Tunable.at(sea.level, pos.below()).isEmpty(), "others: " + Tunable.at(sea.level, pos.above()));
                return true;
            });
        }
    }
}

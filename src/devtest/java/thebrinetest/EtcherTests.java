package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.PatternMenu;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** What invar blazes make up in a prism. */
@GameTestHolder("the_brine_prism")
@PrefixGameTestTemplate(false)
public final class EtcherTests {
    private EtcherTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarCrafts(GameTestHelper helper) {
        Inside.crafts(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarWantsToBeAsked(GameTestHelper helper) {
        Inside.refuses(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarReadsLists(GameTestHelper helper) {
        Inside.lists(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarReplacesMachines(GameTestHelper helper) {
        Inside.machines(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarDrinks(GameTestHelper helper) {
        Inside.drinks(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarFills(GameTestHelper helper) {
        Inside.fills(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarHasRoomForAll(GameTestHelper helper) {
        Inside.slots(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void invarTakesFromBelts(GameTestHelper helper) {
        Inside.belts(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarKnowsAllFillings(GameTestHelper helper) {
        Inside.spouts(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900, batch = "ships")
    public static void invarCraftsAboard(GameTestHelper helper) {
        Inside.aboard(helper);
    }

    @GameTest(template = "pad", timeoutTicks = 900)
    public static void invarRemembers(GameTestHelper helper) {
        Inside.remembers(helper);
    }

    /** Refers to other mods, so it must not be loaded before a test needs it. */
    static final class Inside {
        private Inside() {
        }

        static Etcher etcher(Sea sea, BlockPos pylon) {
            return (Etcher) PrismTests.Inside.pylon(sea, pylon).power();
        }

        static PrismEntity chamber(Sea sea, BlockPos pylon) {
            return PrismTests.Inside.chamber(sea, pylon);
        }

        static ItemStack item(String name) {
            return new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name)).orElseThrow());
        }

        static IItemHandler port(Sea sea, BlockPos pylon) {
            return sea.level.getCapability(Capabilities.ItemHandler.BLOCK, chamber(sea, pylon).getBlockPos(), Direction.NORTH);
        }

        /** How many of these get in there from outside, stack by stack, the way funnels do it. */
        static int offer(Sea sea, BlockPos pylon, ItemStack item, int count) {
            IItemHandler port = port(sea, pylon);
            int in = 0;
            while (in < count) {
                int some = Math.min(count - in, item.getMaxStackSize()), left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(port, item.copyWithCount(some), false).getCount();
                in += some - left;
                if (left > 0) break;
            }
            return in;
        }

        static int inside(Sea sea, BlockPos pylon, ItemStack item) {
            return chamber(sea, pylon).store().count(one -> one.is(item.getItem()));
        }

        /** How many of these are in this inventory. */
        static int made(Sea sea, BlockPos pos, ItemStack item) {
            IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.WEST);
            int made = 0;
            for (int slot = 0; slot < items.getSlots(); slot++) if (items.getStackInSlot(slot).is(item.getItem())) made += items.getStackInSlot(slot).getCount();
            return made;
        }

        static String notes(Sea sea, BlockPos pylon) {
            return etcher(sea, pylon).notes().stream().map(Component::getString).collect(Collectors.joining(" / "));
        }

        static BlockPos chest(Sea sea, BlockPos pylon, int away) {
            BlockPos pos = pylon.east(2 + away);
            sea.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            return pos;
        }

        static ItemStack list(ItemStack filter, ItemStack... items) {
            var slots = ((ListFilterItem) filter.getItem()).getFilterItemHandler(filter);
            for (int i = 0; i < items.length; i++) slots.setStackInSlot(i, items[i]);
            filter.set(com.simibubi.create.AllDataComponents.FILTER_ITEMS, com.simibubi.create.foundation.item.ItemHelper.containerContentsFromHandler(slots));
            return filter;
        }

        static void crafts(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 33, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos chest = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -18), depot = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -6),
                    belt = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 6), vault = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 18);
            BlockPos box = chest(sea, chest, 7), table = depot.east(5), start = belt.east(4), end = belt.east(7), store = vault.east(4);
            sea.level.setBlockAndUpdate(table, AllBlocks.DEPOT.getDefaultState());
            for (BlockPos shaft : List.of(start, end)) sea.level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
            BeltConnectorItem.createBelts(sea.level, start, end);
            sea.level.setBlockAndUpdate(store, AllBlocks.ITEM_VAULT.getDefaultState());
            ItemStack iron = new ItemStack(Items.IRON_INGOT), planks = new ItemStack(Items.OAK_PLANKS), birch = new ItemStack(Items.BIRCH_PLANKS), milk = new ItemStack(Items.MILK_BUCKET);
            helper.assertTrue(offer(sea, chest, iron, 1) == 0, "takes something before anybody has asked for anything");
            etcher(sea, chest).setFilter(new ItemStack(Items.IRON_BLOCK));
            etcher(sea, depot).setFilter(new ItemStack(Items.STICK));
            etcher(sea, belt).setFilter(new ItemStack(Items.TNT));
            choose(sea, vault, new ItemStack(Items.CAKE), "minecraft:cake");
            helper.assertTrue(offer(sea, depot, planks, 1) == 0, "takes something before anybody has chosen a recipe");
            etcher(sea, depot).choose(new ItemStack(Items.STICK), ResourceLocation.withDefaultNamespace("stick"));
            int[] in = {offer(sea, chest, iron, 1000), offer(sea, depot, planks, 100), offer(sea, depot, birch, 100), offer(sea, belt, new ItemStack(Items.GUNPOWDER), 1000), offer(sea, belt, new ItemStack(Items.SAND), 200),
                    offer(sea, belt, new ItemStack(Items.RED_SAND), 200), offer(sea, vault, milk, 5), offer(sea, vault, new ItemStack(Items.SUGAR), 200), offer(sea, vault, new ItemStack(Items.EGG), 200), offer(sea, vault, new ItemStack(Items.WHEAT), 300)};
            DevTest.LOG.info("PRISM etcher takes {}", in);
            helper.assertTrue(in[0] == 576 && in[1] == 100 && in[2] == 28 && in[3] == 320 && in[4] == 200 && in[5] == 56, "takes too much or too little: " + java.util.Arrays.toString(in));
            helper.assertTrue(in[6] == 3 && in[7] == 128 && in[8] == 16 && in[9] == 192, "takes too much or too little for the cake: " + java.util.Arrays.toString(in));
            helper.assertTrue(offer(sea, chest, new ItemStack(Items.DIAMOND), 1) == 0 && port(sea, chest).extractItem(0, 64, false).isEmpty(), "takes anything, or gives it back");
            for (BlockPos one : List.of(chest, depot, belt, vault)) PrismTests.Inside.wake(sea, one, true);
            Plan plan = new Plan();
            plan.then(UP, () -> {
                PrismTests.Inside.isUp(sea, chest, depot, belt, vault);
                DevTest.LOG.info("PRISM etcher says {} | {} | {} | {}", notes(sea, chest), notes(sea, depot), notes(sea, belt), notes(sea, vault));
                for (BlockPos one : List.of(chest, depot, belt, vault)) PrismTests.Inside.trigger(sea, one, true);
            });
            plan.then(Etcher.DONE - 4, () -> helper.assertTrue(made(sea, box, new ItemStack(Items.IRON_BLOCK)) == 0 && inside(sea, chest, iron) == 576, "it is done too early"));
            plan.then(20, () -> {
                int[] out = {made(sea, box, new ItemStack(Items.IRON_BLOCK)), made(sea, table, new ItemStack(Items.STICK)), made(sea, store, new ItemStack(Items.CAKE)), made(sea, store, new ItemStack(Items.BUCKET))};
                int tnt = 0;
                for (int i = 0; i < 4; i++) tnt += made(sea, start.east(i), new ItemStack(Items.TNT));
                int wood = inside(sea, depot, planks) + inside(sea, depot, birch);
                DevTest.LOG.info("PRISM etcher has made {} and {} tnt, {} wood left, {}", out, tnt, wood, chamber(sea, vault).store().all());
                helper.assertTrue(out[0] == 64 && chamber(sea, chest).store().isEmpty(), "blocks of iron: " + out[0]);
                helper.assertTrue(out[1] == 64 && wood == 96, "sticks: " + out[1] + " and " + wood + " wood left");
                helper.assertTrue(tnt == 64 && chamber(sea, belt).store().isEmpty(), "tnt: " + tnt);
                helper.assertTrue(out[2] == 1 && out[3] == 3 && inside(sea, vault, milk) == 0 && inside(sea, vault, new ItemStack(Items.EGG)) == 15, "cakes: " + out[2] + ", buckets: " + out[3]);
            });
            // The signal is still there, but the depot is full.
            plan.then(100, () -> {
                helper.assertTrue(made(sea, table, new ItemStack(Items.STICK)) == 64 && inside(sea, depot, planks) + inside(sea, depot, birch) == 96, "does not mind that there is no room");
                helper.assertTrue(offer(sea, vault, milk, 5) == 3, "takes no milk for another cake");
            });
            plan.then(80, () -> {
                helper.assertTrue(made(sea, store, new ItemStack(Items.CAKE)) == 2 && made(sea, store, new ItemStack(Items.BUCKET)) == 6, "does not go on with a steady signal");
                ((com.simibubi.create.content.logistics.depot.DepotBlockEntity) sea.level.getBlockEntity(table)).setHeldItem(ItemStack.EMPTY);
            });
            plan.then(80, () -> helper.assertTrue(made(sea, table, new ItemStack(Items.STICK)) == 64 && inside(sea, depot, planks) + inside(sea, depot, birch) == 64, "does not go on once there is room again"));
            sea.run(890, plan::run);
        }

        /** Nothing is ready without a recipe that fits what is in there, and somebody else's block is in the way. */
        static void refuses(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 34, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -12), other = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 12), box = chest(sea, pos, 4), far = chest(sea, other, 8);
            ItemStack iron = new ItemStack(Items.IRON_INGOT), gold = new ItemStack(Items.GOLD_INGOT);
            PrismTests.Inside.wake(sea, pos, true);
            PrismTests.Inside.wake(sea, other, true);
            etcher(sea, other).setFilter(new ItemStack(Items.IRON_BLOCK));
            offer(sea, other, iron, 9);
            PatternMenu[] window = new PatternMenu[1];
            Plan plan = new Plan();
            plan.then(UP, () -> {
                DevTest.LOG.info("PRISM etcher without anything says {}, the other one {}", notes(sea, pos), notes(sea, other));
                helper.assertTrue(!PrismTests.Inside.pylon(sea, pos).ascent().isThere() && !etcher(sea, pos).isReady(), "it flies up although nobody has said what for");
                PrismTests.Inside.isUp(sea, other);
                etcher(sea, pos).setFilter(new ItemStack(Items.BEDROCK));
            });
            plan.then(12, () -> {
                DevTest.LOG.info("PRISM etcher with bedrock says {}", notes(sea, pos));
                helper.assertTrue(etcher(sea, pos).options(new ItemStack(Items.BEDROCK)).isEmpty() && !etcher(sea, pos).isReady(), "knows how to make bedrock");
                // Now with the window.
                sea.put(player, -10, YARD, -10);
                etcher(sea, pos).open(player);
                window[0] = (PatternMenu) player.containerMenu;
                window[0].setCarried(new ItemStack(Items.STICK, 5));
                window[0].clicked(0, 0, ClickType.PICKUP, player);
                helper.assertTrue(etcher(sea, pos).filter().is(Items.STICK) && etcher(sea, pos).filter().getCount() == 1 && window[0].getCarried().getCount() == 5, "the slot is no picture");
                window[0].setCarried(ItemStack.EMPTY);
                window[0].clicked(0, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(etcher(sea, pos).filter().isEmpty() && window[0].getCarried().isEmpty() && !player.getInventory().contains(new ItemStack(Items.STICK)), "the picture is worth something");
                new PatternMenu.Choice(window[0].containerId, new ItemStack(Items.STICK), Optional.empty()).handle(player);
            });
            plan.then(12, () -> {
                DevTest.LOG.info("PRISM etcher with sticks says {}, knows {}", notes(sea, pos), etcher(sea, pos).options(new ItemStack(Items.STICK)).stream().map(Etcher.Option::id).toList());
                helper.assertTrue(!etcher(sea, pos).isReady() && etcher(sea, pos).choice(new ItemStack(Items.STICK)) == null, "chooses by itself");
                new PatternMenu.Choice(window[0].containerId, new ItemStack(Items.STICK), Optional.of(ResourceLocation.withDefaultNamespace("iron_block"))).handle(player);
                helper.assertTrue(etcher(sea, pos).choice(new ItemStack(Items.STICK)) == null, "takes a recipe for something else");
                new PatternMenu.Choice(window[0].containerId, new ItemStack(Items.STICK), Optional.of(ResourceLocation.withDefaultNamespace("stick_from_bamboo_item"))).handle(player);
                helper.assertTrue(offer(sea, pos, new ItemStack(Items.BAMBOO), 200) == 128 && offer(sea, pos, new ItemStack(Items.OAK_PLANKS), 1) == 0, "does not listen to the window");
                etcher(sea, pos).setFilter(new ItemStack(Items.GOLD_BLOCK));
                helper.assertTrue(offer(sea, pos, gold, 9) == 0, "takes gold although there is bamboo in it");
            });
            plan.then(12, () -> {
                DevTest.LOG.info("PRISM etcher with bamboo for gold says {}", notes(sea, pos));
                helper.assertTrue(!etcher(sea, pos).isReady(), "does not mind the bamboo");
                PrismTests.Inside.trigger(sea, pos, true);
                PrismTests.Inside.trigger(sea, other, true);
            });
            plan.then(80, () -> {
                helper.assertTrue(inside(sea, pos, new ItemStack(Items.BAMBOO)) == 128 && made(sea, box, new ItemStack(Items.STICK)) == 0, "makes something out of it");
                helper.assertTrue(made(sea, far, new ItemStack(Items.IRON_BLOCK)) == 0 && inside(sea, other, iron) == 9, "reaches too far");
                PrismTests.Inside.trigger(sea, pos, false);
                PrismTests.Inside.trigger(sea, other, false);
                // The old one again, and it goes on. For the other one there is an inventory now, but behind glass.
                etcher(sea, pos).setFilter(new ItemStack(Items.STICK));
                chest(sea, other, 6);
                sea.level.setBlockAndUpdate(other.east(5), Blocks.GLASS.defaultBlockState());
            });
            plan.then(UP, () -> {
                DevTest.LOG.info("PRISM etcher behind glass says {}, the other one {}", notes(sea, other), notes(sea, pos));
                PrismTests.Inside.isUp(sea, pos);
                PrismTests.Inside.trigger(sea, pos, true);
                PrismTests.Inside.trigger(sea, other, true);
            });
            plan.then(4, () -> PrismTests.Inside.trigger(sea, pos, false));
            plan.then(Etcher.END + 4, () -> {
                helper.assertTrue(made(sea, box, new ItemStack(Items.STICK)) == 64 && inside(sea, pos, new ItemStack(Items.BAMBOO)) == 0, "a short signal is not enough: " + made(sea, box, new ItemStack(Items.STICK)));
                helper.assertTrue(made(sea, other.east(8), new ItemStack(Items.IRON_BLOCK)) == 0 && inside(sea, other, iron) == 9, "goes through glass");
                sea.level.setBlockAndUpdate(other.east(5), Blocks.AIR.defaultBlockState());
            });
            // In the middle of it somebody takes the chest away: nothing is lost.
            plan.then(Etcher.THERE + 12, () -> sea.level.destroyBlock(other.east(8), false));
            plan.then(Etcher.DONE, () -> {
                helper.assertTrue(inside(sea, other, iron) == 9, "loses its iron with the chest: " + inside(sea, other, iron));
                sea.put(player, -20, YARD, 0);
                offer(sea, pos, new ItemStack(Items.BAMBOO), 100);
                sea.level.destroyBlock(chamber(sea, pos).getBlockPos(), true);
            });
            plan.then(4, () -> {
                int bamboo = sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).stream().filter(one -> one.getItem().is(Items.BAMBOO)).mapToInt(one -> one.getItem().getCount()).sum();
                helper.assertTrue(bamboo == 100, "falls out of it: " + bamboo);
            });
            sea.run(890, plan::run);
        }

        static void lists(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 35, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos pos = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -12), empty = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 12), box = chest(sea, pos, 4), other = chest(sea, empty, 4);
            ItemStack iron = new ItemStack(Items.IRON_INGOT), gold = new ItemStack(Items.GOLD_INGOT), filter = AllItems.FILTER.asStack();
            etcher(sea, pos).setFilter(list(AllItems.FILTER.asStack(), new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.GOLD_BLOCK), new ItemStack(Items.BUCKET), AllItems.ATTRIBUTE_FILTER.asStack()));
            etcher(sea, empty).setFilter(filter);
            DevTest.LOG.info("PRISM etcher reads {}, and {} out of an empty one with {}", etcher(sea, pos).targets(), etcher(sea, empty).targets(), etcher(sea, empty).options(filter));
            helper.assertTrue(etcher(sea, pos).targets().size() == 4 && etcher(sea, empty).targets().size() == 1 && etcher(sea, empty).targets().getFirst().is(AllItems.FILTER.get()), "misreads the lists");
            // Nine and three of them.
            int[] in = {offer(sea, pos, iron, 2000), offer(sea, pos, gold, 1000)};
            helper.assertTrue(in[0] == 64 * 12 && in[1] == 576, "takes too much or too little: " + java.util.Arrays.toString(in));
            // The same as a package that has to fit as a whole.
            chamber(sea, empty).store();
            BlockPos packager = PrismPowerTests.Inside.port(sea, empty, 1);
            sea.level.setBlockAndUpdate(packager, AllBlocks.PACKAGER.getDefaultState().setValue(BlockStateProperties.FACING, Direction.getNearest(net.minecraft.world.phys.Vec3.atLowerCornerOf(packager.subtract(chamber(sea, empty).getBlockPos())))));
            ItemStack wool = new ItemStack(Items.WHITE_WOOL), nugget = new ItemStack(Items.IRON_NUGGET);
            ItemStack[] boxes = {PackageItem.containing(List.of(wool.copyWithCount(8), nugget.copyWithCount(16))), PackageItem.containing(List.of(wool.copyWithCount(8), gold.copyWithCount(1))), PackageItem.containing(List.of(wool.copyWithCount(60)))};
            List<Integer> left = new ArrayList<>();
            PrismTests.Inside.wake(sea, pos, true);
            PrismTests.Inside.wake(sea, empty, true);
            Plan plan = new Plan();
            for (ItemStack one : boxes) plan.then(30, () -> {
                IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, packager, null);
                left.add(items.insertItem(0, one, false).getCount());
            });
            plan.then(UP - 60, () -> {
                DevTest.LOG.info("PRISM etcher leaves packages {}, has {} for {}", left, chamber(sea, empty).store().all(), notes(sea, empty));
                helper.assertTrue(left.equals(List.of(0, 1, 1)) && inside(sea, empty, wool) == 8 && inside(sea, empty, nugget) == 16, "takes parts of packages, or none: " + left);
                PrismTests.Inside.isUp(sea, pos, empty);
                DevTest.LOG.info("PRISM etcher with a list says {}", notes(sea, pos));
                PrismTests.Inside.trigger(sea, pos, true);
                PrismTests.Inside.trigger(sea, empty, true);
            });
            plan.then(4, () -> PrismTests.Inside.trigger(sea, pos, false));
            plan.then(Etcher.END * 4, () -> {
                int[] out = {made(sea, box, new ItemStack(Items.IRON_BLOCK)), made(sea, box, new ItemStack(Items.GOLD_BLOCK)), made(sea, box, new ItemStack(Items.BUCKET)), made(sea, other, filter)};
                DevTest.LOG.info("PRISM etcher makes {} with a list, {} left", out, chamber(sea, pos).store().all());
                helper.assertTrue(out[1] == 64 && out[0] * 9 + out[2] * 3 + inside(sea, pos, iron) == 768 && out[0] == 64 && out[2] == 64, "makes something else: " + java.util.Arrays.toString(out));
                helper.assertTrue(out[3] > 0 && inside(sea, empty, wool) == 0, "makes no filters");
                // It remembers everything.
                CompoundTag saved = sea.level.getBlockEntity(pos).saveWithoutMetadata(sea.level.registryAccess());
                sea.level.getBlockEntity(pos).loadWithComponents(saved, sea.level.registryAccess());
                helper.assertTrue(etcher(sea, pos).targets().size() == 4, "forgets its list");
            });
            sea.run(890, plan::run);
        }

        static int choose(Sea sea, BlockPos pylon, ItemStack target, String recipe) {
            etcher(sea, pylon).setFilter(target);
            List<Etcher.Option> options = etcher(sea, pylon).options(target);
            DevTest.LOG.info("PRISM etcher can make {} with {}", target, options.stream().map(option -> option.id() + (option.fueled() ? "*" : "")).toList());
            etcher(sea, pylon).choose(target, ResourceLocation.parse(recipe));
            sea.helper.assertTrue(etcher(sea, pylon).choice(target) != null && etcher(sea, pylon).choice(target).id().equals(ResourceLocation.parse(recipe)), "cannot make it with " + recipe);
            return options.size();
        }

        static void machines(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 36, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            ItemStack mechanism = item("create:precision_mechanism"), wheel = item("create:crushing_wheel"), casing = item("create:andesite_casing"), sheet = item("create:iron_sheet"), cog = item("create:cogwheel");
            List<BlockPos> pylons = new ArrayList<>(), boxes = new ArrayList<>();
            for (int z = -20; z <= 20; z += 10) {
                pylons.add(PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, z));
                boxes.add(chest(sea, pylons.getLast(), 4));
            }
            choose(sea, pylons.get(0), mechanism, "create:sequenced_assembly/precision_mechanism");
            choose(sea, pylons.get(1), wheel, "create:mechanical_crafting/crushing_wheel");
            choose(sea, pylons.get(2), casing, "create:item_application/andesite_casing_from_log");
            choose(sea, pylons.get(3), sheet, "create:pressing/iron_ingot");
            choose(sea, pylons.get(4), cog, "create:deploying/cogwheel");
            ItemStack alloy = item("create:andesite_alloy"), log = new ItemStack(Items.STRIPPED_OAK_LOG), iron = new ItemStack(Items.IRON_INGOT), plate = item("create:golden_sheet"), large = item("create:large_cogwheel"), nugget = new ItemStack(Items.IRON_NUGGET);
            int[] in = {offer(sea, pylons.get(0), plate, 100), offer(sea, pylons.get(0), cog, 400), offer(sea, pylons.get(0), large, 400), offer(sea, pylons.get(0), nugget, 400), offer(sea, pylons.get(1), alloy, 32), offer(sea, pylons.get(1), new ItemStack(Items.OAK_PLANKS), 8),
                    offer(sea, pylons.get(1), new ItemStack(Items.STONE), 2), offer(sea, pylons.get(2), log, 70), offer(sea, pylons.get(2), alloy, 70), offer(sea, pylons.get(3), iron, 70), offer(sea, pylons.get(4), item("create:shaft"), 10), offer(sea, pylons.get(4), new ItemStack(Items.OAK_PLANKS), 10)};
            DevTest.LOG.info("PRISM etcher takes {} for machines, says {}", in, notes(sea, pylons.get(0)));
            helper.assertTrue(java.util.Arrays.equals(in, new int[]{64, 320, 320, 320, 32, 8, 2, 64, 64, 64, 10, 10}), "takes too much or too little: " + java.util.Arrays.toString(in));
            for (BlockPos pos : pylons) PrismTests.Inside.wake(sea, pos, true);
            Plan plan = new Plan();
            plan.then(30, () -> {
                helper.assertTrue(pylons.stream().noneMatch(pos -> etcher(sea, pos).isReady()), "ready without molten invar");
                DevTest.LOG.info("PRISM etcher without fuel says {}", notes(sea, pylons.get(3)));
                for (BlockPos pos : pylons) PrismTests.Inside.fuel(sea, pos, "invar");
            });
            plan.then(UP + 12, () -> {
                PrismTests.Inside.isUp(sea, pylons.toArray(BlockPos[]::new));
                for (BlockPos pos : pylons) PrismTests.Inside.trigger(sea, pos, true);
            });
            plan.then(Etcher.END + 6, () -> {
                IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, boxes.getFirst(), null);
                List<ItemStack> all = new ArrayList<>();
                for (int slot = 0; slot < items.getSlots(); slot++) if (!items.getStackInSlot(slot).isEmpty()) all.add(items.getStackInSlot(slot));
                int sum = all.stream().filter(one -> !one.is(Items.GOLD_NUGGET)).mapToInt(ItemStack::getCount).sum(), good = made(sea, boxes.getFirst(), mechanism);
                int[] out = {made(sea, boxes.get(1), wheel), made(sea, boxes.get(2), casing), made(sea, boxes.get(3), sheet), made(sea, boxes.get(4), cog)};
                DevTest.LOG.info("PRISM etcher has made {} mechanisms out of 64, all of it {}, and {}", good, all, out);
                helper.assertTrue(good >= 35 && good < 64 && sum <= 64 && chamber(sea, pylons.getFirst()).store().isEmpty(), "mechanisms: " + good);
                helper.assertTrue(java.util.Arrays.equals(out, new int[]{4, 64, 64, 10}), "made: " + java.util.Arrays.toString(out));
            });
            sea.run(890, plan::run);
        }

        /** The prism is on a ship that hangs askew, and the chest is on the ground. */
        static void aboard(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 38, 28);
            ServerPlayer player = sea.player(-20, YARD, 10);
            BlockPos base = CreateTests.Inside.at(sea, -10, 0).above(5), box = base.offset(8, 0, 0);
            PrismPowerTests.Inside.hull(sea, player, Metal.INVAR, base);
            sea.level.setBlockAndUpdate(base, Blocks.REDSTONE_BLOCK.defaultBlockState());
            // The ship sinks a little while it waits, so there is something behind the nozzle further down as well.
            for (int y = -4; y <= 1; y++) sea.level.setBlockAndUpdate(box.above(y), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
            BlockPos[] pylon = {null};
            dev.ryanhcode.sable.sublevel.ServerSubLevel[] ship = {null};
            Plan plan = new Plan();
            plan.then(5, () -> pylon[0] = PrismPowerTests.Inside.launch(sea, base));
            plan.then(5, () -> {
                ship[0] = PrismTests.Inside.ship(sea, pylon[0]);
                etcher(sea, pylon[0]).setFilter(new ItemStack(Items.IRON_BLOCK));
                helper.assertTrue(offer(sea, pylon[0], new ItemStack(Items.IRON_INGOT), 100) == 100, "takes no iron aboard");
            });
            plan.then(UP + 10, () -> {
                PrismTests.Inside.isUp(sea, pylon[0]);
                DevTest.LOG.info("PRISM etcher aboard says {}", notes(sea, pylon[0]));
                PrismTests.Inside.trigger(sea, pylon[0], true);
            });
            plan.then(Etcher.THERE, () -> {
                net.minecraft.world.phys.Vec3 at = etcher(sea, pylon[0]).spot(sea.level, 1);
                helper.assertTrue(!etcher(sea, pylon[0]).product().isEmpty() && Double.isFinite(at.x), "does nothing aboard: " + notes(sea, pylon[0]));
            });
            plan.then(Etcher.END, () -> {
                int made = java.util.stream.IntStream.rangeClosed(-4, 1).map(y -> made(sea, box.above(y), new ItemStack(Items.IRON_BLOCK))).sum(), left = inside(sea, pylon[0], new ItemStack(Items.IRON_INGOT));
                DevTest.LOG.info("PRISM etcher aboard has made {}, {} left", made, left);
                helper.assertTrue(made == 11 && left == 1, "makes %s, %s left".formatted(made, left));
            });
            sea.run(890, tick -> {
                if (ship[0] != null) PrismPowerTests.Inside.hold(ship[0]);
                return plan.run(tick);
            });
        }

        /** The game stops while it is at it, once before and once after it is done, and there is never anything twice. */
        static void remembers(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 39, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos early = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -8), late = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 8), first = chest(sea, early, 4), second = late.east(6);
            sea.level.setBlockAndUpdate(second, AllBlocks.DEPOT.getDefaultState());
            ItemStack iron = new ItemStack(Items.IRON_INGOT), nugget = new ItemStack(Items.IRON_NUGGET);
            choose(sea, early, new ItemStack(Items.IRON_BLOCK), "minecraft:iron_block");
            choose(sea, late, nugget, "minecraft:iron_nugget");
            helper.assertTrue(offer(sea, early, iron, 100) == 100 && offer(sea, late, iron, 100) == 64, "takes no iron");
            for (BlockPos one : List.of(early, late)) PrismTests.Inside.wake(sea, one, true);
            Plan plan = new Plan();
            plan.then(UP, () -> {
                PrismTests.Inside.isUp(sea, early, late);
                for (BlockPos one : List.of(early, late)) PrismTests.Inside.trigger(sea, one, true);
            });
            plan.then(4, () -> {
                for (BlockPos one : List.of(early, late)) PrismTests.Inside.trigger(sea, one, false);
            });
            plan.then(Etcher.THERE + 10, () -> again(sea, early));
            plan.then(Etcher.DONE, () -> {
                again(sea, late);
                int ingots = inside(sea, late, iron), nuggets = made(sea, second, nugget);
                DevTest.LOG.info("PRISM etcher remembers {} blocks and {} ingots, {} nuggets and {} ingots", made(sea, first, new ItemStack(Items.IRON_BLOCK)), inside(sea, early, iron), nuggets, ingots);
                helper.assertTrue(made(sea, first, new ItemStack(Items.IRON_BLOCK)) * 9 + inside(sea, early, iron) == 100, "iron has come or gone");
                helper.assertTrue(nuggets == 63 && ingots == 57, "nuggets have come or gone");
                helper.assertTrue(etcher(sea, late).choice(nugget) != null && etcher(sea, early).filter().is(Items.IRON_BLOCK), "forgets what to make");
            });
            sea.run(890, plan::run);
        }

        private static void again(Sea sea, BlockPos pylon) {
            for (BlockPos pos : List.of(pylon, chamber(sea, pylon).getBlockPos())) {
                CompoundTag saved = sea.level.getBlockEntity(pos).saveWithoutMetadata(sea.level.registryAccess());
                sea.level.getBlockEntity(pos).loadWithComponents(saved, sea.level.registryAccess());
            }
        }

        /** What spouts do: one recipe that somebody has written down, a bucket, and a potion. The last two are nowhere in the lists of the game. */
        static void fills(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 45, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos cake = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -14), bucket = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 0), potion = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 14);
            List<BlockPos> pylons = List.of(cake, bucket, potion);
            BlockPos[] boxes = {chest(sea, cake, 5), chest(sea, bucket, 5), chest(sea, potion, 5)};
            ItemStack blaze = item("create:blaze_cake"), base = item("create:blaze_cake_base"), lava = new ItemStack(Items.LAVA_BUCKET), empty = new ItemStack(Items.BUCKET), glass = new ItemStack(Items.GLASS_BOTTLE);
            ItemStack swift = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.SWIFTNESS), strong = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.STRENGTH);
            for (ItemStack target : List.of(blaze, lava, swift, strong, new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.BUCKET), new ItemStack(Items.DIAMOND_SWORD))) {
                etcher(sea, cake).setFilter(target);
                DevTest.LOG.info("PRISM etcher fills {}: {}", target, etcher(sea, cake).options(target).stream().map(option -> option.id() + " as " + option.picture() + (option.fueled() ? " with fuel" : "")).toList());
            }
            choose(sea, cake, blaze, "create:filling/blaze_cake");
            etcher(sea, bucket).setFilter(lava);
            etcher(sea, potion).setFilter(swift);
            for (BlockPos one : List.of(bucket, potion)) {
                List<Etcher.Option> options = etcher(sea, one).options(one == bucket ? lava : swift);
                helper.assertTrue(options.size() == 1 && options.getFirst().fueled(), "there should be one way: " + options.stream().map(Etcher.Option::id).toList());
                etcher(sea, one).choose(one == bucket ? lava : swift, options.getFirst().id());
            }
            int[] in = {offer(sea, cake, base, 100), offer(sea, bucket, empty, 20), offer(sea, potion, glass, 100)};
            DevTest.LOG.info("PRISM etcher takes {} to fill", in);
            helper.assertTrue(in[0] == 64 && in[1] == 16 && in[2] == 64, "takes too much or too little: " + java.util.Arrays.toString(in));
            for (BlockPos one : pylons) PrismTests.Inside.wake(sea, one, true);
            Plan plan = new Plan();
            plan.then(20, () -> {
                for (BlockPos one : pylons) PrismTests.Inside.fuel(sea, one, "invar");
                IFluidHandler[] ports = pylons.stream().map(one -> sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber(sea, one).getBlockPos(), Direction.SOUTH)).toArray(IFluidHandler[]::new);
                FluidStack drink = com.simibubi.create.content.fluids.potion.PotionFluidHandler.getFluidFromPotionItem(swift), wrong = com.simibubi.create.content.fluids.potion.PotionFluidHandler.getFluidFromPotionItem(strong);
                helper.assertTrue(ports[0].fill(new FluidStack(Fluids.LAVA, 2500), IFluidHandler.FluidAction.EXECUTE) == 2500, "takes no lava for a cake");
                helper.assertTrue(ports[1].fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0 && ports[1].fill(new FluidStack(Fluids.LAVA, 5000), IFluidHandler.FluidAction.EXECUTE) == 5000, "takes the wrong things for a bucket");
                helper.assertTrue(ports[2].fill(wrong.copyWithAmount(1000), IFluidHandler.FluidAction.EXECUTE) == 0 && ports[2].fill(drink.copyWithAmount(1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "takes the wrong things for a bottle");
            });
            plan.then(UP + 12, () -> {
                PrismTests.Inside.isUp(sea, cake, bucket, potion);
                DevTest.LOG.info("PRISM etcher fills and says {} | {} | {}", notes(sea, cake), notes(sea, bucket), notes(sea, potion));
                for (BlockPos one : pylons) PrismTests.Inside.trigger(sea, one, true);
            });
            plan.then(4, () -> {
                for (BlockPos one : pylons) PrismTests.Inside.trigger(sea, one, false);
            });
            plan.then(Etcher.END + 6, () -> {
                int[] out = {made(sea, boxes[0], blaze), made(sea, boxes[1], lava), made(sea, boxes[2], swift)};
                IItemHandler items = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, boxes[2], null);
                DevTest.LOG.info("PRISM etcher has filled {}, {} and {} empty ones left", out, inside(sea, bucket, empty), inside(sea, potion, glass));
                helper.assertTrue(out[0] == 10 && inside(sea, cake, base) == 54, "cakes: " + out[0]);
                helper.assertTrue(out[1] == 5 && inside(sea, bucket, empty) == 11, "buckets: " + out[1]);
                helper.assertTrue(out[2] == 4 && inside(sea, potion, glass) == 60 && ItemStack.isSameItemSameComponents(items.getStackInSlot(0), swift), "potions: " + out[2]);
            });
            sea.run(890, plan::run);
        }

        /** Everything that a spout does by a recipe, alone or as a step of an assembly line, whichever mod it is from: it can be chosen, and the chamber takes what it needs. */
        static void spouts(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 52, 28);
            BlockPos pylon = PrismTests.Inside.hanging(sea, sea.player(-20, YARD, 0), Metal.INVAR, -12, 0);
            PrismTests.Inside.wake(sea, pylon, true);
            Plan plan = new Plan();
            plan.then(20, () -> PrismTests.Inside.fuel(sea, pylon, "invar"));
            // It stays down there without ingredients, but the chamber already knows what to take.
            plan.then(5, () -> {
                java.util.Map<String, Integer> known = new java.util.TreeMap<>();
                List<String> wrong = new ArrayList<>();
                for (var holder : sea.level.getRecipeManager().getRecipes()) {
                    ItemStack product, item;
                    List<com.simibubi.create.content.fluids.transfer.FillingRecipe> pours = new ArrayList<>();
                    int loops = 1;
                    if (holder.value() instanceof com.simibubi.create.content.fluids.transfer.FillingRecipe filling) {
                        pours.add(filling);
                        product = filling.getRollableResults().getFirst().getStack();
                        item = filling.getIngredients().getFirst().hasNoItems() ? ItemStack.EMPTY : filling.getIngredients().getFirst().getItems()[0];
                    } else if (holder.value() instanceof com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe line) {
                        for (var step : line.getSequence()) if (step.getRecipe() instanceof com.simibubi.create.content.fluids.transfer.FillingRecipe filling) pours.add(filling);
                        if (pours.isEmpty()) continue;
                        loops = line.getLoops();
                        product = line.getResultItem(sea.level.registryAccess());
                        item = line.getIngredient().hasNoItems() ? ItemStack.EMPTY : line.getIngredient().getItems()[0];
                    } else continue;
                    Etcher etcher = etcher(sea, pylon);
                    etcher.setFilter(product.copyWithCount(1));
                    List<ResourceLocation> ways = etcher.options(product).stream().map(Etcher.Option::id).toList();
                    if (!ways.contains(holder.id())) {
                        wrong.add(holder.id() + " is not there, only " + ways);
                        continue;
                    }
                    etcher.choose(product, holder.id());
                    if (etcher.choice(product) == null || !etcher.choice(product).id().equals(holder.id())) wrong.add(holder.id() + " cannot be chosen");
                    if (item.isEmpty() || !net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(port(sea, pylon), item.copyWithCount(1), true).isEmpty()) wrong.add(holder.id() + " takes no " + item);
                    IFluidHandler tank = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber(sea, pylon).getBlockPos(), Direction.SOUTH);
                    for (var pour : pours) {
                        var fluid = pour.getRequiredFluid();
                        int amount = fluid.amount() * loops, in = fluid.getFluids().length == 0 ? -1 : tank.fill(fluid.getFluids()[0].copyWithAmount(amount), IFluidHandler.FluidAction.SIMULATE);
                        if (in != amount) wrong.add("%s takes %s of %s mB of its fluid".formatted(holder.id(), in, amount));
                    }
                    known.merge(holder.id().getNamespace() + (loops > 1 || !(holder.value() instanceof com.simibubi.create.content.fluids.transfer.FillingRecipe) ? " lines" : ""), 1, Integer::sum);
                }
                DevTest.LOG.info("PRISM etcher knows what spouts do: {}, wrong {}: {}", known, wrong.size(), wrong);
                helper.assertTrue(wrong.isEmpty() && known.getOrDefault("create", 0) >= 10, "does not know %s of them: %s".formatted(wrong.size(), wrong));
            });
            sea.run(890, plan::run);
        }

        /** More of everything than there is room for, through brass funnels. One is where the belt ends, and keeps whatever does not fit in at the front of it. The other one is beside a belt that goes on to a chest. */
        static void belts(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 55, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            ItemStack[] kinds = {new ItemStack(Items.IRON_NUGGET), item("create:large_cogwheel"), item("create:cogwheel"), item("create:golden_sheet")};
            BlockPos[] pylons = new BlockPos[2], starts = new BlockPos[2], motors = new BlockPos[2];
            Direction[] ways = {Direction.SOUTH, Direction.EAST};
            List<java.util.Deque<ItemStack>> loads = new ArrayList<>();
            BlockPos rest = null;
            for (int i = 0; i < 2; i++) {
                pylons[i] = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -8, 5, i * 20 - 10);
                choose(sea, pylons[i], item("create:precision_mechanism"), "create:sequenced_assembly/precision_mechanism");
                BlockPos port = chamber(sea, pylons[i]).getBlockPos().north(), end = i == 0 ? port.below() : port.below().east(4);
                starts[i] = i == 0 ? end.north(5) : port.below().west(3);
                Direction.Axis axis = ways[i].getClockWise().getAxis();
                for (BlockPos pos : List.of(starts[i], end)) sea.level.setBlockAndUpdate(pos, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, axis));
                BeltConnectorItem.createBelts(sea.level, starts[i], end);
                Direction side = Direction.get(Direction.AxisDirection.POSITIVE, axis);
                motors[i] = starts[i].relative(side, -1);
                sea.level.setBlockAndUpdate(motors[i], AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, side));
                sea.level.setBlockAndUpdate(port, AllBlocks.BRASS_BELT_FUNNEL.getDefaultState().setValue(com.simibubi.create.content.logistics.funnel.BeltFunnelBlock.HORIZONTAL_FACING, Direction.NORTH));
                if (i == 1) {
                    rest = end.above().east();
                    sea.level.setBlockAndUpdate(rest, Blocks.CHEST.defaultBlockState());
                    sea.level.setBlockAndUpdate(end.above(), AllBlocks.BRASS_BELT_FUNNEL.getDefaultState().setValue(com.simibubi.create.content.logistics.funnel.BeltFunnelBlock.HORIZONTAL_FACING, Direction.WEST));
                }
                java.util.Deque<ItemStack> load = new java.util.ArrayDeque<>();
                for (int j = 0; j < 14; j++) load.add(kinds[j % 2].copyWithCount(64));
                for (int j = 0; j < 9; j++) load.add(kinds[j < 7 ? 2 : 3].copyWithCount(64));
                loads.add(load);
            }
            BlockPos chest = rest;
            int[][] in = new int[2][4];
            sea.run(1450, tick -> {
                if (tick == 5 || tick == 15) for (int i = 0; i < 2; i++) {
                    var belt = com.simibubi.create.content.kinetics.belt.BeltHelper.getControllerBE(sea.level, starts[i]);
                    helper.assertTrue(belt != null && (tick == 5 || belt.getSpeed() != 0 && belt.getMovementFacing() == ways[i]), "the belt does not run the right way");
                    sea.level.getBlockEntity(motors[i], com.simibubi.create.AllBlockEntityTypes.MOTOR.get()).orElseThrow().getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(tick == 15 || belt.getMovementFacing() == ways[i] ? (int) Math.signum(belt.getSpeed()) * 128 : (int) Math.signum(belt.getSpeed()) * -16);
                }
                if (tick < 20) return false;
                for (int i = 0; i < 2; i++) {
                    var start = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(sea.level, starts[i], com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour.TYPE);
                    if (!loads.get(i).isEmpty() && start.handleInsertion(loads.get(i).peek().copy(), ways[i], false).isEmpty()) loads.get(i).poll();
                    for (int j = 0; j < 4; j++) in[i][j] = inside(sea, pylons[i], kinds[j]);
                }
                if (tick % 200 == 0) DevTest.LOG.info("PRISM etcher on belts after {}: at the end of one {}, beside one {}, still to come {} and {}", tick, in[0], in[1], loads.get(0).size(), loads.get(1).size());
                if (tick < 1200) return false;
                helper.assertTrue(java.util.Arrays.equals(in[1], new int[]{320, 320, 320, 64}), "beside a belt it only gets " + java.util.Arrays.toString(in[1]));
                helper.assertTrue(made(sea, chest, kinds[0]) == 128 && made(sea, chest, kinds[3]) == 64, "the rest does not move on");
                // This is up to the funnel, and good to know.
                helper.assertTrue(java.util.Arrays.equals(in[0], new int[]{320, 320, 0, 0}), "at the end of a belt it gets " + java.util.Arrays.toString(in[0]));
                return true;
            });
        }

        /** How large each slot is, with how many of what in it. */
        private static List<String> look(IItemHandler port) {
            List<String> slots = new ArrayList<>();
            for (int i = 0; i < port.getSlots(); i++) slots.add((port.getStackInSlot(i).isEmpty() ? "" : port.getStackInSlot(i).getItem() + " ") + port.getStackInSlot(i).getCount() + "/" + port.getSlotLimit(i));
            return slots;
        }

        /** What all slots together promise to somebody who asks one after the other. */
        private static int promised(IItemHandler port, ItemStack item) {
            int sum = 0;
            ItemStack full = item.copyWithCount(item.getMaxStackSize());
            for (int i = 0; i < port.getSlots(); i++) sum += full.getCount() - port.insertItem(i, full, true).getCount();
            return sum;
        }

        /** The recipe says how many slots there are, a stack for each place in the grid and for each round of an assembly line. Whatever is in there already, there is always a way in for the rest. */
        static void slots(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 53, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            List<BlockPos> pylons = new ArrayList<>();
            for (int z = -18; z <= 18; z += 12) pylons.add(PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, z));
            ItemStack cog = item("create:cogwheel"), plate = item("create:golden_sheet"), large = item("create:large_cogwheel"), nugget = new ItemStack(Items.IRON_NUGGET);

            // Somebody got stuck with exactly this: as many nuggets and large cogwheels as it takes, and nothing else.
            BlockPos line = pylons.get(0);
            choose(sea, line, item("create:precision_mechanism"), "create:sequenced_assembly/precision_mechanism");
            IItemHandler port = port(sea, line);
            helper.assertTrue(port.getSlots() == 16 && look(port).stream().allMatch("0/64"::equals), "slots for a mechanism: " + look(port));
            CompoundTag saved = chamber(sea, line).saveWithoutMetadata(sea.level.registryAccess());
            net.minecraft.nbt.ListTag stuck = new net.minecraft.nbt.ListTag();
            for (ItemStack one : List.of(nugget, large)) for (int i = 0; i < 5; i++) stuck.add(one.copyWithCount(64).save(sea.level.registryAccess()));
            saved.put("Items", stuck);
            chamber(sea, line).loadWithComponents(saved, sea.level.registryAccess());
            DevTest.LOG.info("PRISM etcher slots of the one that got stuck: {}", look(port));
            helper.assertTrue(port.getSlots() == 16 && promised(port, nugget) == 0 && promised(port, large) == 0 && promised(port, cog) == 320 && promised(port, plate) == 64, "promises the wrong things");
            // The rest comes out of a chest, through a hopper.
            BlockPos hopper = chamber(sea, line).getBlockPos().north();
            sea.level.setBlockAndUpdate(hopper.above(), Blocks.CHEST.defaultBlockState());
            IItemHandler box = sea.level.getCapability(Capabilities.ItemHandler.BLOCK, hopper.above(), Direction.UP);
            for (int i = 0; i < 6; i++) box.insertItem(i, (i < 5 ? cog : plate).copyWithCount(64), false);
            sea.level.setBlockAndUpdate(hopper, Blocks.HOPPER.defaultBlockState().setValue(BlockStateProperties.FACING_HOPPER, Direction.SOUTH));

            // Many kinds of planks, a few of each.
            BlockPos piston = pylons.get(1);
            choose(sea, piston, new ItemStack(Items.PISTON), "minecraft:piston");
            port = port(sea, piston);
            helper.assertTrue(port.getSlots() == 9 && look(port).stream().allMatch("0/64"::equals), "slots for a piston: " + look(port));
            int planks = 0;
            for (net.minecraft.world.item.Item one : List.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS, Items.JUNGLE_PLANKS, Items.ACACIA_PLANKS)) planks += offer(sea, piston, new ItemStack(one), 10);
            DevTest.LOG.info("PRISM etcher slots with all kinds of planks: {}", look(port));
            helper.assertTrue(planks == 50 && promised(port, new ItemStack(Items.OAK_PLANKS)) <= 142, "promises too much: " + promised(port, new ItemStack(Items.OAK_PLANKS)));
            planks += offer(sea, piston, new ItemStack(Items.CHERRY_PLANKS), 100) + offer(sea, piston, new ItemStack(Items.OAK_PLANKS), 100);
            int[] in = {planks, offer(sea, piston, new ItemStack(Items.COBBLESTONE), 1000), offer(sea, piston, new ItemStack(Items.IRON_INGOT), 1000), offer(sea, piston, new ItemStack(Items.REDSTONE), 1000)};
            helper.assertTrue(java.util.Arrays.equals(in, new int[]{192, 256, 64, 64}), "a piston takes " + java.util.Arrays.toString(in));

            // Milk does not stack, and eggs only a little.
            BlockPos cake = pylons.get(2);
            choose(sea, cake, new ItemStack(Items.CAKE), "minecraft:cake");
            port = port(sea, cake);
            DevTest.LOG.info("PRISM etcher slots for a cake: {}", look(port));
            in = new int[]{port.getSlots(), offer(sea, cake, new ItemStack(Items.WHEAT), 1000), offer(sea, cake, new ItemStack(Items.MILK_BUCKET), 10), offer(sea, cake, new ItemStack(Items.EGG), 100), offer(sea, cake, new ItemStack(Items.SUGAR), 1000)};
            helper.assertTrue(java.util.Arrays.equals(in, new int[]{9, 192, 3, 16, 128}), "a cake takes " + java.util.Arrays.toString(in));

            // Any planks will do for pistons, but slabs only take those of birch. So those have to make room for the others.
            BlockPos both = pylons.get(3);
            etcher(sea, both).setFilter(list(item("create:filter"), new ItemStack(Items.PISTON), new ItemStack(Items.BIRCH_SLAB)));
            for (ItemStack target : etcher(sea, both).targets()) etcher(sea, both).choose(target, ResourceLocation.withDefaultNamespace(target.is(Items.PISTON) ? "piston" : "birch_slab"));
            in = new int[]{port(sea, both).getSlots(), offer(sea, both, new ItemStack(Items.BIRCH_PLANKS), 192), offer(sea, both, new ItemStack(Items.OAK_PLANKS), 1000), offer(sea, both, new ItemStack(Items.BIRCH_PLANKS), 1000)};
            DevTest.LOG.info("PRISM etcher slots for two: {} {}", in, look(port(sea, both)));
            helper.assertTrue(java.util.Arrays.equals(in, new int[]{12, 192, 192, 0}), "two of them take " + java.util.Arrays.toString(in));

            sea.run(890, tick -> {
                if (sea.level.getBlockEntity(hopper) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity one) for (int i = 0; i < 7; i++) {
                    one.setCooldown(0);
                    net.minecraft.world.level.block.entity.HopperBlockEntity.pushItemsTick(sea.level, hopper, one.getBlockState(), one);
                }
                if (tick < 200) return false;
                List<String> full = look(port(sea, line));
                DevTest.LOG.info("PRISM etcher slots after the hopper: {}", full);
                helper.assertTrue(inside(sea, line, cog) == 320 && inside(sea, line, plate) == 64 && full.size() == 16 && full.stream().allMatch(slot -> slot.endsWith(" 64/64")), "still stuck: " + full);
                return true;
            });
        }

        static void drinks(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 37, 28);
            ServerPlayer player = sea.player(-20, YARD, 0);
            BlockPos tank = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, -14), pipe = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 0), sturdy = PrismTests.Inside.hanging(sea, player, Metal.INVAR, -12, 14);
            BlockPos[] boxes = {chest(sea, tank, 5), chest(sea, pipe, 5), chest(sea, sturdy, 5)};
            ItemStack dough = item("create:dough"), flour = item("create:wheat_flour"), sheet = item("create:sturdy_sheet"), dust = item("create:powdered_obsidian");
            choose(sea, tank, dough, "create:mixing/dough_by_mixing");
            choose(sea, pipe, dough, "create:mixing/dough_by_mixing");
            choose(sea, sturdy, sheet, "create:sequenced_assembly/sturdy_sheet");
            for (BlockPos one : List.of(tank, pipe)) helper.assertTrue(offer(sea, one, flour, 100) == 64, "takes too much or too little flour");
            helper.assertTrue(offer(sea, sturdy, dust, 100) == 64, "takes too much or too little obsidian");
            // Two tanks that are large, and one that is too far away.
            BlockPos near = tank.offset(2, 0, -3), hidden = sturdy.offset(1, 2, 2), far = pipe.offset(1, 0, -5);
            for (BlockPos one : List.of(near, near.above(), hidden, hidden.above(), far)) sea.level.setBlockAndUpdate(one, AllBlocks.FLUID_TANK.getDefaultState());
            IFluidHandler port = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, chamber(sea, pipe).getBlockPos(), Direction.SOUTH);
            for (BlockPos one : List.of(tank, pipe, sturdy)) PrismTests.Inside.wake(sea, one, true);
            int[] before = new int[2];
            Plan plan = new Plan();
            plan.then(20, () -> {
                sea.level.getCapability(Capabilities.FluidHandler.BLOCK, near, null).fill(new FluidStack(Fluids.WATER, 14000), IFluidHandler.FluidAction.EXECUTE);
                before[0] = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, hidden, null).fill(new FluidStack(Fluids.LAVA, 16000), IFluidHandler.FluidAction.EXECUTE);
                sea.level.getCapability(Capabilities.FluidHandler.BLOCK, far, null).fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(port.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "takes lava for dough");
                int in = port.fill(new FluidStack(Fluids.WATER, 100000), IFluidHandler.FluidAction.SIMULATE), some = port.fill(new FluidStack(Fluids.WATER, 5500), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(in == 64000 && some == 5500 && port.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "takes too much or too little water, or gives it back: " + in);
                for (BlockPos one : List.of(tank, pipe, sturdy)) PrismTests.Inside.fuel(sea, one, "invar");
            });
            plan.then(UP + 12, () -> {
                PrismTests.Inside.isUp(sea, tank, pipe, sturdy);
                DevTest.LOG.info("PRISM etcher with fluids says {} | {} | {}", notes(sea, tank), notes(sea, pipe), notes(sea, sturdy));
                for (BlockPos one : List.of(tank, pipe, sturdy)) PrismTests.Inside.trigger(sea, one, true);
            });
            plan.then(4, () -> {
                helper.assertTrue(etcher(sea, tank).wells(sea.level, 1).size() == 1 && etcher(sea, pipe).wells(sea.level, 1).isEmpty(), "marks the wrong tanks");
                for (BlockPos one : List.of(tank, pipe, sturdy)) PrismTests.Inside.trigger(sea, one, false);
            });
            plan.then(Etcher.END + 6, () -> {
                int[] out = {made(sea, boxes[0], dough), made(sea, boxes[1], dough), made(sea, boxes[2], sheet)};
                int water = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, near, null).getFluidInTank(0).getAmount(), lava = sea.level.getCapability(Capabilities.FluidHandler.BLOCK, hidden, null).getFluidInTank(0).getAmount();
                DevTest.LOG.info("PRISM etcher has made {}, {} water and {} of {} lava left, pools {}, {} dust", out, water, lava, before[0], chamber(sea, pipe).pools().all(), inside(sea, sturdy, dust));
                helper.assertTrue(out[0] == 14 && water == 0 && inside(sea, tank, flour) == 50, "dough with a tank: " + out[0]);
                helper.assertTrue(out[1] == 5 && chamber(sea, pipe).pools().count(one -> true) == 500, "dough with a pipe: " + out[1]);
                helper.assertTrue(out[2] > 0 && out[2] + inside(sea, sturdy, dust) == 64 && (before[0] - lava) % out[2] == 0 && lava < 500 * 5, "sheets: " + out[2]);
            });
            sea.run(890, plan::run);
        }
    }

    private static final int UP = 90, YARD = Sea.YARD;
}

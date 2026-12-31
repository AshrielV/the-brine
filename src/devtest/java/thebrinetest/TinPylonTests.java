package thebrinetest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.AttributeFilterWhitelistMode;
import com.simibubi.create.content.logistics.item.filter.attribute.AllItemAttributeTypes;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Scavengers;
import io.github.ashrielv.thebrine.metal.TinRod;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

import static thebrinetest.Sea.YARD;

/** What the rods of a tin blaze bring to a chest from its pylon, and packages that a nickel one carries around. At no time may there be more or less of anything. */
@GameTestHolder("the_brine_create")
@PrefixGameTestTemplate(false)
public final class TinPylonTests {
    private TinPylonTests() {
    }

    /** Without fuel all that lies within five blocks, and with it within fifteen. The chest stays open until the last one is there. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tin(GameTestHelper helper) {
        Inside.tin(helper);
    }

    /** A depot, a barrel and half a double chest. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinPlaces(GameTestHelper helper) {
        Inside.tinPlaces(helper);
    }

    /** An item, a filter and one of brass on its panel. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinFilter(GameTestHelper helper) {
        Inside.tinFilter(helper);
    }

    /** They only take what there is room for. Whoever is too late waits on top of the pylon with what it has. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinFull(GameTestHelper helper) {
        Inside.tinFull(helper);
    }

    /** No signal any more, saved and loaded again, struck down, and broken: nothing gets lost. */
    @GameTest(template = "pad", timeoutTicks = 2500)
    public static void tinStops(GameTestHelper helper) {
        Inside.tinStops(helper);
    }

    /** With fuel nobody can strike them down. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void tinIsTough(GameTestHelper helper) {
        Inside.tinIsTough(helper);
    }

    /** What they cannot get, and a chest that they cannot reach. After 15 seconds they are back on top of the pylon with what they have. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinLate(GameTestHelper helper) {
        Inside.tinLate(helper);
    }

    /** On a sub-level, with things that lie there and in the world, and the other way around. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinSubLevels(GameTestHelper helper) {
        Inside.tinSubLevels(helper);
    }

    /** Seats of Create all around do not catch them. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void tinSeats(GameTestHelper helper) {
        Inside.tinSeats(helper);
    }

    /** A click on a chest with the pylon in the hand does not open it. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void tinClicks(GameTestHelper helper) {
        Inside.tinClicks(helper);
    }

    /** From one packager into another, and down on the pylon if it stops. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void nickelPackages(GameTestHelper helper) {
        Inside.nickelPackages(helper);
    }

    /** The game goes through all classes with tests in them, also without Create, so nothing above may mention it. */
    private static final class Inside {
        /** A pylon with a chest. */
        private static final class Yard {
            final GameTestHelper helper;
            final Sea sea;
            final ServerPlayer player;
            final BlockPos pylon;
            BlockPos chest;

            Yard(GameTestHelper helper, int index, int size) {
                this.helper = helper;
                this.sea = CreateTests.Inside.sea(helper, index, size);
                this.player = this.sea.player(2, YARD, -9);
                this.pylon = CreateTests.Inside.pylon(this.sea, this.player, Metal.TIN, 0, 0);
            }

            BlockPos chest(BlockState block, int x, int z) {
                this.chest = CreateTests.Inside.at(this.sea, x, z);
                this.sea.level.setBlockAndUpdate(this.chest, block);
                ArmPlacement.assign(this.sea.level, this.pylon, this.chest);
                return this.chest;
            }

            Scavengers crew() {
                return (Scavengers) CreateTests.Inside.working(this.sea, this.pylon).pylon().job();
            }

            ItemEntity drop(Item item, int count, double x, double y, double z) {
                Vec3 at = this.sea.origin.add(x, YARD + y, z);
                ItemEntity entity = new ItemEntity(this.sea.level, at.x, at.y, at.z, new ItemStack(item, count), 0, 0, 0);
                this.sea.level.addFreshEntity(entity);
                return entity;
            }

            int lying(Item item) {
                return this.sea.level.getEntitiesOfClass(ItemEntity.class, this.all(), entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
            }

            AABB all() {
                return AABB.ofSize(this.sea.origin.add(0, YARD, 0), 60, 40, 60);
            }

            int carried(Item item) {
                int count = 0;
                if (this.sea.level.getBlockState(this.pylon).is(Content.BLAZE_PYLON.get())) for (int i = 0; i < Scavengers.RODS; i++) if (this.crew().slot(i).load().is(item)) count += this.crew().slot(i).load().getCount();
                return count;
            }

            int stored(Item item) {
                return CreateTests.Inside.count(this.sea, this.chest, item);
            }

            void expect(Item item, int count) {
                int lying = this.lying(item), carried = this.carried(item), stored = this.stored(item);
                this.helper.assertTrue(lying + carried + stored == count, "there are " + lying + " on the ground, " + carried + " carried and " + stored + " in the chest of " + item + ", but should be " + count);
            }

            /** For looking into it. */
            void log(String what) {
                StringBuilder line = new StringBuilder();
                for (int i = 0; i < Scavengers.RODS; i++) if (this.crew().slot(i).state() != Scavengers.State.HOME || !this.crew().slot(i).load().isEmpty()) line.append(' ').append(i).append(' ').append(this.crew().slot(i).state()).append(' ').append(this.crew().slot(i).load());
                for (TinRod rod : this.rods()) line.append(" | ").append(rod.slot()).append(' ').append(rod.state()).append(' ').append(this.sea.offset(rod).subtract(0, YARD, 0)).append(rod.crew() == null ? " lost" : "");
                DevTest.LOG.info("CREATE {}:{}", what, line);
            }

            List<TinRod> rods() {
                return this.sea.level.getEntitiesOfClass(TinRod.class, this.all(), rod -> rod.state() != TinRod.State.LIMP);
            }

            boolean allHome() {
                for (int i = 0; i < Scavengers.RODS; i++) if (this.crew().slot(i).state() != Scavengers.State.HOME) return false;
                return true;
            }

            int openers() {
                return ChestBlockEntity.getOpenCount(this.sea.level, this.chest);
            }

            void filter(ItemStack filter) {
                CreateTests.Inside.working(this.sea, this.pylon).getBehaviour(FilteringBehaviour.TYPE).setFilter(filter);
            }

            void fuel() {
                this.helper.assertTrue(CreateTests.Inside.fill(this.sea, this.pylon, CreateTests.Inside.molten("tin"), 500) == 500, "takes no tin");
            }
        }

        static void tinSeats(GameTestHelper helper) {
            Yard yard = new Yard(helper, 53, 16);
            yard.chest(Blocks.CHEST.defaultBlockState(), 3, 0);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
                BlockPos pos = CreateTests.Inside.at(yard.sea, x, z);
                if (yard.sea.level.getBlockState(pos).isAir()) yard.sea.level.setBlockAndUpdate(pos, AllBlocks.SEATS.get(DyeColor.RED).getDefaultState());
            }
            for (double[] at : new double[][]{{-3, 0}, {0, 4}, {-2, -3}, {2, 3}}) yard.drop(Items.APPLE, 5, at[0], 0.6, at[1]);
            int[] seats = {0};
            yard.sea.run(700, tick -> {
                yard.expect(Items.APPLE, 20);
                helper.assertTrue(yard.rods().stream().noneMatch(TinRod::isPassenger), "one sits down");
                seats[0] = Math.max(seats[0], yard.sea.level.getEntitiesOfClass(SeatEntity.class, yard.all()).size());
                if (yard.stored(Items.APPLE) < 20) return false;
                DevTest.LOG.info("CREATE tin seats: all of it after {} ticks", tick);
                helper.assertTrue(tick < 290 && seats[0] == 0, "it takes too long, or " + seats[0] + " seats have been taken");
                return true;
            });
        }

        static void tin(GameTestHelper helper) {
            Yard yard = new Yard(helper, 26, 22);
            yard.chest(Blocks.CHEST.defaultBlockState(), 3, 0);
            double[][] near = {{-3, 0}, {0, 4}, {-2.5, -3}, {2, 3.5}, {-4.5, 1}, {1, -2}}, far = {{-12, 3}, {8, 1}, {3, 13}};
            for (double[] at : near) yard.drop(Items.APPLE, 5, at[0], 0, at[1]);
            for (double[] at : far) yard.drop(Items.APPLE, 5, at[0], 0, at[1]);
            yard.drop(Items.APPLE, 5, 17, 0, 2);
            int[] seen = new int[6];
            yard.sea.run(1400, tick -> {
                yard.expect(Items.APPLE, 50);
                int stored = yard.stored(Items.APPLE), open = yard.openers();
                seen[0] = Math.max(seen[0], yard.rods().size());
                helper.assertTrue(open <= 1, "opened more than once");
                if (yard.carried(Items.APPLE) > 0 && open == 0 && seen[2] == 0) helper.assertTrue(++seen[1] < 3, "carries something, but the chest is shut");
                if (open == 0) seen[1] = 0;
                if (seen[2] == 0) {
                    if (stored < 30 || !yard.allHome()) return false;
                    seen[2] = tick;
                    DevTest.LOG.info("CREATE tin: {} apples after {} ticks with up to {} rods", stored, tick, seen[0]);
                    helper.assertTrue(stored == 30, "goes too far without fuel");
                }
                if (tick < seen[2] + 60) {
                    helper.assertTrue(stored == 30 && yard.rods().isEmpty(), "still goes for something");
                    return false;
                }
                if (tick == seen[2] + 60) {
                    helper.assertTrue(open == 0, "still open");
                    yard.fuel();
                }
                if (yard.rods().stream().anyMatch(TinRod::isHasty)) seen[3]++;
                if (seen[4] == 0) {
                    if (stored < 45 || !yard.allHome()) return false;
                    seen[4] = tick;
                    DevTest.LOG.info("CREATE tin: {} apples from far away after {} ticks", stored, tick - seen[2] - 60);
                }
                if (tick < seen[4] + 60) return false;
                helper.assertTrue(stored == 45 && seen[3] > 20 && open == 0, "went even further, or took its time, or is still open");
                return true;
            });
        }

        static void tinPlaces(GameTestHelper helper) {
            Yard yard = new Yard(helper, 27, 14);
            BlockPos depot = yard.chest(AllBlocks.DEPOT.getDefaultState(), 3, 1), barrel = CreateTests.Inside.at(yard.sea, -3, 2), left = CreateTests.Inside.at(yard.sea, 0, 4);
            yard.sea.level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
            yard.sea.level.setBlockAndUpdate(left, chest.setValue(BlockStateProperties.CHEST_TYPE, net.minecraft.world.level.block.state.properties.ChestType.LEFT));
            BlockPos right = left.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(yard.sea.level.getBlockState(left)));
            yard.sea.level.setBlockAndUpdate(right, chest.setValue(BlockStateProperties.CHEST_TYPE, net.minecraft.world.level.block.state.properties.ChestType.RIGHT));
            // The players in here may pick things up as well.
            yard.drop(Items.APPLE, 9, -2, 0, -2);
            int[] stage = {0, 0, 0, 0};
            yard.sea.run(1400, tick -> {
                if (tick < stage[1] + 5) return false;
                if (stage[0] == 1 && yard.sea.level.getBlockState(barrel).getValue(BarrelBlock.OPEN)) stage[2]++;
                if (stage[0] == 2 && ChestBlockEntity.getOpenCount(yard.sea.level, left) == 1 && ChestBlockEntity.getOpenCount(yard.sea.level, right) == 1) stage[2]++;
                if (yard.stored(Items.APPLE) < 9 || !yard.allHome() || ++stage[3] < 20) return false;
                stage[3] = 0;
                if (stage[0] > 0) helper.assertTrue(stage[2] > 5, "stayed shut at stage " + stage[0]);
                if (stage[0] == 2) {
                    helper.assertTrue(ChestBlockEntity.getOpenCount(yard.sea.level, left) == 0, "still open");
                    return true;
                }
                stage[0]++;
                stage[1] = tick;
                stage[2] = 0;
                yard.chest = stage[0] == 1 ? barrel : left;
                ArmPlacement.assign(yard.sea.level, yard.pylon, yard.chest);
                yard.drop(Items.APPLE, 9, 1.5, 0, -2);
                return false;
            });
        }

        private static ItemStack brass(ItemAttribute attribute) {
            ItemStack filter = new ItemStack(AllItems.ATTRIBUTE_FILTER.get());
            filter.set(AllDataComponents.ATTRIBUTE_FILTER_WHITELIST_MODE, AttributeFilterWhitelistMode.WHITELIST_DISJ);
            filter.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES, List.of(new ItemAttribute.ItemAttributeEntry(attribute, false)));
            return filter;
        }

        static void tinFilter(GameTestHelper helper) {
            Yard yard = new Yard(helper, 28, 14);
            yard.chest(Blocks.CHEST.defaultBlockState(), 3, 0);
            Item[] items = {Items.APPLE, Items.DIAMOND, Items.COAL};
            for (int i = 0; i < 3; i++) for (int k = 0; k < 2; k++) yard.drop(items[i], 3, -2.5 + i * 1.5, 0, k == 0 ? 2.5 : -2.5);
            // A click with an item on the plaque in the front.
            Direction front = yard.sea.level.getBlockState(yard.pylon).getValue(BlazePylon.FACING);
            Vec3 plaque = Vec3.atBottomCenterOf(yard.pylon).add(0, 3 / 16.0, 0).add(Vec3.atLowerCornerOf(front.getNormal()).scale(8.5 / 16));
            ItemStack hand = new ItemStack(Items.APPLE, 7);
            yard.player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            yard.player.gameMode.useItemOn(yard.player, yard.sea.level, hand, InteractionHand.MAIN_HAND, new BlockHitResult(plaque, front, yard.pylon, false));
            yard.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            FilteringBehaviour filter = CreateTests.Inside.working(yard.sea, yard.pylon).getBehaviour(FilteringBehaviour.TYPE);
            helper.assertTrue(filter.getFilter().is(Items.APPLE), "a click does not set the filter: " + filter.getFilter());
            int[] since = {0, 0};
            yard.sea.run(1400, tick -> {
                for (Item item : items) yard.expect(item, 6);
                int done = since[0];
                if (done < 3 && (yard.stored(items[done]) < 6 || !yard.allHome())) {
                    for (int i = done + 1; i < 3; i++) helper.assertTrue(yard.stored(items[i]) + yard.carried(items[i]) == 0, "takes " + items[i] + " with filter " + done);
                    return false;
                }
                if (done < 3 && ++since[1] < 40) return false;
                since[1] = 0;
                since[0]++;
                if (since[0] == 1) {
                    ItemStack list = new ItemStack(AllItems.FILTER.get());
                    list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.STICK))));
                    yard.filter(list);
                    CompoundTag tag = CreateTests.Inside.working(yard.sea, yard.pylon).saveWithFullMetadata(yard.sea.level.registryAccess());
                    CreateTests.Inside.working(yard.sea, yard.pylon).loadWithComponents(tag, yard.sea.level.registryAccess());
                    helper.assertTrue(filter.getFilter().is(AllItems.FILTER.get()), "forgot its filter");
                }
                if (since[0] == 2) yard.filter(brass(AllItemAttributeTypes.FURNACE_FUEL.createAttribute()));
                if (since[0] < 3) return false;
                yard.sea.level.destroyBlock(yard.pylon, true);
                helper.assertTrue(yard.lying(AllItems.ATTRIBUTE_FILTER.get()) == 1 && yard.lying(Content.BLAZE_PYLON_ITEM.get()) == 1, "the filter is gone, or there are several of them");
                return true;
            });
        }

        static void tinFull(GameTestHelper helper) {
            Yard yard = new Yard(helper, 29, 14);
            yard.chest(Blocks.CHEST.defaultBlockState(), 3, 0);
            IItemHandler chest = CreateTests.Inside.items(yard.sea, yard.chest);
            for (int slot = 0; slot < 26; slot++) chest.insertItem(slot, new ItemStack(Items.STONE, 64), false);
            chest.insertItem(26, new ItemStack(Items.APPLE, 60), false);
            yard.drop(Items.APPLE, 10, -2, 0, 2);
            int[] stage = {0, 0};
            yard.sea.run(1400, tick -> {
                yard.expect(Items.APPLE, 70);
                switch (stage[0]) {
                    case 0 -> {
                        if (yard.stored(Items.APPLE) < 64 || !yard.allHome()) return false;
                        helper.assertTrue(yard.lying(Items.APPLE) == 6 && yard.carried(Items.APPLE) == 0, "took more than fits");
                        yard.drop(Items.DIAMOND, 1, -2, 0, -2);
                        yard.drop(Items.EMERALD, 1, 2, 0, 2);
                        stage[0] = 1;
                        stage[1] = tick;
                    }
                    case 1 -> {
                        helper.assertTrue(yard.allHome(), "goes for something without any room for it");
                        if (tick < stage[1] + 60) return false;
                        // Now there is room for one of them, but both go.
                        chest.extractItem(0, 64, false);
                        stage[0] = 2;
                        stage[1] = tick;
                    }
                    case 2 -> {
                        if (tick < stage[1] + 250) return false;
                        int stored = yard.stored(Items.DIAMOND) + yard.stored(Items.EMERALD), carried = yard.carried(Items.DIAMOND) + yard.carried(Items.EMERALD);
                        helper.assertTrue(stored == 1 && carried <= 1 && yard.allHome(), "stored " + stored + ", carried " + carried);
                        DevTest.LOG.info("CREATE tin full: {} waits with its load", carried);
                        // The rest of the apples needs one as well.
                        chest.extractItem(1, 64, false);
                        chest.extractItem(2, 64, false);
                        stage[0] = 3;
                        stage[1] = tick;
                    }
                    default -> {
                        if ((tick - stage[1]) % 60 == 0) yard.log("tin full " + (tick - stage[1]));
                        helper.assertTrue(tick < stage[1] + 250, "does not bring the rest");
                        return yard.stored(Items.DIAMOND) == 1 && yard.stored(Items.EMERALD) == 1 && yard.allHome();
                    }
                }
                return false;
            });
        }

        static void tinIsTough(GameTestHelper helper) {
            Yard yard = new Yard(helper, 58, 14);
            yard.chest(Blocks.CHEST.defaultBlockState(), 4, 0);
            yard.fuel();
            int[] struck = new int[1];
            yard.sea.run(400, tick -> {
                if (tick == 10) for (int i = 0; i < 4; i++) yard.drop(Items.APPLE, 4, i - 2, 0, 5);
                for (TinRod rod : yard.rods()) {
                    helper.assertTrue(!rod.hurt(yard.sea.level.damageSources().generic(), 100) && !rod.hurt(yard.sea.level.damageSources().playerAttack(yard.player), 100) && rod.isAlive(), "breaks");
                    struck[0]++;
                }
                for (int i = 0; i < Scavengers.RODS; i++) helper.assertTrue(yard.crew().slot(i).state() != Scavengers.State.GONE, "one is gone");
                return struck[0] > 5 && yard.stored(Items.APPLE) == 16 && yard.allHome();
            });
        }

        static void tinStops(GameTestHelper helper) {
            Yard yard = new Yard(helper, 30, 14);
            yard.chest(Blocks.CHEST.defaultBlockState(), 4, 0);
            Runnable more = () -> {
                for (int i = 0; i < 6; i++) yard.drop(Items.APPLE, 4, -2.5 - i % 3 * 0.8, 0, i < 3 ? 2 : -2);
            };
            more.run();
            int[] stage = {0, 0, 24}, busy = {0};
            yard.sea.run(2400, tick -> {
                if (stage[0] < 7) yard.expect(Items.APPLE, stage[2]);
                int since = tick - stage[1];
                switch (stage[0]) {
                    case 0, 2, 4 -> {
                        // As soon as two of them carry something.
                        helper.assertTrue(since < 400, "nobody goes at stage " + stage[0]);
                        if (yard.carried(Items.APPLE) < 8) return false;
                        if (stage[0] == 0) CreateTests.Inside.signal(yard.sea, yard.pylon, false);
                        if (stage[0] == 2) {
                            // Everything that they have is saved with the pylon.
                            CompoundTag tag = CreateTests.Inside.working(yard.sea, yard.pylon).saveWithFullMetadata(yard.sea.level.registryAccess());
                            CreateTests.Inside.working(yard.sea, yard.pylon).loadWithComponents(tag, yard.sea.level.registryAccess());
                        }
                        if (stage[0] == 4) {
                            TinRod rod = yard.rods().stream().filter(one -> !one.load().isEmpty()).findFirst().orElseThrow();
                            rod.hurt(yard.sea.level.damageSources().generic(), 100);
                            stage[2] = 24 * 3;
                        }
                    }
                    case 1 -> {
                        if (!yard.allHome() || yard.carried(Items.APPLE) > 0) busy[0] = tick;
                        // The cage shuts a little later than the last one comes home.
                        if (tick - busy[0] < 20 || since < 40) {
                            helper.assertTrue(since < 200, "does not stop");
                            return false;
                        }
                        List<ItemEntity> top = yard.sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(yard.pylon).inflate(0.3, 0.5, 0.3));
                        helper.assertTrue(top.stream().mapToInt(item -> item.getItem().getCount()).sum() >= 8, "not on top of the pylon");
                        helper.assertTrue(!CreateTests.Inside.isOpen(yard.sea, yard.pylon) && yard.openers() == 0, "still open");
                        CreateTests.Inside.signal(yard.sea, yard.pylon, true);
                    }
                    case 3 -> {
                        if (since == 3) helper.assertTrue(yard.rods().stream().filter(rod -> rod.crew() == null).toList().isEmpty(), "there are rods too many");
                        if (yard.stored(Items.APPLE) < 24 || !yard.allHome()) return false;
                        more.run();
                        more.run();
                        stage[2] = 24 * 3;
                    }
                    case 5 -> {
                        boolean gone = java.util.stream.IntStream.range(0, 4).anyMatch(i -> yard.crew().slot(i).state() == Scavengers.State.GONE);
                        if (since == 5) helper.assertTrue(gone, "nobody is missing");
                        if (yard.stored(Items.APPLE) < 72 || !yard.allHome()) return false;
                        more.run();
                        stage[2] = 24 * 4;
                    }
                    case 6 -> {
                        if (yard.carried(Items.APPLE) < 8) return false;
                        yard.sea.level.destroyBlock(yard.pylon, false);
                    }
                    default -> {
                        helper.assertTrue(yard.lying(Items.APPLE) + yard.stored(Items.APPLE) == 96, "lost some of it with the pylon");
                        return since > 90 && yard.sea.level.getEntitiesOfClass(TinRod.class, yard.all()).isEmpty();
                    }
                }
                DevTest.LOG.info("CREATE tin stops: stage {} done after {} ticks", stage[0], since);
                stage[0]++;
                stage[1] = tick;
                return false;
            });
        }

        static void tinLate(GameTestHelper helper) {
            Yard yard = new Yard(helper, 31, 20);
            yard.chest(Blocks.CHEST.defaultBlockState(), -5, 0);
            // One thing in a box of glass, and later the chest in one that is too thick to reach through.
            BlockPos glass = CreateTests.Inside.at(yard.sea, 3, 0);
            for (BlockPos pos : BlockPos.betweenClosed(glass.offset(-1, 0, -1), glass.offset(1, 2, 1))) if (!pos.equals(glass)) yard.sea.level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
            yard.drop(Items.APPLE, 3, 3.5, 0.1, 0.5);
            int[] stage = {0, 0, 0};
            yard.sea.run(1400, tick -> {
                yard.expect(Items.APPLE, 3);
                int since = tick - stage[1];
                if (stage[0] == 0) {
                    if (yard.rods().isEmpty()) return false;
                    stage[0] = 1;
                    stage[1] = tick;
                } else if (stage[0] == 1) {
                    if (since % 60 == 0) yard.log("tin late first " + since);
                    if (since < 290) helper.assertTrue(yard.rods().size() == 1, "gave up after " + since);
                    if (!yard.allHome()) {
                        helper.assertTrue(since < 310, "never comes back");
                        return false;
                    }
                    DevTest.LOG.info("CREATE tin late: back after {} ticks", since);
                    for (BlockPos pos : BlockPos.betweenClosed(yard.chest.offset(-2, 0, -2), yard.chest.offset(2, 3, 2))) if (!pos.equals(yard.chest)) yard.sea.level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
                    yard.sea.level.destroyBlock(glass.above(), false);
                    stage[0] = 2;
                    stage[1] = tick;
                } else if (stage[0] == 2) {
                    if (since < 100) helper.assertTrue(yard.allHome(), "tries it again at once");
                    if (since == 100) yard.lying(Items.APPLE);
                    if (since == 100) for (ItemEntity item : yard.sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(glass).inflate(1))) {
                        // Something else now, that it can get.
                        ItemStack stack = item.getItem().copy();
                        item.discard();
                        yard.drop(Items.APPLE, stack.getCount(), 0, 0, 3);
                    }
                    if (yard.carried(Items.APPLE) == 0) return false;
                    stage[0] = 3;
                    stage[1] = tick;
                } else {
                    if (since % 60 == 0) yard.log("tin late " + since);
                    boolean waits = yard.allHome() && yard.carried(Items.APPLE) == 3;
                    if (!waits) {
                        helper.assertTrue(since < 310, "never gives up");
                        return false;
                    }
                    helper.assertTrue(since > 240, "gave up after " + since);
                    DevTest.LOG.info("CREATE tin late: back with its load after {} ticks", since);
                    return yard.stored(Items.APPLE) == 0;
                }
                return false;
            });
        }

        static void tinSubLevels(GameTestHelper helper) {
            Yard yard = new Yard(helper, 32, 26);
            yard.chest(Blocks.CHEST.defaultBlockState(), 2, 0);
            Sea sea = yard.sea;
            // This one is on a raft, together with its chest.
            BlockPos middle = CreateTests.Inside.at(sea, -16, 0), low = middle.offset(-2, 0, -2), high = middle.offset(2, 0, 2);
            for (BlockPos pos : BlockPos.betweenClosed(low, high)) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            sea.level.setBlockAndUpdate(middle, Blocks.REDSTONE_BLOCK.defaultBlockState());
            ItemStack full = MetalTests.use(yard.player, PylonTests.give(yard.player, MetalTests.blaze(sea, Metal.TIN, 0, 18)), Content.BLAZE_PYLON_ITEM.get());
            PylonTests.place(yard.player, full, middle);
            BlockPos crate = middle.offset(2, 1, 0);
            sea.level.setBlockAndUpdate(crate, Blocks.CHEST.defaultBlockState());
            ArmPlacement.assign(sea.level, middle.above(), crate);
            // And here only things lie on a raft.
            BlockPos raft = CreateTests.Inside.at(sea, -4, 0);
            for (BlockPos pos : BlockPos.betweenClosed(raft.offset(-1, 0, -1), raft.offset(1, 0, 1))) sea.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
            BlockPos[] there = new BlockPos[2];
            int[] done = new int[2];
            sea.run(1400, tick -> {
                if (tick == 3) {
                    // The first block of it ends up in the middle of its sub-level.
                    BlockPos first = CreateTests.Inside.assemble(sea, low, high.above());
                    there[0] = first.offset(middle.above().subtract(low));
                    there[1] = first.offset(crate.subtract(low));
                    CreateTests.Inside.assemble(sea, raft.offset(-1, 0, -1), raft.offset(1, 0, 1));
                }
                if (tick < 20) return false;
                if (tick == 20) {
                    helper.assertTrue(sea.level.getBlockState(middle).isAir() && sea.level.getBlockState(raft).isAir(), "still here");
                    helper.assertTrue(CreateTests.Inside.working(sea, there[0]).pylon().job() instanceof Scavengers && sea.level.getBlockState(there[1]).is(Blocks.CHEST), "not where they should be");
                    yard.drop(Items.DIAMOND, 3, -16, 0.2, 4);
                    yard.drop(Items.EMERALD, 3, -17.5, 1.3, 1.2);
                    yard.drop(Items.APPLE, 3, -4, 1.3, 0.4);
                }
                if (tick % 100 == 0) for (TinRod rod : yard.rods()) DevTest.LOG.info("CREATE tin sub-levels {}: {} at {} with {}", tick, rod.state(), sea.offset(rod), rod.load());
                IItemHandler chest = CreateTests.Inside.items(sea, there[1]);
                if (done[0] == 0 && chest != null && CreateTests.Inside.count(sea, there[1], Items.DIAMOND) == 3 && CreateTests.Inside.count(sea, there[1], Items.EMERALD) == 3) done[0] = tick;
                if (done[1] == 0 && yard.stored(Items.APPLE) == 3) done[1] = tick;
                helper.assertTrue(tick < 330 || done[0] * done[1] > 0, "took too long: " + done[0] + " and " + done[1]);
                if (done[0] * done[1] == 0) return false;
                DevTest.LOG.info("CREATE tin sub-levels: from the world to the raft after {} ticks, and from a raft to the world after {}", done[0], done[1]);
                return true;
            });
        }

        static void tinClicks(GameTestHelper helper) {
            Yard yard = new Yard(helper, 33, 12);
            BlockPos chest = yard.chest(Blocks.CHEST.defaultBlockState(), 0, 5);
            ItemStack tin = MetalTests.use(yard.player, PylonTests.give(yard.player, MetalTests.blaze(yard.sea, Metal.TIN, 0, 7)), Content.BLAZE_PYLON_ITEM.get());
            PylonTests.place(yard.player, tin, chest);
            helper.assertTrue(yard.sea.level.getBlockState(chest.above()).isAir() && tin.getCount() == 1 && yard.player.containerMenu == yard.player.inventoryMenu, "placed it, or opened the chest");
            helper.assertTrue(ArmPlacement.isChoosing(tin, yard.sea.level, chest) && !ArmPlacement.isChoosing(tin, yard.sea.level, chest.below()), "takes the wrong ones for chests");
            yard.sea.run(20, tick -> tick > 3);
        }

        static void nickelPackages(GameTestHelper helper) {
            Sea sea = CreateTests.Inside.sea(helper, 34, 14);
            ServerPlayer player = sea.player(2, YARD, -9);
            BlockPos pylon = CreateTests.Inside.pylon(sea, player, Metal.NICKEL, 0, 0);
            BlockPos[] packagers = {CreateTests.Inside.at(sea, 3, 0), CreateTests.Inside.at(sea, -3, 0)}, chests = {packagers[0].east(), packagers[1].west()};
            for (int i = 0; i < 2; i++) {
                sea.level.setBlockAndUpdate(chests[i], Blocks.CHEST.defaultBlockState());
                // They work for what is behind them.
                sea.level.setBlockAndUpdate(packagers[i], AllBlocks.PACKAGER.getDefaultState().setValue(BlockStateProperties.FACING, i == 0 ? Direction.WEST : Direction.EAST));
            }
            CreateTests.Inside.items(sea, chests[0]).insertItem(0, new ItemStack(Items.APPLE, 20), false);
            ArmPlacement.assign(sea.level, pylon, List.of(CreateTests.Inside.point(sea, packagers[0], true), CreateTests.Inside.point(sea, packagers[1], false)));
            int[] stage = {0, 0};
            sea.run(1400, tick -> {
                if (tick == 10) ((PackagerBlockEntity) sea.level.getBlockEntity(packagers[0])).attemptToSend(null);
                if (tick < 12) return false;
                if (stage[0] == 0) {
                    helper.assertTrue(tick < 300, "the package does not get there");
                    if (CreateTests.Inside.count(sea, chests[1], Items.APPLE) < 20) return false;
                    DevTest.LOG.info("CREATE nickel packages: unpacked after {} ticks", tick - 10);
                    stage[0] = 1;
                    stage[1] = tick;
                    CreateTests.Inside.items(sea, chests[0]).insertItem(0, new ItemStack(Items.APPLE, 20), false);
                    ((PackagerBlockEntity) sea.level.getBlockEntity(packagers[0])).attemptToSend(null);
                    return false;
                }
                if (stage[0] == 1) {
                    helper.assertTrue(tick < stage[1] + 200, "does not take the second one");
                    if (CreateTests.Inside.carried(sea, pylon) == 0) return false;
                    CreateTests.Inside.signal(sea, pylon, false);
                    stage[0] = 2;
                    stage[1] = tick;
                }
                List<PackageEntity> lying = sea.level.getEntitiesOfClass(PackageEntity.class, new AABB(pylon).inflate(1));
                if (tick < stage[1] + 80) return false;
                helper.assertTrue(lying.size() == 1 && PackageItem.getContents(lying.getFirst().getBox()).getStackInSlot(0).getCount() == 20 && lying.getFirst().getY() > pylon.getY() + 0.5, "there are " + lying.size() + " packages on the pylon");
                return true;
            });
        }
    }
}

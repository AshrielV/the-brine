package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.deck.BubblePylon;
import io.github.ashrielv.thebrine.deck.BubblePylonEntity;
import io.github.ashrielv.thebrine.deck.Captive;
import io.github.ashrielv.thebrine.deck.FlickeringHelm;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.deck.Undertow;
import io.github.ashrielv.thebrine.kindle.Sparkling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The blocks for ships, as far as they work without any other mod. */
@GameTestHolder("the_brine_pylons")
@PrefixGameTestTemplate(false)
public final class PylonDeckTests {
    private PylonDeckTests() {
    }

    /** The wand is made with brass where there is any, and with gold otherwise, and either way round. Without Sable there is none. */
    @GameTest(template = "pad")
    public static void wandIsCrafted(GameTestHelper helper) {
        wand(helper);
    }

    static void wand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack h = new ItemStack(Items.HEART_OF_THE_SEA), r = new ItemStack(Content.BRINE_ROD.get()), o = ItemStack.EMPTY;
        ItemStack gold = new ItemStack(Items.GOLD_NUGGET), brass = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:brass_nugget")));
        boolean sable = ModList.get().isLoaded("sable");
        for (ItemStack n : new ItemStack[]{gold, brass}) {
            boolean right = sable && !n.isEmpty() && (n == brass || brass.isEmpty());
            for (List<ItemStack> grid : List.of(List.of(h, n, o, n, r, n, o, n, r), List.of(o, n, h, n, r, n, r, n, o))) {
                CraftingInput input = CraftingInput.of(3, 3, grid);
                ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
                DevTest.LOG.info("DECK wand from {}: {}", n, made);
                helper.assertTrue(right ? made.is(Content.SEAFARERS_WAND.get()) : made.isEmpty(), n + " makes " + made);
            }
        }
        helper.succeed();
    }

    /** A bucket of the tank below it pays before the water around it does, and nothing but water counts. */
    @GameTest(template = "pad", timeoutTicks = 300)
    public static void bubblePylonDrinksFromBelow(GameTestHelper helper) {
        Sea sea = new Sea(helper, 15);
        sea.yard(24, 60, 60, 0, 0);
        BlockPos pos = BlockPos.containing(sea.origin.add(0, Sea.YARD + 1, 0)), below = pos.below();
        sea.level.setBlockAndUpdate(below, Blocks.LAVA_CAULDRON.defaultBlockState());
        sea.level.setBlockAndUpdate(pos, Content.BUBBLE_PYLON.get().defaultBlockState());
        ServerPlayer player = Sea.join(sea.level, "drinker");
        player.moveTo(sea.origin.add(2, Sea.YARD, 0));
        BlockState full = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
        double[] x = {2}, speed = {0};
        boolean[] fetched = new boolean[1];
        Plan plan = new Plan();
        plan.then(3, () -> PylonTests.useOn(player, ItemStack.EMPTY, pos, Direction.NORTH));
        plan.then(5, () -> {
            helper.assertTrue(!sea.level.getBlockState(pos).getValue(BubblePylon.LIT), "runs on lava");
            sea.level.setBlockAndUpdate(below, full.setValue(LayeredCauldronBlock.LEVEL, 2));
        });
        plan.then(5, () -> {
            helper.assertTrue(!sea.level.getBlockState(pos).getValue(BubblePylon.LIT), "runs on less than a bucket");
            sea.level.setBlockAndUpdate(below, full);
            sea.level.setBlockAndUpdate(pos, sea.level.getBlockState(pos).setValue(BubblePylon.WATERLOGGED, true));
        });
        plan.then(5, () -> {
            helper.assertTrue(sea.level.getBlockState(pos).getValue(BubblePylon.LIT), "does not notice the cauldron");
            speed[0] = 5;
        });
        plan.then(100, () -> {
            helper.assertTrue(fetched[0], "was not fetched");
            helper.assertTrue(sea.level.getBlockState(below).is(Blocks.CAULDRON), "the cauldron is " + sea.level.getBlockState(below));
            helper.assertTrue(sea.level.getBlockState(pos).getValue(BubblePylon.WATERLOGGED), "used up its own water too");
            player.discard();
        });
        sea.run(250, tick -> {
            if (player.getVehicle() instanceof Undertow) fetched[0] = true;
            if (!fetched[0] && x[0] < 40) player.setPos(sea.origin.add(x[0] += speed[0], Sea.YARD, 0));
            return plan.run(tick);
        });
    }

    /** Whoever runs away is brought back, whoever walks is not, and it costs a source of water. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void bubblePylonFetches(GameTestHelper helper) {
        Sea sea = new Sea(helper, 12);
        sea.yard(24, 60, 60, 0, 0);
        BlockPos pos = BlockPos.containing(sea.origin.add(0, Sea.YARD, 0));
        sea.level.setBlockAndUpdate(pos, Content.BUBBLE_PYLON.get().defaultBlockState().setValue(BubblePylon.WATERLOGGED, true));
        ServerPlayer player = Sea.join(sea.level, "runner"), other = Sea.join(sea.level, "other");
        for (ServerPlayer one : new ServerPlayer[]{player, other}) one.moveTo(sea.origin.add(2, Sea.YARD, 0));
        BubblePylonEntity pylon = (BubblePylonEntity) sea.level.getBlockEntity(pos);
        Plan plan = new Plan();
        double[] x = {2}, speed = {0};
        boolean[] fetched = new boolean[1];
        plan.then(3, () -> {
            PylonTests.useOn(player, ItemStack.EMPTY, pos, Direction.NORTH);
            PylonTests.useOn(other, ItemStack.EMPTY, pos, Direction.NORTH);
            helper.assertTrue(player.getUUID().equals(pylon.bond()), "is not bound");
            for (int i = 1; i <= 15; i++) {
                PylonTests.useOn(player, new ItemStack(Items.TRIDENT), pos, Direction.NORTH);
                helper.assertTrue(pylon.tight() == i % 15, "click " + i + " makes " + pylon.tight());
            }
            helper.assertTrue(Math.round(BubblePylonEntity.limit(0)) == 74 && BubblePylonEntity.limit(14) < 5.6, "wrong limits");
            // Out of it at a run, but it allows that.
            speed[0] = 0.28;
        });
        plan.then(60, () -> {
            helper.assertTrue(sea.level.getBlockState(pos).getValue(BubblePylon.LIT) && player.getVehicle() == null && sea.offset(player).x > 14, "at " + sea.offset(player));
            speed[0] = 0;
            x[0] = 8;
            for (int i = 0; i < 14; i++) PylonTests.useOn(player, new ItemStack(Items.TRIDENT), pos, Direction.NORTH);
        });
        // Walking is still fine.
        plan.then(10, () -> speed[0] = 0.2);
        plan.then(40, () -> {
            helper.assertTrue(player.getVehicle() == null && sea.offset(player).x > 13, "is not allowed to walk: " + sea.offset(player));
            speed[0] = 0;
            x[0] = 8;
        });
        plan.then(10, () -> speed[0] = 0.32);
        plan.then(25, () -> {
            helper.assertTrue(fetched[0], "is still there: " + sea.offset(player) + " " + player.getVehicle());
            helper.assertTrue(!sea.level.getBlockState(pos).getValue(BubblePylon.WATERLOGGED), "has not used its water");
            speed[0] = 0;
        });
        plan.then(40, () -> {
            helper.assertTrue(player.getVehicle() == null && !player.hasData(Content.IN_BUBBLE) && player.position().distanceTo(pos.getBottomCenter()) < 3, "has not arrived: " + sea.offset(player) + " " + player.getVehicle());
            helper.assertTrue(player.getHealth() == player.getMaxHealth() && sea.level.noCollision(player), "is in something");
            helper.assertTrue(!sea.level.getBlockState(pos).getValue(BubblePylon.LIT), "works without water");
            player.setShiftKeyDown(true);
            PylonTests.useOn(player, ItemStack.EMPTY, pos, Direction.NORTH);
            player.setShiftKeyDown(false);
            helper.assertTrue(pylon.bond() == null, "is still bound");
            player.discard();
            other.discard();
        });
        sea.run(400, tick -> {
            if (player.getVehicle() instanceof Undertow && !fetched[0]) {
                helper.assertTrue(player.hasData(Content.IN_BUBBLE) && speed[0] == 0.32, "no bubble around them, or for no reason");
                fetched[0] = true;
            }
            if (fetched[0]) return plan.run(tick);
            if (player.getVehicle() == null && speed[0] > 0) player.setPos(sea.origin.add(x[0] += speed[0], Sea.YARD, 0));
            else if (player.getVehicle() == null && x[0] == 8) player.setPos(sea.origin.add(8, Sea.YARD, 0));
            return plan.run(tick);
        });
    }

    /** Each of them takes its own mob, and lets it out again. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void cagesTakeTheirMobs(GameTestHelper helper) {
        Sea sea = new Sea(helper, 13);
        sea.yard(12, 60, 60, 0, 0);
        ServerPlayer player = sea.player(0, Sea.YARD, 0);
        Item glass = Content.FOOLGLASS_ITEM.get(), helm = Content.FLICKERING_HELM_ITEM.get();
        ItemStack full = MetalTests.use(player, sea.add(Content.SPARKLING.get(), 1, Sea.YARD, 0), glass);
        helper.assertTrue(full.is(glass) && full.has(Content.SOUL.get()), "no sparkling in there: " + full);
        helper.assertTrue(!MetalTests.use(player, sea.add(Content.FLICKER.get(), 1, Sea.YARD, 1), glass).has(Content.SOUL.get()), "takes a Flicker");
        ItemStack manned = MetalTests.use(player, sea.add(Content.FLICKER.get(), 1, Sea.YARD, 2), helm);
        helper.assertTrue(manned.has(Content.SOUL.get()), "no Flicker in there: " + manned);
        BlockPos floor = BlockPos.containing(sea.origin.add(3, Sea.YARD - 1, 0));
        PylonTests.useOn(player, full.copy(), floor, Direction.UP);
        BlockState state = sea.level.getBlockState(floor.above());
        helper.assertTrue(state.is(Content.FOOLGLASS.get()) && state.getValue(Foolglass.LIT) && !Captive.at(sea.level, floor.above()).isEmpty(), "is " + state);
        PylonTests.useOn(player, manned.copy(), floor.south(3), Direction.UP);
        helper.assertTrue(sea.level.getBlockState(floor.south(3).above()).getValue(FlickeringHelm.LIT), "nobody in the helm");
        player.setShiftKeyDown(true);
        PylonTests.useOn(player, full.copy(), floor.north(4), Direction.UP);
        player.setShiftKeyDown(false);
        helper.assertTrue(!player.getMainHandItem().has(Content.SOUL.get()) && !sea.level.getEntitiesOfClass(Sparkling.class, new AABB(floor.north(4)).inflate(3)).isEmpty(), "does not let it out");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sea.level.destroyBlock(floor.above(), true, player);
        sea.run(60, tick -> {
            if (tick < 3) return false;
            helper.assertTrue(sea.level.getEntitiesOfClass(ItemEntity.class, new AABB(floor.above()).inflate(2)).stream().anyMatch(item -> item.getItem().has(Content.SOUL.get())), "the sparkling is lost");
            return true;
        });
    }

    /** They leave whoever burns alone. */
    @GameTest(template = "pad", timeoutTicks = 200)
    public static void sparklingsLikeBurningPlayers(GameTestHelper helper) {
        Sea sea = new Sea(helper, 14);
        sea.yard(12, 60, 60, 0, 0);
        ServerPlayer player = sea.player(3, Sea.YARD, 0);
        Sparkling sparkling = sea.add(Content.SPARKLING.get(), 0, Sea.YARD, 0);
        sea.run(150, tick -> {
            player.setHealth(player.getMaxHealth());
            if (tick < 60) {
                player.setRemainingFireTicks(100);
                helper.assertTrue(sparkling.getTarget() != player, "goes for somebody who burns");
                return false;
            }
            player.clearFire();
            return sparkling.getTarget() == player;
        });
    }
}

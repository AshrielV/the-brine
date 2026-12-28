package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalFlicker;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

import static thebrinetest.MetalTests.around;
import static thebrinetest.Sea.YARD;

/** Molten copper is molten copper, whichever mod it is from. Embers is not there at all, see {@link DevTest#COPPER}. */
@GameTestHolder("the_brine_fluids")
@PrefixGameTestTemplate(false)
public final class FluidTests {
    private FluidTests() {
    }

    @GameTest(template = "pad", timeoutTicks = 60)
    public static void tenBuckets(GameTestHelper helper) {
        Sea sea = new Sea(helper, 0);
        sea.yard(20, 60, 60, 0, 0);
        ServerPlayer player = sea.player(8, YARD, 0);
        Flicker fed = MetalTests.tame(sea, player, sea.add(Content.FLICKER.get(), 8, YARD, 2));
        for (int i = 0; i < 10; i++) MetalTests.use(player, fed, DevTest.COPPER_BUCKET.get());
        List<MetalBlaze> blazes = sea.level.getEntitiesOfClass(MetalBlaze.class, around(sea));
        helper.assertTrue(blazes.size() == 1 && blazes.get(0).metal() == Metal.COPPER, "ten buckets made " + blazes);
        sea.run(5, tick -> true);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void wildBath(GameTestHelper helper) {
        bathe(helper, 1, false);
    }

    @GameTest(template = "pad", timeoutTicks = 500)
    public static void petBath(GameTestHelper helper) {
        bathe(helper, 2, true);
    }

    @GameTest(template = "pad", timeoutTicks = 300)
    public static void lavaRelights(GameTestHelper helper) {
        relights(helper, 3, false);
    }

    @GameTest(template = "pad", timeoutTicks = 300)
    public static void metalRelights(GameTestHelper helper) {
        relights(helper, 4, true);
    }

    /** One that is out burns again after three seconds in there. It keeps its metal if it has one, and it belongs to the same as before. */
    private static void relights(GameTestHelper helper, int place, boolean inMetal) {
        Sea sea = new Sea(helper, place);
        sea.yard(20, 0, 0, 3, 2);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        if (inMetal) for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -2, -3), center.offset(3, -1, 3)))
            if (sea.level.getBlockState(pos).is(Blocks.LAVA)) sea.level.setBlock(pos, DevTest.COPPER_BLOCK.get().defaultBlockState(), 2);
        ServerPlayer player = sea.player(12, YARD, 0);
        player.setGameMode(GameType.SPECTATOR);
        Flicker wild = sea.add(Content.FLICKER.get(), -2, YARD - 1.5, 0), pet = sea.add(Content.FLICKER.get(), 2, YARD - 1.5, 0);
        Flicker tin = sea.add(Content.flicker(Metal.TIN), 0, YARD - 1.5, 2), dry = sea.add(Content.FLICKER.get(), -10, YARD, 0);
        Bond bond = new Bond(player.getUUID(), Bond.Order.STAY, pet.blockPosition(), 4, Optional.empty());
        pet.setData(Content.BOND, bond);
        for (Flicker flicker : List.of(wild, pet, tin, dry)) flicker.setDoused(true);
        sea.run(260, tick -> {
            List<Flicker> all = sea.level.getEntitiesOfClass(Flicker.class, around(sea));
            helper.assertTrue(all.size() == 4 && dry.isAlive() && dry.isDoused(), "one on land burns, or there are " + all.size());
            long lit = all.stream().filter(flicker -> !flicker.isDoused()).count();
            helper.assertTrue(tick > 50 || lit == 0, "lit after " + tick);
            helper.assertTrue(tick < 90 || lit == 3, lit + " are lit after " + tick);
            if (tick < 200) return false;
            helper.assertTrue(tin.isAlive() && tin.metal() == Metal.TIN && Bond.of(tin) == null, "another metal, or tame");
            List<Flicker> others = all.stream().filter(flicker -> flicker != dry && flicker != tin).toList();
            helper.assertTrue(others.stream().allMatch(flicker -> flicker.metal() == (inMetal ? Metal.COPPER : null)), "became " + others);
            helper.assertTrue(others.stream().filter(flicker -> Bond.of(flicker) == null).count() == 1 && others.stream().filter(flicker -> bond.equals(Bond.of(flicker))).count() == 1, "tamed one, or forgot about the owner");
            return true;
        });
    }

    private static void bathe(GameTestHelper helper, int place, boolean isPet) {
        helper.assertTrue(!ModList.get().isLoaded("embers"), "this is about games without Embers");
        Sea sea = new Sea(helper, place);
        sea.yard(20, 0, 0, 2, 2);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, -1, 2)))
            if (sea.level.getBlockState(pos).is(Blocks.LAVA)) sea.level.setBlock(pos, DevTest.COPPER_BLOCK.get().defaultBlockState(), 2);
        ServerPlayer player = sea.player(8, YARD, 0);
        Flicker flicker = sea.add(Content.FLICKER.get(), 0, YARD - 1.5, 0);
        if (isPet) MetalTests.tame(sea, player, flicker);
        sea.run(450, tick -> {
            List<MetalFlicker> all = sea.level.getEntitiesOfClass(MetalFlicker.class, around(sea));
            helper.assertTrue(all.stream().allMatch(one -> one.metal() == Metal.COPPER), "became " + all);
            return !all.isEmpty();
        });
    }
}

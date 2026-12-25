package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Climate;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.entity.Flicker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;

import static thebrinetest.Sea.YARD;

/** With Legendary Survival Overhaul its temperature decides who freezes. */
@GameTestHolder("the_brine_survival")
@PrefixGameTestTemplate(false)
public final class SurvivalTests {
    private SurvivalTests() {
    }

    /** One stands in the snow, which is cold by day and freezing in a snowfall at night, one in the snow next to a lot of lava, one where it is mild. */
    @GameTest(template = "pad", timeoutTicks = 2000)
    public static void feelsItsTemperature(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("legendarysurvivaloverhaul"), "Legendary Survival Overhaul is missing");
        Sea sea = new Sea(helper, 0);
        sea.yard(40, 0, 0, -1, 0);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        var biomes = sea.level.registryAccess().registryOrThrow(Registries.BIOME);
        FillBiomeCommand.fill(sea.level, center.offset(-40, -8, -16), center.offset(8, 8, 16), biomes.getHolderOrThrow(Biomes.SNOWY_PLAINS));
        FillBiomeCommand.fill(sea.level, center.offset(9, -8, -16), center.offset(40, 8, 16), biomes.getHolderOrThrow(Biomes.PLAINS));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-34, -1, -3), center.offset(-31, -1, 3))) sea.level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2 | 16);
        Flicker cold = sea.still(Content.FLICKER.get(), 0, YARD, 0), warmed = sea.still(Content.FLICKER.get(), -29.5, YARD, 0), mild = sea.still(Content.FLICKER.get(), 30, YARD, 0);
        Blaze blaze = sea.still(EntityType.BLAZE, 0, YARD, 5);
        sea.level.setDayTime(6000);
        sea.run(1100, tick -> {
            if (tick == 60 || tick == 460) {
                for (Flicker flicker : new Flicker[]{cold, warmed, mild}) {
                    DevTest.LOG.info("SURVIVAL {}: {} degrees, {}, shivers {}", sea.level.getBiome(flicker.blockPosition()).getRegisteredName(),
                            TemperatureUtil.getWorldTemperature(sea.level, flicker.blockPosition()), Climate.at(sea.level, flicker.blockPosition()), BlazeCooling.isShivering(flicker));
                }
                helper.assertTrue(BlazeCooling.isShivering(cold) && BlazeCooling.isShivering(blaze), "does not shiver");
                helper.assertTrue(!BlazeCooling.isShivering(mild), "shivers where it is mild");
            }
            if (tick == 400) {
                helper.assertTrue(cold.getHealth() == cold.getMaxHealth() && blaze.getHealth() == blaze.getMaxHealth(), "hurt by day");
                sea.level.setDayTime(18000);
                // Snow on two of them, rain on the third.
                sea.level.setWeatherParameters(0, 9999, true, false);
            }
            if (tick < 900) return false;
            DevTest.LOG.info("SURVIVAL health {} and {} in the cold, {} by the lava, {} where it is mild", cold.getHealth(), blaze.getHealth(), warmed.getHealth(), mild.getHealth());
            helper.assertTrue(cold.getHealth() < cold.getMaxHealth() && blaze.getHealth() < blaze.getMaxHealth(), "not hurt");
            helper.assertTrue(mild.getHealth() == mild.getMaxHealth() && warmed.getHealth() == warmed.getMaxHealth(), "hurt where it is warm");
            return true;
        });
    }
}

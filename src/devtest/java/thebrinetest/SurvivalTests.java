package thebrinetest;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Climate;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;
import sfiomn.legendarysurvivaloverhaul.api.wetness.WetnessUtil;
import sfiomn.legendarysurvivaloverhaul.registry.AttributeRegistry;
import sfiomn.legendarysurvivaloverhaul.util.AttachmentUtil;

import static thebrinetest.Sea.YARD;

/** With Legendary Survival Overhaul its temperature decides who freezes. */
@GameTestHolder("the_brine_survival")
@PrefixGameTestTemplate(false)
public final class SurvivalTests {
    private SurvivalTests() {
    }

    /** The stream of a copper blaze makes players wet if it is water, and dries them if it is lava. */
    @GameTest(template = "pad", timeoutTicks = 500)
    public static void waterStreamMakesWet(GameTestHelper helper) {
        Sea sea = new Sea(helper, 1);
        sea.yard(26, 60, 60, 0, 0);
        // Only one of them gets hit.
        ServerPlayer player = sea.player(6, YARD, 0), other = sea.player(6, YARD, 6);
        CopperBlaze blaze = CopperTests.fill(MetalTests.blaze(sea, Metal.COPPER, -1, 0), Fluids.WATER, 5);
        int[] wet = {-1};
        sea.run(450, tick -> {
            if (tick == 70) sea.hit(player, blaze);
            player.setHealth(20);
            other.setHealth(20);
            int now = AttachmentUtil.getWetnessAttachment(player).getWetness(), dry = AttachmentUtil.getWetnessAttachment(other).getWetness();
            helper.assertTrue(tick >= 70 || now == 0, "wet before");
            helper.assertTrue(dry == 0, "the other one is wet");
            if (wet[0] < 0) {
                if (now < 40) return false;
                DevTest.LOG.info("SURVIVAL the stream made a player {} wet by tick {}, active {}, in water {}", now, tick, WetnessUtil.isWetnessActive(player), player.isInWater());
                wet[0] = now;
                CopperTests.fill(blaze, Fluids.LAVA, 5);
                return false;
            }
            if (now >= wet[0] - 20) return false;
            DevTest.LOG.info("SURVIVAL and lava dried them to {} by tick {}, on fire {}", now, tick, player.isOnFire());
            helper.assertTrue(player.isOnFire(), "does not burn");
            return true;
        });
    }

    /** It turns absorption into shield hearts, a whole one each time, so the aura of a gold blaze must not count on that effect. */
    @GameTest(template = "pad", timeoutTicks = 100)
    public static void goldGivesShieldHearts(GameTestHelper helper) {
        Sea sea = new Sea(helper, 9);
        ServerPlayer player = sea.player(0, YARD, 0), other = sea.player(3, YARD, 0);
        helper.assertTrue(Climate.shield(player) == 0, "no shield hearts: " + Climate.shield(player));
        for (int i = 0; i < 4; i++) other.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 2400, 2));
        DevTest.LOG.info("SURVIVAL four times absorption: {} shield, {} absorption", Climate.shield(other), other.getAbsorptionAmount());
        helper.assertTrue(Climate.shield(other) == 8, "no longer does that: " + Climate.shield(other));
        for (int i = 1; i <= 30; i++) {
            io.github.ashrielv.thebrine.metal.GoldAura.gild(sea.level, player, false, true, null);
            helper.assertTrue(Climate.shield(player) == Math.min(i, 12), "%s half hearts after %s".formatted(Climate.shield(player), i));
        }
        io.github.ashrielv.thebrine.metal.GoldAura.gild(sea.level, player, false, false, null);
        helper.assertTrue(Climate.shield(player) == 12 && player.getAbsorptionAmount() == 0, "more than 6 hearts");
        io.github.ashrielv.thebrine.metal.GoldAura.gild(sea.level, player, true, true, null);
        DevTest.LOG.info("SURVIVAL gold: {} shield with fuel", Climate.shield(player));
        helper.assertTrue(Climate.shield(player) == 20, "not all that it allows: " + Climate.shield(player));
        helper.succeed();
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

    /** What it tells players about their clothes counts for blazes as well: a leather cap is warm, an iron helmet is not. */
    @GameTest(template = "pad", timeoutTicks = 1500)
    public static void warmHats(GameTestHelper helper) {
        Sea sea = new Sea(helper, 2);
        sea.yard(16, 60, 60, 0, 0);
        BlockPos center = BlockPos.containing(sea.origin).above(YARD);
        FillBiomeCommand.fill(sea.level, center.offset(-16, -8, -16), center.offset(16, 8, 16), sea.level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.FROZEN_PEAKS));
        ServerPlayer owner = sea.player(8, YARD, 0);
        Blaze capped = sea.still(EntityType.BLAZE, 0, YARD, 0), helmet = sea.still(EntityType.BLAZE, 0, YARD, 4), warmed = sea.still(EntityType.BLAZE, 0, YARD, -4);
        for (Blaze blaze : new Blaze[]{capped, helmet, warmed}) PylonTests.give(owner, blaze);
        MetalTests.use(owner, capped, Items.LEATHER_HELMET);
        MetalTests.use(owner, helmet, Items.IRON_HELMET);
        // Only its attribute tells that this one is warm.
        ItemStack lined = new ItemStack(Items.GOLDEN_HELMET);
        lined.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(AttributeRegistry.COLD_RESISTANCE, new AttributeModifier(ResourceLocation.parse("the_brine:test"), 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD).build());
        warmed.setItemSlot(EquipmentSlot.HEAD, lined);
        helper.assertTrue(Climate.warms(new ItemStack(Items.LEATHER_HELMET), capped) && !Climate.warms(new ItemStack(Items.IRON_HELMET), capped), "leather is not warm, or iron is");
        sea.run(1300, tick -> {
            owner.setHealth(20);
            helper.assertTrue(capped.getTicksFrozen() == 0 && warmed.getTicksFrozen() == 0, "cold with a warm hat");
            if (tick < 900 && helmet.getHealth() == helmet.getMaxHealth()) return false;
            DevTest.LOG.info("SURVIVAL hats after {}: {} with leather, {} with iron, {} with a lining", tick, capped.getHealth(), helmet.getHealth(), warmed.getHealth());
            helper.assertTrue(helmet.getHealth() < helmet.getMaxHealth() && capped.getHealth() == capped.getMaxHealth() && warmed.getHealth() == warmed.getMaxHealth(), "the wrong one is cold");
            return true;
        });
    }
}

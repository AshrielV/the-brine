package io.github.ashrielv.thebrine.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;
import sfiomn.legendarysurvivaloverhaul.registry.AttributeRegistry;
import sfiomn.legendarysurvivaloverhaul.util.AttachmentUtil;
import sfiomn.legendarysurvivaloverhaul.config.Config;
import net.minecraft.world.entity.player.Player;

/** How cold a place is: what Legendary Survival Overhaul says if it is installed, else it is freezing wherever snow would fall. */
public enum Climate {
    MILD, COLD, FREEZING;

    private static final boolean SURVIVAL_OVERHAUL = ModList.get().isLoaded("legendarysurvivaloverhaul");

    public static Climate at(Level level, BlockPos pos) {
        if (SURVIVAL_OVERHAUL) return SurvivalOverhaul.at(level, pos);
        return level.canSeeSky(pos) && level.getBiome(pos).value().coldEnoughToSnow(pos) ? FREEZING : MILD;
    }

    /** Whether this protects whoever wears it from the cold of Legendary Survival Overhaul. */
    public static boolean warms(ItemStack stack, LivingEntity wearer) {
        return SURVIVAL_OVERHAUL && SurvivalOverhaul.warms(stack, wearer);
    }

    /** The shield hearts that Legendary Survival Overhaul gives players instead of golden ones, in half hearts, or less than 0 if this one gets those of the game. */
    public static float shield(LivingEntity one) {
        return SURVIVAL_OVERHAUL && one instanceof Player player ? SurvivalOverhaul.shield(player) : -1;
    }

    /** Only if they have any. There is a limit to them in its config, which is 10 hearts unless somebody changes it. */
    public static void setShield(LivingEntity one, float shield) {
        if (SURVIVAL_OVERHAUL && one instanceof Player player) SurvivalOverhaul.setShield(player, shield);
    }

    /** Only loaded while that mod is there. */
    private static final class SurvivalOverhaul {
        static float shield(Player player) {
            return Config.Baked.healthOverhaulEnabled && Config.Baked.absorptionEffectOverride ? AttachmentUtil.getHealthAttachment(player).getShieldHealth() : -1;
        }

        static void setShield(Player player, float shield) {
            AttachmentUtil.getHealthAttachment(player).setShieldHealth(shield);
        }

        /** What it tells players about their clothes: how much cold these keep out, and how warm they are on their own. */
        static boolean warms(ItemStack stack, LivingEntity wearer) {
            for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) if (warms(entry.attribute(), entry.modifier())) return true;
            return Curio.LOADED && Curio.anyAttribute(stack, wearer, SurvivalOverhaul::warms);
        }

        private static boolean warms(Holder<Attribute> attribute, AttributeModifier modifier) {
            return modifier.amount() > 0 && (attribute.is(AttributeRegistry.COLD_RESISTANCE) || attribute.is(AttributeRegistry.THERMAL_RESISTANCE) || attribute.is(AttributeRegistry.HEATING_TEMPERATURE));
        }

        /** It is freezing where players would get frostbite. Biome, time of day, weather, season, and fires and lava nearby all count. */
        static Climate at(Level level, BlockPos pos) {
            return switch (TemperatureUtil.getTemperatureEnum(TemperatureUtil.getWorldTemperature(level, pos))) {
                case FROSTBITE -> FREEZING;
                case COLD -> COLD;
                default -> MILD;
            };
        }
    }
}

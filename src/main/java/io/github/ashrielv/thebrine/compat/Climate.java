package io.github.ashrielv.thebrine.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;

/** How cold a place is: what Legendary Survival Overhaul says if it is installed, else it is freezing wherever snow would fall. */
public enum Climate {
    MILD, COLD, FREEZING;

    private static final boolean SURVIVAL_OVERHAUL = ModList.get().isLoaded("legendarysurvivaloverhaul");

    public static Climate at(Level level, BlockPos pos) {
        if (SURVIVAL_OVERHAUL) return SurvivalOverhaul.at(level, pos);
        return level.canSeeSky(pos) && level.getBiome(pos).value().coldEnoughToSnow(pos) ? FREEZING : MILD;
    }

    /** Only loaded while that mod is there. */
    private static final class SurvivalOverhaul {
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

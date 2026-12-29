package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import io.github.ashrielv.thebrine.metal.Reactor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** What uranium pylons are attached to. Basins and boilers in there are as hot as if there was one more blaze burner below them. */
public final class HeatedBlocks {
    /** As hot as a boiler can get. */
    private static final int HOTTEST = 18;
    /** The block behind each pylon that is at work. Only servers have any. */
    private static final Map<Level, Map<BlockPos, BlockPos>> ALL = new WeakHashMap<>();

    private HeatedBlocks() {
    }

    /** @param block what the pylon is attached to */
    static void set(Level level, BlockPos pylon, BlockPos block, boolean hot) {
        Map<BlockPos, BlockPos> here = ALL.computeIfAbsent(level, one -> new HashMap<>());
        boolean news = hot ? !block.equals(here.put(pylon.immutable(), block.immutable())) : here.remove(pylon) != null;
        if (!level.isLoaded(block)) return;
        BlockEntity entity = level.getBlockEntity(block);
        // The basin looks at its recipes again only if something has changed, but the boiler has to know if it is a new one.
        if (entity instanceof BasinBlockEntity basin && news) basin.notifyChangeOfContents();
        if (entity instanceof FluidTankBlockEntity tank) tank.updateBoilerTemperature();
    }

    /** Some of them may have been unloaded since. */
    private static boolean isHot(Level level, BlockPos pylon) {
        return level.isLoaded(pylon) && Reactor.isHot(level, pylon);
    }

    private static Map<BlockPos, BlockPos> in(Level level) {
        Map<BlockPos, BlockPos> here = ALL.get(level);
        if (here == null || here.isEmpty()) return Map.of();
        here.keySet().removeIf(pylon -> !isHot(level, pylon));
        return here;
    }

    /** How hot a basin is that would be this hot otherwise. */
    public static HeatLevel basin(BasinBlockEntity basin, HeatLevel usual) {
        Level level = basin.getLevel();
        if (level == null || level.isClientSide || usual.isAtLeast(HeatLevel.KINDLED) || !in(level).containsValue(basin.getBlockPos())) return usual;
        return HeatLevel.KINDLED;
    }

    /**
     * A boiler finds out how hot it is.
     *
     * @param usual does that without any pylons, and returns whether something has changed
     */
    public static boolean boiler(BoilerData boiler, FluidTankBlockEntity controller, BooleanSupplier usual) {
        int active = boiler.activeHeat, more = 0;
        boolean passive = boiler.passiveHeat, changed = usual.getAsBoolean();
        Level level = controller.getLevel();
        if (level == null || level.isClientSide) return changed;
        for (BlockPos block : in(level).values())
            if (level.isLoaded(block) && level.getBlockEntity(block) instanceof FluidTankBlockEntity tank && tank.getControllerBE() == controller) more++;
        if (more == 0) return changed;
        boiler.activeHeat = Math.max(boiler.activeHeat, Math.min(boiler.activeHeat + more, HOTTEST));
        boiler.passiveHeat = false;
        return active != boiler.activeHeat || passive;
    }
}

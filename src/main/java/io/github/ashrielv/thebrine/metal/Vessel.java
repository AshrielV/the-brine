package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.Jars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Blocks that hold fluids, seen from outside. Most of them are the same from everywhere, but some have another tank on each of their sides,
 * such as the mixer centrifuge of Embers, and each fluid should stay in its own.
 */
public final class Vessel {
    /**
     * A tank, or several of them that somebody reaches from the same side.
     *
     * @param side  the first side that it can be reached from, or null if the block does not care about sides
     * @param alone whether that is the only one, and there is something else behind the others
     */
    public record Tap(@Nullable Direction side, boolean alone, IFluidHandler tank) {
    }

    /** Where a fluid goes, and how much of it there is room for. That may be nothing for now, if this is where it belongs but it is full. */
    public record Inlet(Tap tap, int room) {
        int fill(FluidStack fluid) {
            return this.room <= 0 ? 0 : this.tap.tank.fill(fluid.copyWithAmount(Math.min(this.room, fluid.getAmount())), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private Vessel() {
    }

    /** Also on clients. */
    public static boolean isOne(Level level, BlockPos pos) {
        return !taps(level, pos).isEmpty();
    }

    static List<Tap> taps(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return List.of();
        List<Tap> taps = new ArrayList<>(1);
        for (Direction side : Direction.values()) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
            if (tank == null) continue;
            int same = -1;
            for (int i = 0; i < taps.size(); i++) if (taps.get(i).tank == tank) same = i;
            if (same < 0) taps.add(new Tap(side, true, tank));
            else if (taps.get(same).alone) taps.set(same, new Tap(taps.get(same).side, false, tank));
            // Cauldrons are no different from any other side, but always make up a new tank.
            if (level.getBlockEntity(pos) == null) break;
        }
        if (taps.size() == 1) taps.set(0, new Tap(taps.getFirst().side, false, taps.getFirst().tank));
        // What has nothing on its sides may still have something for those who do not care. Others show more in this way than they give away.
        if (taps.isEmpty()) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank == null) tank = Jars.tank(level.getBlockEntity(pos));
            if (tank != null) taps.add(new Tap(null, false, tank));
        }
        return taps;
    }

    /**
     * Where this much of a fluid should go: to where there already is some of it, even if that is full, or to where it has gone the last time,
     * or to somewhere that is not meant for another one. Never to several places, since that would leave nothing for the others.
     *
     * @param usual where it has gone the last time
     * @param taken whether something else usually goes there
     * @return null if it does not go in there at all
     */
    @Nullable
    static Inlet inlet(List<Tap> taps, FluidStack fluid, @Nullable Direction usual, Predicate<Direction> taken) {
        Inlet full = null;
        for (Tap tap : taps) {
            int tanks = tap.tank.getTanks(), space = 0;
            boolean there = false;
            for (int i = 0; i < tanks; i++) {
                FluidStack held = tap.tank.getFluidInTank(i);
                if (held.isEmpty() || !FluidStack.isSameFluidSameComponents(held, fluid)) continue;
                there = true;
                space += Math.max(0, tap.tank.getTankCapacity(i) - held.getAmount());
            }
            if (!there) continue;
            int room = room(tap, fluid, tanks > 1 ? space : Integer.MAX_VALUE);
            if (room > 0) return new Inlet(tap, room);
            // One that has space left but does not take any is only there to take something out.
            if (space == 0) full = new Inlet(tap, 0);
        }
        if (full != null) return full;
        Inlet other = null, last = null;
        for (Tap tap : taps) {
            int room = room(tap, fluid, first(tap, fluid));
            if (room <= 0) continue;
            Inlet inlet = new Inlet(tap, room);
            if (tap.side != null && tap.side == usual) return inlet;
            if (tap.side != null && taken.test(tap.side)) last = last == null ? inlet : last;
            else if (other == null) other = inlet;
        }
        return other != null ? other : last;
    }

    /** What the first empty tank holds, if there are several. */
    private static int first(Tap tap, FluidStack fluid) {
        int tanks = tap.tank.getTanks();
        if (tanks > 1) for (int i = 0; i < tanks; i++) if (tap.tank.getFluidInTank(i).isEmpty() && tap.tank.isFluidValid(i, fluid)) return tap.tank.getTankCapacity(i);
        return Integer.MAX_VALUE;
    }

    private static int room(Tap tap, FluidStack fluid, int most) {
        int amount = Math.min(fluid.getAmount(), most);
        return amount <= 0 ? 0 : Math.min(amount, tap.tank.fill(fluid.copyWithAmount(amount), IFluidHandler.FluidAction.SIMULATE));
    }
}

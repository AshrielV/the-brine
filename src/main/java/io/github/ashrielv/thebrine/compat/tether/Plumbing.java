package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The pipes of Create at one end of a tether. They do not know that they go on behind that, as this may be on another sub-level, so it finds everything that they lead to. */
final class Plumbing implements IFluidHandler {
    /** How many pipes it follows. */
    private static final int MOST = 128;

    private final ServerLevel level;
    private final BlockPos start;
    /** Where the tether is, seen from the first pipe. */
    private final Direction back;

    private Plumbing(ServerLevel level, BlockPos start, Direction back) {
        this.level = level;
        this.start = start;
        this.back = back;
    }

    /** What takes fluids there, or gives them, or null if nothing does. */
    @Nullable
    static IFluidHandler at(ServerLevel level, BlockPos pos, Direction side) {
        IFluidHandler there = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (there != null) return there;
        FluidTransportBehaviour pipe = FluidPropagator.getPipe(level, pos);
        BlockState state = level.getBlockState(pos);
        // Common pipes can bend to every side, all the others only have two ends.
        return pipe != null && (FluidPipeBlock.isPipe(state) || pipe.canHaveFlowToward(state, side)) ? new Plumbing(level, pos, side) : null;
    }

    /** Bends the pipe there to this side, if it is a common one, so that everybody can see where it goes on. */
    static void open(ServerLevel level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (!FluidPipeBlock.isPipe(state) || state.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(side))) return;
        BlockState open = state.setValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(side), true);
        int real = 0;
        for (Direction way : Direction.values()) {
            if (!state.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(way))) continue;
            BlockPos near = pos.relative(way);
            // One that only leads to a single thing has a loose end on the other side.
            if (FluidPipeBlock.canConnectTo(level, near, level.getBlockState(near), way)) real++;
            else open = open.setValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(way), false);
        }
        // With a pump of its own everything would run out there.
        if (real > 0 && new Plumbing(level, pos, side).follow(null, null)) level.setBlock(pos, open, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /**
     * Goes through all of the pipes.
     *
     * @param fluid what should get through, as some pipes are choosy, or null for anything
     * @param ends  gets everything at their ends
     * @return whether there is no pump
     */
    private boolean follow(@Nullable FluidStack fluid, @Nullable List<IFluidHandler> ends) {
        boolean calm = true;
        Set<BlockPos> seen = new HashSet<>(Set.of(this.start));
        Deque<BlockPos> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            BlockState state = this.level.getBlockState(pos);
            FluidTransportBehaviour pipe = FluidPropagator.getPipe(this.level, pos);
            if (pipe == null) continue;
            calm &= !PumpBlock.isPump(state);
            for (Direction side : Direction.values()) {
                if (pos.equals(this.start) && side == this.back || !pipe.canHaveFlowToward(state, side) || fluid != null && !pipe.canPullFluidFrom(fluid, state, side)) continue;
                BlockPos near = pos.relative(side);
                FluidTransportBehaviour next = FluidPropagator.getPipe(this.level, near);
                if (next != null) {
                    if (seen.size() < MOST && next.canHaveFlowToward(this.level.getBlockState(near), side.getOpposite()) && seen.add(near)) open.add(near);
                    continue;
                }
                IFluidHandler end = ends == null ? null : this.level.getCapability(Capabilities.FluidHandler.BLOCK, near, side.getOpposite());
                if (end != null) ends.add(end);
            }
        }
        return calm;
    }

    private List<IFluidHandler> ends(@Nullable FluidStack fluid) {
        List<IFluidHandler> ends = new ArrayList<>();
        this.follow(fluid, ends);
        return ends;
    }

    /** One of the tanks at the ends, counted all together. */
    private record Tank(IFluidHandler end, int index) {
    }

    @Nullable
    private Tank tank(int index) {
        for (IFluidHandler end : this.ends(null)) {
            if (index < end.getTanks()) return new Tank(end, index);
            index -= end.getTanks();
        }
        return null;
    }

    @Override
    public int getTanks() {
        return this.ends(null).stream().mapToInt(IFluidHandler::getTanks).sum();
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        Tank tank = this.tank(index);
        return tank == null ? FluidStack.EMPTY : tank.end.getFluidInTank(tank.index);
    }

    @Override
    public int getTankCapacity(int index) {
        Tank tank = this.tank(index);
        return tank == null ? 0 : tank.end.getTankCapacity(tank.index);
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        Tank tank = this.tank(index);
        return tank != null && tank.end.isFluidValid(tank.index, stack);
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        int filled = 0;
        for (IFluidHandler end : this.ends(stack)) {
            if (filled >= stack.getAmount()) break;
            filled += end.fill(stack.copyWithAmount(stack.getAmount() - filled), action);
        }
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        int drained = 0;
        for (IFluidHandler end : this.ends(stack)) {
            if (drained >= stack.getAmount()) break;
            drained += end.drain(stack.copyWithAmount(stack.getAmount() - drained), action).getAmount();
        }
        return stack.copyWithAmount(drained);
    }

    /** Only out of the first one that has something, as nobody could hold two kinds at once. */
    @Override
    public FluidStack drain(int amount, FluidAction action) {
        for (IFluidHandler end : this.ends(null)) {
            FluidStack some = end.drain(amount, FluidAction.SIMULATE);
            if (some.isEmpty()) continue;
            FluidStack through = this.drain(some, FluidAction.SIMULATE);
            if (!through.isEmpty()) return action.simulate() ? through : this.drain(some, action);
        }
        return FluidStack.EMPTY;
    }
}

package io.github.ashrielv.thebrine.compat.tether;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Supplier;

/** Nothing stays in a tether. Whatever comes in at its bottom is at once in the block that it carries, and the other way round. */
final class Passage implements IFluidHandler {
    private final Supplier<@Nullable IFluidHandler> goal;
    private final Witness moved;
    /** There may be a tether on top of another one, but it never ends. */
    private boolean busy;

    /** Hears of everything that goes through it. */
    interface Witness {
        /** @param there whether it goes to the goal, and does not come from there */
        void see(FluidStack some, boolean there);
    }

    Passage(Supplier<@Nullable IFluidHandler> goal, Witness moved) {
        this.goal = goal;
        this.moved = moved;
    }

    private <T> T ask(T nothing, Function<IFluidHandler, T> question) {
        if (this.busy) return nothing;
        this.busy = true;
        try {
            IFluidHandler goal = this.goal.get();
            return goal == null ? nothing : question.apply(goal);
        } finally {
            this.busy = false;
        }
    }

    private FluidStack note(FluidStack some, boolean there, FluidAction action) {
        if (action.execute() && !some.isEmpty()) this.moved.see(some, there);
        return some;
    }

    @Override
    public int getTanks() {
        return this.ask(0, IFluidHandler::getTanks);
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return this.ask(FluidStack.EMPTY, goal -> tank < goal.getTanks() ? goal.getFluidInTank(tank) : FluidStack.EMPTY);
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.ask(0, goal -> tank < goal.getTanks() ? goal.getTankCapacity(tank) : 0);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return this.ask(false, goal -> tank < goal.getTanks() && goal.isFluidValid(tank, stack));
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        int filled = this.ask(0, goal -> goal.fill(stack, action));
        if (filled > 0) this.note(stack.copyWithAmount(filled), true, action);
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return this.note(this.ask(FluidStack.EMPTY, goal -> goal.drain(stack, action)), false, action);
    }

    @Override
    public FluidStack drain(int amount, FluidAction action) {
        return this.note(this.ask(FluidStack.EMPTY, goal -> goal.drain(amount, action)), false, action);
    }
}

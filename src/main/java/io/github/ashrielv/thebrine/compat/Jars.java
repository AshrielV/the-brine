package io.github.ashrielv.thebrine.compat;

import net.mehvahdjukaar.moonlight.api.block.ISoftFluidTankProvider;
import net.mehvahdjukaar.moonlight.api.fluids.SoftFluidStack;
import net.mehvahdjukaar.moonlight.api.fluids.SoftFluidTank;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** The jars of Supplementaries, and whatever else has a tank of Moonlight in it. Those count in bottles, and other mods cannot see what is in there. */
public final class Jars {
    private static final boolean LOADED = ModList.get().isLoaded("moonlight");
    /** What a bottle holds, in mB. */
    private static final int BOTTLE = 250;

    private Jars() {
    }

    /** The tank in this block, or null if there is none, or something else in it. */
    @Nullable
    public static IFluidHandler tank(@Nullable BlockEntity entity) {
        return LOADED && entity != null && entity.getLevel() != null ? Moonlight.tank(entity) : null;
    }

    /** Only ever loaded together with the mod. */
    private static final class Moonlight {
        @Nullable
        static IFluidHandler tank(BlockEntity entity) {
            if (!(entity instanceof ISoftFluidTankProvider jar) || !jar.canInteractWithSoftFluidTank() || jar.getSoftFluidTank() == null) return null;
            return new Jar(entity, jar.getSoftFluidTank(), entity.getLevel().registryAccess());
        }
    }

    /** Only takes and gives what is still the same after going there and back. */
    private record Jar(BlockEntity entity, SoftFluidTank tank, HolderLookup.Provider registries) implements IFluidHandler {
        private static FluidStack outside(SoftFluidStack fluid) {
            FluidStack stack = fluid.isEmpty() ? FluidStack.EMPTY : new FluidStack(fluid.getVanillaFluid(), fluid.getCount() * BOTTLE);
            if (!stack.isEmpty()) fluid.copyComponentsTo(stack);
            return stack;
        }

        private SoftFluidStack inside(FluidStack fluid) {
            return SoftFluidStack.fromFluid(fluid.getFluid(), fluid.getAmount() / BOTTLE, fluid.getComponentsPatch(), this.registries);
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return outside(this.tank.getFluid());
        }

        @Override
        public int getTankCapacity(int tank) {
            return this.tank.getCapacity() * BOTTLE;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return FluidStack.isSameFluidSameComponents(stack, outside(this.inside(stack.copyWithAmount(BOTTLE))));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !this.isFluidValid(0, resource)) return 0;
            SoftFluidStack more = this.inside(resource);
            int bottles = more.isEmpty() ? 0 : this.tank.addFluid(more, action.simulate());
            if (bottles > 0 && action.execute()) this.entity.setChanged();
            return bottles * BOTTLE;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(resource, this.getFluidInTank(0)) ? this.drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            if (amount < BOTTLE || this.tank.isEmpty() || !this.inside(this.getFluidInTank(0)).isSameFluidSameComponents(this.tank.getFluid())) return FluidStack.EMPTY;
            FluidStack drained = outside(this.tank.removeFluid(amount / BOTTLE, action.simulate()));
            if (!drained.isEmpty() && action.execute()) this.entity.setChanged();
            return drained;
        }
    }
}

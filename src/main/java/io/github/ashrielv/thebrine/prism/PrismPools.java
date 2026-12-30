package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** The fluids that the blaze in a prism uses up, like the items in its {@link PrismStore}: it decides what gets in, and nobody else gets anything out again. */
public final class PrismPools {
    private final PrismEntity entity;
    private final List<FluidStack> pools = new ArrayList<>();

    PrismPools(PrismEntity entity) {
        this.entity = entity;
    }

    /** All there is. Nobody may change these. */
    public List<FluidStack> all() {
        return Collections.unmodifiableList(this.pools);
    }

    public int count(Predicate<FluidStack> which) {
        return this.pools.stream().filter(which).mapToInt(FluidStack::getAmount).sum();
    }

    /** Takes out this much of them, or as much as there is. Returns how much that was. */
    public int take(Predicate<FluidStack> which, int amount) {
        int taken = 0;
        for (FluidStack pool : this.pools) {
            if (taken >= amount || !which.test(pool)) continue;
            int some = Math.min(pool.getAmount(), amount - taken);
            pool.shrink(some);
            taken += some;
        }
        if (taken > 0) this.change();
        return taken;
    }

    /** Puts it in there, no matter what the blaze thinks of it. */
    public void add(FluidStack fluid) {
        if (fluid.isEmpty()) return;
        FluidStack there = this.pools.stream().filter(pool -> FluidStack.isSameFluidSameComponents(pool, fluid)).findFirst().orElse(null);
        if (there == null) this.pools.add(fluid.copy());
        else there.grow(fluid.getAmount());
        this.change();
    }

    /** Returns how much of it gets in. */
    int fill(FluidStack fluid, boolean simulate) {
        Pylon pylon = this.entity.pylon();
        int room = fluid.isEmpty() || pylon == null || !(pylon.power() instanceof PrismPower power) ? 0 : Math.min(power.room(fluid, this), fluid.getAmount());
        if (room > 0 && !simulate) this.add(fluid.copyWithAmount(room));
        return Math.max(room, 0);
    }

    void clear() {
        this.pools.clear();
    }

    private void change() {
        this.pools.removeIf(FluidStack::isEmpty);
        this.entity.tell();
    }

    ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FluidStack pool : this.pools) list.add(pool.save(registries));
        return list;
    }

    void load(ListTag list, HolderLookup.Provider registries) {
        this.pools.clear();
        for (Tag tag : list) {
            FluidStack fluid = FluidStack.parseOptional(registries, (CompoundTag) tag);
            if (!fluid.isEmpty()) this.pools.add(fluid);
        }
    }
}

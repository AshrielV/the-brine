package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The fluid that a copper blaze carries around. One kind at a time. Buckets and the like can fill and empty it. */
final class Tank implements IFluidHandler {
    /** What it keeps count in: the stream uses up one of these in every tick, and so half a bucket in a second. */
    static final int BUCKET = 40, FULL = 10 * BUCKET;
    /** One of these in the unit that everybody else uses. */
    private static final int UNIT = FluidType.BUCKET_VOLUME / BUCKET;

    private final Mob mob;
    private final EntityDataAccessor<Integer> fluid, amount;

    Tank(Mob mob, EntityDataAccessor<Integer> fluid, EntityDataAccessor<Integer> amount) {
        this.mob = mob;
        this.fluid = fluid;
        this.amount = amount;
    }

    /** What is in it, which is nothing while it is empty. */
    Fluid fluid() {
        return this.amount() > 0 ? BuiltInRegistries.FLUID.byId(this.mob.getEntityData().get(this.fluid)) : Fluids.EMPTY;
    }

    int amount() {
        return this.mob.getEntityData().get(this.amount);
    }

    void set(Fluid fluid, int amount) {
        this.mob.getEntityData().set(this.fluid, BuiltInRegistries.FLUID.getId(fluid));
        this.mob.getEntityData().set(this.amount, fluid == Fluids.EMPTY ? 0 : Math.clamp(amount, 0, FULL));
    }

    boolean takes(Fluid fluid) {
        return fluid != Fluids.EMPTY && this.amount() <= FULL - BUCKET && (this.amount() == 0 || this.fluid() == fluid);
    }

    void fill(Fluid fluid) {
        this.set(fluid, this.amount() + BUCKET);
    }

    void drain() {
        this.set(this.fluid(), this.amount() - 1);
    }

    /** Whether there is such a thing as standing in this fluid. Some only exist in buckets and machines. */
    static boolean isInWorld(Fluid fluid) {
        return !fluid.defaultFluidState().createLegacyBlock().isAir();
    }

    // For those who bring a bucket

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return this.amount() == 0 ? FluidStack.EMPTY : new FluidStack(this.fluid(), this.amount() * UNIT);
    }

    @Override
    public int getTankCapacity(int tank) {
        return FULL * UNIT;
    }

    /** It would forget everything about a fluid except which one it is. */
    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && stack.isComponentsPatchEmpty();
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        if (!this.isFluidValid(0, stack) || this.amount() > 0 && !stack.is(this.fluid())) return 0;
        int filled = Math.min(stack.getAmount() / UNIT, FULL - this.amount());
        if (filled > 0 && action.execute()) this.set(stack.getFluid(), this.amount() + filled);
        return filled * UNIT;
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return FluidStack.isSameFluidSameComponents(stack, this.getFluidInTank(0)) ? this.drain(stack.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int most, FluidAction action) {
        int drained = Math.min(most / UNIT, this.amount());
        if (drained <= 0) return FluidStack.EMPTY;
        FluidStack stack = new FluidStack(this.fluid(), drained * UNIT);
        if (action.execute()) this.set(this.fluid(), this.amount() - drained);
        return stack;
    }

    void save(CompoundTag tag) {
        if (this.amount() == 0) return;
        tag.putString("Fluid", BuiltInRegistries.FLUID.getKey(this.fluid()).toString());
        tag.putInt("FluidAmount", this.amount());
    }

    void load(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Fluid"));
        this.set(id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id), tag.getInt("FluidAmount"));
    }
}

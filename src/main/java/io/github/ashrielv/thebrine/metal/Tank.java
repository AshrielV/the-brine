package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** The fluid that a copper blaze carries around. One kind at a time. */
final class Tank {
    /** What it keeps count in: the stream uses up one of these in every tick, and so half a bucket in a second. */
    static final int BUCKET = 40, FULL = 10 * BUCKET;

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

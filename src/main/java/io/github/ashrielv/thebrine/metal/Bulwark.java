package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** Holds a single wall of force in front of the nozzle, as many blocks away as the signal is strong. It is a {@link Bastion} of which there is nothing but that wall. */
public final class Bulwark extends PrismPower {
    private final Bastion shield;
    // Only on clients.
    private final Fade shown = new Fade(0.1F, 0);

    public Bulwark(Pylon pylon) {
        super(pylon);
        this.shield = new Bastion(pylon, true);
    }

    public Bastion shield() {
        return this.shield;
    }

    public void setMode(Bastion.Mode mode) {
        this.shield.setMode(mode);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!this.isSignaled()) return this.pause(level, true);
        if (this.ticks < 0) {
            this.ticks = 0;
            this.spread();
        }
        this.shield.setDistance(this.signal() * this.might());
        return this.shield.work(level, fueled);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.shield.pause(level, free);
        return super.pause(level, free);
    }

    @Override
    public void end(ServerLevel level) {
        this.shield.end(level);
    }

    @Override
    public boolean takeNews() {
        // Both have to be asked.
        return super.takeNews() | this.shield.takeNews();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        this.shield.save(tag, registries);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.shield.load(tag, registries);
    }

    // Looks

    /** From 0 to 1. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        this.shield.write(buffer);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.shield.read(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.shown.tick(this.ticks >= 0 ? 1 : 0);
        this.shield.watch(fueled);
    }

    @Override
    public AABB extent() {
        return super.extent().minmax(this.shield.extent());
    }
}

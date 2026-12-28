package io.github.ashrielv.thebrine.pet;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** What the blaze in a pylon does for a living. Servers decide, and clients hear about all of it that can be seen. */
public interface PylonJob {
    /** Every tick on servers. Returns whether it is busy, which keeps the cage open. */
    boolean work(ServerLevel level, boolean fueled);

    /** Every tick on servers instead of the above while there is something on top of the pylon. */
    void pause(ServerLevel level);

    /** The pylon is gone, or whoever was in it. */
    default void end(ServerLevel level) {
    }

    /** Whether there is something new to see since the last time that somebody has asked. */
    boolean takeNews();

    void write(RegistryFriendlyByteBuf buffer);

    void read(RegistryFriendlyByteBuf buffer);

    /** Every tick on clients. */
    void watch(boolean fueled);

    /** All that can be seen of it, seen from the corner of the block. */
    AABB extent();

    default void save(CompoundTag tag, HolderLookup.Provider registries) {
    }

    default void load(CompoundTag tag, HolderLookup.Provider registries) {
    }
}

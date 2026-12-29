package io.github.ashrielv.thebrine.pet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/** What the blaze in a pylon does for a living. Servers decide, and clients hear about all of it that can be seen. */
public interface PylonJob {
    /** Every tick on servers. Returns whether it is busy, which keeps the cage open. */
    boolean work(ServerLevel level, boolean fueled);

    /**
     * Every tick on servers instead of the above while it must not work. Returns whether it is still busy with coming to an end, which keeps the cage open.
     *
     * @param free whether there is only air at the top of the pylon, so that all it lacks is a redstone signal
     */
    boolean pause(ServerLevel level, boolean free);

    /** Somebody clicks on the pylon with this hand. Returns whether that has done something. */
    default boolean use(Player player, InteractionHand hand) {
        return false;
    }

    /** The pylon is gone, or whoever was in it. */
    default void end(ServerLevel level) {
    }

    /** Somebody has a copy of all that it carries, such as Sable, which moves the pylon elsewhere. */
    default void forgetLoads() {
    }

    /** The pylon has been turned, together with everything around it. Hands over how a place seen from the pylon has moved. */
    default void turn(UnaryOperator<BlockPos> turned) {
    }

    /** Whether there is something new to see since the last time that somebody has asked. */
    boolean takeNews();

    void write(RegistryFriendlyByteBuf buffer);

    void read(RegistryFriendlyByteBuf buffer);

    /** Every tick on clients. */
    void watch(boolean fueled);

    /** On clients: what there is to say about it for somebody who looks at it, or null. */
    @Nullable
    default Component caption() {
        return null;
    }

    /** All that can be seen of it, seen from the corner of the block. */
    AABB extent();

    default void save(CompoundTag tag, HolderLookup.Provider registries) {
    }

    /** What clients get of that when they see it for the first time. */
    default void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        this.save(tag, registries);
    }

    default void load(CompoundTag tag, HolderLookup.Provider registries) {
    }
}

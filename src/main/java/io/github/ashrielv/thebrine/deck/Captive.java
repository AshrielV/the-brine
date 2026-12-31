package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/** Whoever has been caught in one of the blocks for ships, and whoever has put that there. */
public final class Captive {
    /** A block entity that has one. */
    public interface Holder {
        Captive captive();
    }

    private static final String SOUL = "Soul", PLACER = "Placer";

    private final BlockEntity block;
    @Nullable
    private Soul soul;
    @Nullable
    private UUID placer;
    /** Only for looks, on clients. */
    @Nullable
    private Mob shown;

    public Captive(BlockEntity block) {
        this.block = block;
    }

    @Nullable
    public static Captive at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Holder holder ? holder.captive() : null;
    }

    @Nullable
    public Soul soul() {
        return this.soul;
    }

    public boolean isEmpty() {
        return this.soul == null;
    }

    @Nullable
    public UUID placer() {
        return this.placer;
    }

    void setPlacer(UUID placer) {
        this.placer = placer;
        this.block.setChanged();
    }

    /** One like them that is not in the world, for clients to draw. */
    @Nullable
    public Mob shown() {
        if (this.shown == null && this.soul != null && this.block.getLevel() != null) this.shown = this.soul.somebody(this.block.getLevel());
        return this.shown;
    }

    // Saving

    public void save(CompoundTag tag) {
        if (this.soul != null) Soul.CODEC.encodeStart(NbtOps.INSTANCE, this.soul).ifSuccess(soul -> tag.put(SOUL, soul));
        if (this.placer != null) tag.putUUID(PLACER, this.placer);
    }

    public void load(CompoundTag tag) {
        this.placer = tag.hasUUID(PLACER) ? tag.getUUID(PLACER) : null;
        this.take(tag.contains(SOUL, Tag.TAG_COMPOUND) ? Soul.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(SOUL)).result().orElse(null) : null);
    }

    /** From an item, or null if there is nobody in it. */
    public void take(@Nullable Soul soul) {
        if (!Objects.equals(soul, this.soul)) this.shown = null;
        this.soul = soul;
    }

    public void give(DataComponentMap.Builder builder) {
        if (this.soul != null) builder.set(Content.SOUL.get(), this.soul);
    }

    public static void forget(CompoundTag tag) {
        tag.remove(SOUL);
        tag.remove(PLACER);
    }
}

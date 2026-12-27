package io.github.ashrielv.thebrine.data;

import com.mojang.serialization.Codec;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;

/**
 * A kind of thing that entities and chunks can carry around with them. Some of it is saved with them, and clients know about some of it.
 * All kinds have to be there before the game starts, in the same order on both sides, as that is how they are told apart on the way to clients.
 */
public final class Attachment<T> {
    static final List<Attachment<?>> ALL = new ArrayList<>();
    final int number;
    final String name;
    @Nullable
    private final Supplier<T> initial;
    /** What it is saved and sent with, or null if it is not. */
    @Nullable
    final Codec<T> saved, sent;

    /**
     * @param initial what everybody has from the start, or null if one always has to check first
     * @param saved   to keep it with the world
     * @param sent    to tell clients about it. Only works for entities
     */
    public Attachment(String name, @Nullable Supplier<T> initial, @Nullable Codec<T> saved, @Nullable Codec<T> sent) {
        this.name = name;
        this.initial = initial;
        this.saved = saved;
        this.sent = sent;
        this.number = ALL.size();
        ALL.add(this);
    }

    public boolean has(Object holder) {
        return this.peek(holder) != null;
    }

    /** What this one carries, or null. */
    @Nullable
    public T peek(Object holder) {
        Attached attached = ((Attached.Holder) holder).theBrine$attached(false);
        return attached == null ? null : attached.get(this);
    }

    public Optional<T> find(Object holder) {
        return Optional.ofNullable(this.peek(holder));
    }

    /** The same, but it gets what everybody starts with if there is none yet. */
    public T get(Object holder) {
        T there = this.peek(holder);
        if (there != null) return there;
        T first = Objects.requireNonNull(this.initial, this.name).get();
        ((Attached.Holder) holder).theBrine$attached(true).put(this, first);
        return first;
    }

    public void set(Object holder, T value) {
        ((Attached.Holder) holder).theBrine$attached(true).put(this, value);
        this.changed(holder);
    }

    public void remove(Object holder) {
        Attached attached = ((Attached.Holder) holder).theBrine$attached(false);
        if (attached != null && attached.put(this, null) != null) this.changed(holder);
    }

    private void changed(Object holder) {
        if (holder instanceof Entity entity) {
            if (this.sent != null && !entity.level().isClientSide) Attached.Update.of(entity, this).sendToAll(entity);
        } else ((net.minecraft.world.level.chunk.ChunkAccess) holder).setUnsaved(true);
    }
}

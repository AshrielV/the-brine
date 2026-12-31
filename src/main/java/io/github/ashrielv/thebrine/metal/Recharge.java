package io.github.ashrielv.thebrine.metal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** How long a blaze in a prism has to rest after it has moved somebody, or a whole ship. Servers and clients count for themselves. */
public final class Recharge {
    private static final String REST = "Rest", LONG = "Long";

    /** Ticks until it is over, and how many that were at first. */
    private int left, whole = 1;
    /** What it will be after the next time, as far as somebody can know that, and how many kpg weigh on it, or 0 if it moves no ship. Only servers find that out. */
    private int next, weight;

    void begin(int ticks) {
        this.left = this.whole = Math.max(ticks, 1);
    }

    /** Some of it is over already. */
    void skip(int ticks) {
        this.left = Math.max(this.left - ticks, 0);
    }

    /** Every tick, or several of them at once. Returns whether that was the last one. */
    boolean tick(int pace) {
        if (this.left <= 0) return false;
        this.left = Math.max(this.left - pace, 0);
        return this.left == 0;
    }

    /** Returns whether that is anything new. */
    boolean expect(int next, double weight) {
        int rounded = (int) Math.round(weight);
        if (next == this.next && rounded == this.weight) return false;
        this.next = next;
        this.weight = rounded;
        return true;
    }

    public int left() {
        return this.left;
    }

    public int whole() {
        return this.whole;
    }

    public int next() {
        return this.next;
    }

    public int weight() {
        return this.weight;
    }

    /** From 0 to 1, how much it has recovered. */
    public float ready(float partialTick) {
        return 1 - Math.clamp((this.left - partialTick) / this.whole, 0, 1);
    }

    void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.left);
        buffer.writeVarInt(this.whole);
        buffer.writeVarInt(this.next);
        buffer.writeVarInt(this.weight);
    }

    void read(RegistryFriendlyByteBuf buffer) {
        this.left = buffer.readVarInt();
        this.whole = Math.max(buffer.readVarInt(), 1);
        this.next = buffer.readVarInt();
        this.weight = buffer.readVarInt();
    }

    void save(CompoundTag tag) {
        tag.putInt(REST, this.left);
        tag.putInt(LONG, this.whole);
    }

    void load(CompoundTag tag) {
        this.left = tag.getInt(REST);
        this.whole = Math.max(tag.getInt(LONG), 1);
    }
}

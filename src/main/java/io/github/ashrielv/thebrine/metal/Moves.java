package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * What a mob is busy with and since when. The server decides, and both sides count the ticks,
 * so that the damage lands when the animation says so.
 */
public final class Moves {
    private final SynchedEntityData data;
    /** The move, its phase, and a number that is different each time, so that clients notice when the same move starts again. */
    private final EntityDataAccessor<Integer> key;
    private int ticks, total, seen;

    Moves(SynchedEntityData data, EntityDataAccessor<Integer> key) {
        this.data = data;
        this.key = key;
    }

    public Move current() {
        return Move.at(this.data.get(this.key) & 15);
    }

    public boolean is(Move move) {
        return this.current() == move;
    }

    public boolean idle() {
        return this.is(Move.NONE);
    }

    public int phase() {
        return this.data.get(this.key) >> 4 & 15;
    }

    /** Different for every phase of every move. */
    public int serial() {
        return this.data.get(this.key);
    }

    void start(Move move) {
        this.set(move, 0, (this.data.get(this.key) >> 8) + 1);
    }

    void nextPhase() {
        this.set(this.current(), this.phase() + 1, this.data.get(this.key) >> 8);
    }

    void end() {
        if (!this.idle()) this.start(Move.NONE);
    }

    private void set(Move move, int phase, int count) {
        this.data.set(this.key, move.ordinal() | phase << 4 | (count & 0x3FFFFF) << 8);
        this.check();
    }

    /** Starts to count again if something new has begun. */
    void check() {
        int now = this.data.get(this.key);
        if (now == this.seen) return;
        if (now >> 8 != this.seen >> 8) this.total = 0;
        this.ticks = 0;
        this.seen = now;
    }

    void tick() {
        this.ticks++;
        this.total++;
    }

    /** Ticks since the phase began. */
    public int ticks() {
        return this.ticks;
    }

    public float ticks(float partialTick) {
        return this.ticks + partialTick;
    }

    /** Ticks since the move began. */
    public float total(float partialTick) {
        return this.total + partialTick;
    }
}

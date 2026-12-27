package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * What a mob is busy with and since when. The server decides, and both sides count the ticks,
 * so that the damage lands when the animation says so.
 */
public final class Moves {
    /** How many bits the move and its phase take up. The rest is for the number. */
    private static final int MOVE = 7, PHASE = 4, COUNT = MOVE + PHASE;

    private final SynchedEntityData data;
    /** The move, its phase, and a number that is different each time, so that clients notice when the same move starts again. */
    private final EntityDataAccessor<Integer> key;
    private int ticks, total, seen;
    /** How many ticks pass in one. */
    private int pace = 1;

    Moves(SynchedEntityData data, EntityDataAccessor<Integer> key) {
        this.data = data;
        this.key = key;
    }

    public Move current() {
        return Move.at(this.data.get(this.key) & (1 << MOVE) - 1);
    }

    public boolean is(Move move) {
        return this.current() == move;
    }

    public boolean idle() {
        return this.is(Move.NONE);
    }

    public int phase() {
        return this.data.get(this.key) >> MOVE & (1 << PHASE) - 1;
    }

    /** How many moves it has made. Doing nothing in between counts as well. */
    public int count() {
        return this.data.get(this.key) >> COUNT;
    }

    /** Different for every phase of every move. */
    public int serial() {
        return this.data.get(this.key);
    }

    void start(Move move) {
        this.start(move, 0);
    }

    void start(Move move, int phase) {
        this.set(move, phase, (this.data.get(this.key) >> COUNT) + 1);
    }

    void nextPhase() {
        this.set(this.current(), this.phase() + 1, this.data.get(this.key) >> COUNT);
    }

    void end() {
        if (!this.idle()) this.start(Move.NONE);
    }

    private void set(Move move, int phase, int count) {
        this.data.set(this.key, move.ordinal() | phase << MOVE | (count & (1 << 31 - COUNT) - 1) << COUNT);
        this.check();
    }

    /** Starts to count again if something new has begun. */
    void check() {
        int now = this.data.get(this.key);
        if (now == this.seen) return;
        if (now >> COUNT != this.seen >> COUNT) this.total = 0;
        this.ticks = 0;
        this.seen = now;
    }

    void tick() {
        this.ticks++;
        this.total++;
    }

    /** Somebody lets it pass faster, and calls {@link #tick()} so many times. */
    void setPace(int pace) {
        this.pace = pace;
    }

    /** Ticks since the phase began. */
    public int ticks() {
        return this.ticks;
    }

    public float ticks(float partialTick) {
        return this.ticks + partialTick * this.pace;
    }

    /** Ticks since the move began. */
    public float total(float partialTick) {
        return this.total + partialTick * this.pace;
    }
}

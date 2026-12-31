package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.api.Tunable;

import java.util.function.IntSupplier;

/** The signal that a block listens to, unless another mod says what it is. */
public final class RedstoneInput {
    private final IntSupplier real;
    private int forced = -1;

    public RedstoneInput(IntSupplier real) {
        this.real = real;
    }

    /** From 0 to 15. */
    public int get() {
        return Math.clamp(this.forced >= 0 ? this.forced : this.real.getAsInt(), 0, Tunable.STRONGEST);
    }

    public void force(int signal) {
        this.forced = Math.clamp(signal, 0, Tunable.STRONGEST);
    }

    public void release() {
        this.forced = -1;
    }

    public boolean isForced() {
        return this.forced >= 0;
    }

    /** The part of a setting that a signal leaves of it. */
    public static int share(int setting, int signal) {
        return Math.round(setting * Math.clamp(signal, 0, Tunable.STRONGEST) / (float) Tunable.STRONGEST);
    }
}

package io.github.ashrielv.thebrine.compat.create;

import java.util.Arrays;

/** Shares out what there is among those that need some of it. If a kind of thing would do for several of them, it goes to whoever cannot use anything else, so that nobody lacks something without need. */
final class Shares {
    interface Fits {
        boolean test(int kind, int need);
    }

    private final int[] left, lacks;
    private final int[][] given;
    private final Fits fits;

    /**
     * @param there  how much there is of each kind
     * @param needed how much of anything that fits each of them wants to have
     */
    Shares(int[] there, int[] needed, Fits fits) {
        this.left = there.clone();
        this.lacks = needed.clone();
        this.given = new int[there.length][needed.length];
        this.fits = fits;
        for (int need = 0; need < needed.length; need++) {
            while (this.lacks[need] > 0) {
                int more = this.grab(need, this.lacks[need], new boolean[needed.length]);
                if (more == 0) break;
                this.lacks[need] -= more;
            }
        }
    }

    /** Gets some for this one: from what is left, or from somebody else who finds something in place of that. */
    private int grab(int need, int amount, boolean[] asked) {
        asked[need] = true;
        for (int kind = 0; kind < this.left.length; kind++) {
            if (this.left[kind] <= 0 || !this.fits.test(kind, need)) continue;
            int some = Math.min(amount, this.left[kind]);
            this.left[kind] -= some;
            this.given[kind][need] += some;
            return some;
        }
        for (int kind = 0; kind < this.left.length; kind++) {
            if (!this.fits.test(kind, need)) continue;
            for (int other = 0; other < this.lacks.length; other++) {
                if (asked[other] || this.given[kind][other] <= 0) continue;
                int some = this.grab(other, Math.min(amount, this.given[kind][other]), asked);
                if (some == 0) continue;
                this.given[kind][other] -= some;
                this.given[kind][need] += some;
                return some;
            }
        }
        return 0;
    }

    int given(int kind, int need) {
        return this.given[kind][need];
    }

    int lacks(int need) {
        return this.lacks[need];
    }

    boolean isEnough() {
        return Arrays.stream(this.lacks).allMatch(lack -> lack == 0);
    }

    int total() {
        return Arrays.stream(this.given).flatMapToInt(Arrays::stream).sum();
    }
}

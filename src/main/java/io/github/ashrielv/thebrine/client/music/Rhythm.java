package io.github.ashrielv.thebrine.client.music;

import java.io.IOException;
import java.util.Arrays;

/** When the beats of a piece of music are, and how loud it is at any time. */
public final class Rhythm {
    /** How many times per second it listens. */
    private static final int PACE = 86;
    /** Nobody nods for longer than this without a break. */
    private static final int LONGEST = PACE * 60 * 15;
    /** The bounds of the four ranges that a beat may be in. */
    private static final double[] RANGES = {150, 700, 2800};
    /** The time from one beat to the next one, in seconds: the shortest and the longest that it looks for, and the likeliest. */
    private static final double FAST = 0.3, SLOW = 1.1, LIKELY = 0.52;
    private static final double STEADINESS = 60;
    /** What to nod to as long as nobody knows better. */
    public static final Rhythm PLAIN = new Rhythm(new double[0], new float[0], Double.MAX_VALUE);

    /** In seconds since the music began. */
    private final double[] beats;
    private final float[] loudness;
    private final double length;

    private Rhythm(double[] beats, float[] loudness, double length) {
        this.beats = beats;
        this.loudness = loudness;
        this.length = length;
    }

    public double[] beats() {
        return this.beats;
    }

    /** How long the music is, in seconds. */
    public double length() {
        return this.length;
    }

    /** From 0 to 1. */
    public float loudness(double seconds) {
        if (this.loudness.length == 0) return 0.6F;
        double at = Math.max(0, seconds * PACE);
        int index = (int) at;
        if (index + 1 >= this.loudness.length) return 0;
        float part = (float) (at - index);
        return this.loudness[index] * (1 - part) + this.loudness[index + 1] * part;
    }

    /** How many beats there have been, and after the point, how much of the time to the next one has passed. */
    public double beat(double seconds) {
        int count = this.beats.length;
        if (count < 2) return seconds * 2;
        int next = Arrays.binarySearch(this.beats, seconds);
        next = next >= 0 ? next + 1 : -next - 1;
        if (next == 0) return (seconds - this.beats[0]) / (this.beats[1] - this.beats[0]);
        if (next == count) return count - 1 + (seconds - this.beats[count - 1]) / (this.beats[count - 1] - this.beats[count - 2]);
        return next - 1 + (seconds - this.beats[next - 1]) / (this.beats[next] - this.beats[next - 1]);
    }

    // Listening

    static Rhythm of(MonoSource music) throws IOException {
        Listener listener = new Listener(music.rate);
        while (listener.count < LONGEST && music.more()) {
            listener.hear(music.samples(), music.count());
            music.drop(music.count());
        }
        return listener.understand();
    }

    /** For music that is already there as a whole. */
    public static Rhythm of(float[] samples, float rate) {
        Listener listener = new Listener(rate);
        listener.hear(samples, samples.length);
        return listener.understand();
    }

    private static final class Listener {
        private final double step;
        private final Filter[] lows = new Filter[RANGES.length];
        private final float[] sums = new float[RANGES.length + 1];
        private float[][] heard = new float[1024][];
        private int count;
        private double inStep, samples;
        private final float rate;

        private Listener(float rate) {
            this.rate = rate;
            this.step = rate / (double) PACE;
            for (int i = 0; i < RANGES.length; i++) this.lows[i] = Filter.low(RANGES[i], rate);
        }

        private void hear(float[] music, int amount) {
            for (int i = 0; i < amount; i++) {
                float x = music[i], below = 0;
                for (int range = 0; range < RANGES.length; range++) {
                    float low = this.lows[range].pass(x), part = low - below;
                    this.sums[range] += part * part;
                    below = low;
                }
                this.sums[RANGES.length] += (x - below) * (x - below);
                if (++this.inStep < this.step) continue;
                this.inStep -= this.step;
                if (this.count == this.heard.length) this.heard = Arrays.copyOf(this.heard, this.count * 2);
                this.heard[this.count++] = this.sums.clone();
                Arrays.fill(this.sums, 0);
            }
            this.samples += amount;
        }

        private Rhythm understand() {
            int count = this.count;
            double length = this.samples / this.rate;
            if (count < PACE * 3) return new Rhythm(new double[0], new float[0], length);
            // What counts are the moments in which it gets louder somewhere, not how loud it is.
            double[] mean = new double[RANGES.length + 1];
            for (int i = 0; i < count; i++) for (int range = 0; range < mean.length; range++) mean[range] += this.heard[i][range] / count;
            float[] loud = new float[count];
            double[] onset = new double[count];
            for (int i = 0; i < count; i++) {
                double sum = 0;
                for (int range = 0; range < mean.length; range++) {
                    double level = this.heard[i][range] / (mean[range] + 1.0E-9);
                    sum += level;
                    if (i > 0) onset[i] += Math.max(0, Math.log(1 + 8 * level) - Math.log(1 + 8 * this.heard[i - 1][range] / (mean[range] + 1.0E-9)));
                }
                loud[i] = (float) Math.sqrt(sum / mean.length);
            }
            return new Rhythm(beats(even(onset)), calm(loud), length);
        }
    }

    /** Smooths it a little, takes away what is usual around each moment, and brings it to a common scale. */
    private static double[] even(double[] onset) {
        int count = onset.length, around = PACE / 2;
        double[] smooth = new double[count], sums = new double[count + 1], even = new double[count];
        for (int i = 0; i < count; i++) {
            smooth[i] = onset[i] * 0.5 + (onset[Math.max(0, i - 1)] + onset[Math.min(count - 1, i + 1)]) * 0.25;
            sums[i + 1] = sums[i] + smooth[i];
        }
        double power = 0;
        for (int i = 0; i < count; i++) {
            int from = Math.max(0, i - around), to = Math.min(count, i + around);
            even[i] = Math.max(0, smooth[i] - (sums[to] - sums[from]) / (to - from));
            power += even[i] * even[i] / count;
        }
        double scale = Math.sqrt(power) + 1.0E-9;
        for (int i = 0; i < count; i++) even[i] /= scale;
        return even;
    }

    /** The loudness without anything that is too short to follow. */
    private static float[] calm(float[] loud) {
        float most = 1.0E-6F, now = 0;
        for (int i = 0; i < loud.length; i++) {
            now += (loud[i] - now) * (loud[i] > now ? 0.35F : 0.08F);
            loud[i] = now;
            most = Math.max(most, now);
        }
        for (int i = 0; i < loud.length; i++) loud[i] = Math.min(1, loud[i] / (most * 0.75F));
        return loud;
    }

    /** After the way of Ellis: the beats are where the most happens, as long as they are about as far apart as this kind of music wants. */
    private static double[] beats(double[] onset) {
        int count = onset.length, period = period(onset);
        double[] score = new double[count];
        int[] before = new int[count];
        for (int i = 0; i < count; i++) {
            double best = 0;
            before[i] = -1;
            for (int j = Math.max(0, i - period * 2); j <= i - period / 2; j++) {
                double off = Math.log((i - j) / (double) period), value = score[j] - STEADINESS * off * off;
                if (value > best) {
                    best = value;
                    before[i] = j;
                }
            }
            score[i] = onset[i] + best;
        }
        int last = count - 1;
        for (int i = Math.max(0, count - period * 2); i < count; i++) if (score[i] > score[last]) last = i;
        int beats = 0;
        for (int i = last; i >= 0; i = before[i]) beats++;
        double[] times = new double[beats];
        for (int i = last; i >= 0; i = before[i]) times[--beats] = (i + 0.5) / PACE;
        return times;
    }

    /** How far apart the beats most likely are. */
    private static int period(double[] onset) {
        int best = (int) (LIKELY * PACE);
        double most = 0;
        for (int lag = (int) (FAST * PACE); lag <= SLOW * PACE; lag++) {
            double off = Math.log(lag / (LIKELY * PACE)) / Math.log(2);
            double value = match(onset, lag, 0) * (0.2 + match(onset, lag * 2, 1) + match(onset, lag * 4, 2)) * Math.exp(-off * off);
            if (value > most) {
                most = value;
                best = lag;
            }
        }
        return best;
    }

    /** How much of it comes again after this time, give or take a little. */
    private static double match(double[] onset, int lag, int give) {
        double most = 0;
        for (int around = lag - give; around <= lag + give && around < onset.length; around++) {
            double sum = 0;
            for (int i = around; i < onset.length; i++) sum += onset[i] * onset[i - around];
            most = Math.max(most, sum / (onset.length - around));
        }
        return most;
    }
}

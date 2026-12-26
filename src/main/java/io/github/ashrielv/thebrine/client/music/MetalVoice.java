package io.github.ashrielv.thebrine.client.music;

/** Makes any music sound as if it came out of a body of brass: through a small horn, with a string for each half tone that rings along with it, inside of a pipe. */
public final class MetalVoice {
    /** The lowest string is an A, and there are this many. */
    private static final double LOWEST = 220;
    private static final int STRINGS = 37;
    private static final double[][] HUMPS = {{1150, 3, 1.6}, {2350, 4, 1.3}, {3300, 5, 0.8}};
    /** How long the pipes are, in seconds, and how much of the sound goes through them once more. */
    private static final double[] PIPES = {0.00131, 0.00217};
    private static final float[] ECHOES = {0.5F, 0.45F};
    private static final float LOUDNESS = 1.25F;

    private final Filter rumble, hornLow, hornHigh, end;
    private final Filter[] humps = new Filter[HUMPS.length], strings = new Filter[STRINGS];
    private final float[][] pipes = new float[PIPES.length][];
    private final int[] at = new int[PIPES.length];
    private final float follow;
    private float before, after;

    /** @param throat about 1, how large its body is */
    public MetalVoice(double rate, double throat) {
        this.rumble = Filter.high(260, rate);
        this.hornLow = Filter.low(4200, rate);
        this.hornHigh = Filter.high(520, rate);
        this.end = Filter.high(330, rate);
        for (int i = 0; i < HUMPS.length; i++) this.humps[i] = Filter.band(HUMPS[i][0] / throat, HUMPS[i][1], rate);
        for (int i = 0; i < STRINGS; i++) this.strings[i] = Filter.band(LOWEST * Math.pow(2, i / 12.0), 90, rate);
        for (int i = 0; i < PIPES.length; i++) this.pipes[i] = new float[Math.max(1, (int) (PIPES[i] * throat * rate))];
        this.follow = (float) (1 - Math.exp(-1 / (0.06 * rate)));
    }

    public void sing(float[] samples, int from, int to) {
        for (int i = from; i < to; i++) samples[i] = this.sing(samples[i]);
    }

    private float sing(float x) {
        float body = this.rumble.pass(x), horn = this.hornLow.pass(this.hornHigh.pass(body)), rings = 0;
        for (int i = 0; i < HUMPS.length; i++) horn += this.humps[i].pass(body) * (float) HUMPS[i][2];
        for (int i = 0; i < STRINGS; i++) rings += this.strings[i].pass(x) * (1 + 0.012F * i);
        float y = bend(horn * 2.2F) * 0.5F + bend(rings * 9) * 0.75F, out = 0;
        for (int i = 0; i < PIPES.length; i++) {
            float[] pipe = this.pipes[i];
            float back = y * (1 - ECHOES[i]) + pipe[this.at[i]] * ECHOES[i];
            pipe[this.at[i]] = back;
            this.at[i] = (this.at[i] + 1) % pipe.length;
            out += back * 0.6F;
        }
        out = this.end.pass(out);
        // As loud as the music is, or else it would hum along loudly in the quiet parts too.
        this.before += (x * x - this.before) * this.follow;
        this.after += (out * out - this.after) * this.follow;
        float gain = (float) Math.sqrt((this.before + 1.0E-9F) / (this.after + 1.0E-7F));
        return bend(out * Math.min(gain, 6) * LOUDNESS);
    }

    /** Rounds off what gets too loud, which gives it overtones. */
    private static float bend(float x) {
        if (x > 3) return 1;
        if (x < -3) return -1;
        return x * (27 + x * x) / (27 + 9 * x * x);
    }
}

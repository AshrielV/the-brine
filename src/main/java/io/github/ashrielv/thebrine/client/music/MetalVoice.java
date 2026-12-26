package io.github.ashrielv.thebrine.client.music;

/** Makes any music sound as if somebody sang it inside of a tin can: thin, with three tones that ring along, overdriven, and with an echo from one end of the can to the other. */
public final class MetalVoice {
    /** What rings along: how high, how narrow, and how loud. */
    private static final double[][] RINGS = {{1050, 9, 3}, {2100, 10, 2.4}, {3150, 12, 1.4}};
    /** All that fits through the can. */
    private static final double LOWEST = 700, HIGHEST = 3400;
    /** How long the echo takes, in seconds, and how much of it comes back each time. */
    private static final double CAN = 0.00095;
    private static final float ECHO = 0.72F;
    /** How much louder it is than the music. */
    private static final float LOUDNESS = 2;

    private final Filter low, high;
    private final Filter[] rings = new Filter[RINGS.length];
    private final float[] can;
    private final float follow;
    private int at;
    private float before, after;

    /** @param throat about 1, how large its body is */
    public MetalVoice(double rate, double throat) {
        this.low = Filter.high(LOWEST, rate);
        this.high = Filter.low(HIGHEST, rate);
        for (int i = 0; i < RINGS.length; i++) this.rings[i] = Filter.band(RINGS[i][0] / throat, RINGS[i][1], rate);
        this.can = new float[Math.max(1, (int) (CAN * throat * rate))];
        this.follow = (float) (1 - Math.exp(-1 / (0.06 * rate)));
    }

    public void sing(float[] samples, int from, int to) {
        for (int i = from; i < to; i++) samples[i] = this.sing(samples[i]);
    }

    private float sing(float x) {
        float body = this.high.pass(this.low.pass(x)), all = body;
        for (int i = 0; i < RINGS.length; i++) all += this.rings[i].pass(body) * (float) RINGS[i][2];
        float out = bend(all * 4) * (1 - ECHO) + this.can[this.at] * ECHO;
        this.can[this.at] = out;
        this.at = (this.at + 1) % this.can.length;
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

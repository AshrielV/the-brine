package io.github.ashrielv.thebrine.client.music;

/** One of the usual filters of second order. */
final class Filter {
    private final float b0, b1, b2, a1, a2;
    private float x1, x2, y1, y2;

    private Filter(double b0, double b1, double b2, double a0, double a1, double a2) {
        this.b0 = (float) (b0 / a0);
        this.b1 = (float) (b1 / a0);
        this.b2 = (float) (b2 / a0);
        this.a1 = (float) (a1 / a0);
        this.a2 = (float) (a2 / a0);
    }

    /** Lets everything below this frequency pass. */
    static Filter low(double frequency, double rate) {
        double angle = 2 * Math.PI * frequency / rate, alpha = Math.sin(angle) / 1.4, cos = Math.cos(angle);
        return new Filter((1 - cos) / 2, 1 - cos, (1 - cos) / 2, 1 + alpha, -2 * cos, 1 - alpha);
    }

    /** Lets everything above this frequency pass. */
    static Filter high(double frequency, double rate) {
        double angle = 2 * Math.PI * frequency / rate, alpha = Math.sin(angle) / 1.4, cos = Math.cos(angle);
        return new Filter((1 + cos) / 2, -1 - cos, (1 + cos) / 2, 1 + alpha, -2 * cos, 1 - alpha);
    }

    /** Only lets what is around this frequency pass. The higher the quality, the narrower that is, and the longer it rings on. */
    static Filter band(double frequency, double quality, double rate) {
        double angle = 2 * Math.PI * frequency / rate, alpha = Math.sin(angle) / (2 * quality), cos = Math.cos(angle);
        return new Filter(alpha, 0, -alpha, 1 + alpha, -2 * cos, 1 - alpha);
    }

    float pass(float x) {
        float y = this.b0 * x + this.b1 * this.x1 + this.b2 * this.x2 - this.a1 * this.y1 - this.a2 * this.y2;
        this.x2 = this.x1;
        this.x1 = x;
        this.y2 = this.y1;
        // What gets this quiet only costs time.
        this.y1 = Math.abs(y) < 1.0E-15F ? 0 : y;
        return this.y1;
    }
}

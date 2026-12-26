package io.github.ashrielv.thebrine.client.music;

import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.FloatSampleSource;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Reads any sound of the game bit by bit, mixed down to a single channel. */
final class MonoSource implements Closeable {
    private static final int BITE = 16384;
    private final AudioStream source;
    private final int channels;
    final float rate;
    private float[] samples = new float[BITE];
    private int count, channel;
    private float sum;

    MonoSource(AudioStream source) throws IOException {
        this.source = source;
        this.channels = source.getFormat().getChannels();
        this.rate = source.getFormat().getSampleRate();
        if (source.getFormat().getSampleSizeInBits() != 16) throw new IOException("Only knows sounds with 16 bits, not " + source.getFormat());
    }

    /** How many samples there are at the moment. */
    int count() {
        return this.count;
    }

    float[] samples() {
        return this.samples;
    }

    /** Forgets the first ones. */
    void drop(int amount) {
        amount = Math.min(amount, this.count);
        System.arraycopy(this.samples, amount, this.samples, 0, this.count - amount);
        this.count -= amount;
    }

    /** Reads some more, or returns false if there are none left. */
    boolean more() throws IOException {
        if (this.source instanceof FloatSampleSource floats) return floats.readChunk(this::accept);
        ByteBuffer bytes = this.source.read(BITE);
        if (bytes == null || !bytes.hasRemaining()) return false;
        bytes.order(ByteOrder.nativeOrder());
        while (bytes.remaining() >= 2) this.accept(bytes.getShort() / 32768F);
        return true;
    }

    private void accept(float value) {
        this.sum += value;
        if (++this.channel < this.channels) return;
        if (this.count == this.samples.length) this.samples = Arrays.copyOf(this.samples, this.count * 2);
        this.samples[this.count++] = this.sum / this.channels;
        this.sum = this.channel = 0;
    }

    @Override
    public void close() throws IOException {
        this.source.close();
    }
}

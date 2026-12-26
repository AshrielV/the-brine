package io.github.ashrielv.thebrine.client.music;

import io.github.ashrielv.thebrine.metal.BrassBlaze;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * A brass blaze that sings along to a song: the same music once more, but in a voice of metal, and from where the blaze is.
 * It takes whatever the jukebox plays, so it knows the songs of all mods.
 */
final class SingAlong extends AbstractSoundInstance implements TickableSoundInstance {
    private static final int HEARD = 26;
    private static final float LOUD = 0.95F, BUSY = 0.3F;
    final Song song;
    final BrassBlaze blaze;
    private final float songPitch;
    private boolean stopped, leaves;

    SingAlong(Song song, BrassBlaze blaze) {
        super(song.sound.getLocation(), song.sound.getSource(), SoundInstance.createUnseededRandom());
        this.song = song;
        this.blaze = blaze;
        this.songPitch = song.sound.getPitch();
        this.volume = 0;
        this.follow();
    }

    /** The very file that the jukebox has picked, but always read bit by bit. */
    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        this.sound = new Sound(this.song.file().getLocation(), ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, HEARD);
        return manager.getSoundEvent(this.location);
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
        // Every voice is a little different.
        double throat = 0.94 + (this.blaze.getId() % 4) * 0.045;
        return this.song.sound.getStream(library, this.song.file(), false).thenApplyAsync(music -> {
            try {
                return new Stream(new MonoSource(music), this.song, throat);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, net.minecraft.Util.nonCriticalIoPool());
    }

    @Override
    public float getPitch() {
        return this.songPitch;
    }

    @Override
    public float getVolume() {
        return this.volume;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    private void follow() {
        this.x = this.blaze.getX();
        this.y = this.blaze.getEyeY();
        this.z = this.blaze.getZ();
    }

    /** Fades out instead of breaking off. */
    void leave() {
        this.leaves = true;
    }

    void end() {
        this.stopped = true;
    }

    @Override
    public boolean isStopped() {
        return this.stopped;
    }

    @Override
    public void tick() {
        if (this.blaze.isRemoved() || !this.blaze.isAlive()) this.leaves = true;
        else this.follow();
        this.volume = Mth.approach(this.volume, this.leaves ? 0 : this.blaze.moves().idle() ? LOUD : BUSY, this.leaves ? 0.12F : 0.05F);
        if (this.leaves && this.volume <= 0) this.stopped = true;
    }

    /** The music in the voice of the blaze, beginning wherever the jukebox is by the time that it is needed. */
    private static final class Stream implements AudioStream {
        /** How much it prepares, in seconds: more than what the game wants at once, as time goes by until it does. */
        private static final double READY = 6;
        /** How long it takes from the first question for music until it is heard, in seconds. */
        private static final double DELAY = 0.014;
        private final MonoSource music;
        private final Song song;
        private final MetalVoice voice;
        private final AudioFormat format;
        /** How many samples of the music are gone, and how many of the ones at hand have been sung. */
        private long gone;
        private int sung;
        private boolean begun;

        private Stream(MonoSource music, Song song, double throat) throws IOException {
            this.music = music;
            this.song = song;
            this.voice = new MetalVoice(music.rate, throat);
            this.format = new AudioFormat(music.rate, 16, 1, true, false);
            // There, with a little of what comes before, so that the strings are already ringing.
            while (this.behind() > 0.2) {
                int have = this.music.count();
                if (have > 0) this.forget(Math.min(have, (int) ((this.behind() - 0.1) * music.rate)));
                else if (!this.music.more()) break;
            }
            this.prepare((int) (READY * music.rate));
        }

        /** By how many seconds the first sample at hand is late. */
        private double behind() {
            return this.song.seconds() + DELAY * this.song.sound.getPitch() - this.gone / (double) this.music.rate;
        }

        private void forget(int samples) {
            this.music.drop(samples);
            this.gone += samples;
            this.sung = Math.max(0, this.sung - samples);
        }

        private void prepare(int samples) throws IOException {
            while (this.music.count() < samples && this.music.more()) ;
            int have = this.music.count();
            this.voice.sing(this.music.samples(), this.sung, have);
            this.sung = have;
        }

        @Override
        public AudioFormat getFormat() {
            return this.format;
        }

        @Override
        public ByteBuffer read(int bytes) throws IOException {
            int wanted = bytes / 2, early = 0;
            if (!this.begun) {
                this.begun = true;
                int late = (int) (this.behind() * this.music.rate);
                early = Mth.clamp(-late, 0, wanted);
                while (late > 0) {
                    int step = Math.min(late, this.music.count());
                    if (step > 0) this.forget(step);
                    late -= step;
                    if (late > 0 && !this.music.more()) break;
                }
            }
            this.prepare(wanted - early);
            int count = Math.min(wanted - early, this.music.count());
            ByteBuffer out = BufferUtils.createByteBuffer((early + count) * 2).order(ByteOrder.nativeOrder());
            for (int i = 0; i < early; i++) out.putShort((short) 0);
            float[] samples = this.music.samples();
            for (int i = 0; i < count; i++) out.putShort((short) Mth.clamp(samples[i] * 32767, -32768, 32767));
            this.forget(count);
            out.flip();
            return out;
        }

        @Override
        public void close() throws IOException {
            this.music.close();
        }
    }
}

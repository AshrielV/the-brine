package io.github.ashrielv.thebrine.client.music;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Music that comes out of a jukebox, or out of whatever other mods play music with, and how far it has got. */
final class Song {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Of all music that has been played since the game began, as it takes a moment to find that out. */
    private static final Map<ResourceLocation, CompletableFuture<Rhythm>> KNOWN = new HashMap<>();

    final SoundInstance sound;
    /** When it began, as if it had never stood still since then, and since when it does so, if it does. The sound thread says when it begins. */
    private long start = System.nanoTime(), still;
    private boolean heard;
    /** Not before somebody has made sure of that. */
    boolean isMusic;

    Song(SoundInstance sound) {
        this.sound = sound;
    }

    synchronized void begin() {
        this.start = System.nanoTime();
        this.still = 0;
    }

    synchronized void pause() {
        if (this.still == 0) this.still = System.nanoTime();
    }

    synchronized void resume() {
        if (this.still == 0) return;
        this.start += System.nanoTime() - this.still;
        this.still = 0;
    }

    /** How much of it has been played. */
    synchronized double seconds() {
        return ((this.still == 0 ? System.nanoTime() : this.still) - this.start) * 1.0E-9 * this.sound.getPitch();
    }

    Vec3 place() {
        return new Vec3(this.sound.getX(), this.sound.getY(), this.sound.getZ());
    }

    /** When its beats are. That is found out in the background the first time somebody asks. */
    Rhythm rhythm() {
        ResourceLocation path = this.sound.getSound().getPath();
        return KNOWN.computeIfAbsent(path, Song::listen).getNow(Rhythm.PLAIN);
    }

    private static CompletableFuture<Rhythm> listen(ResourceLocation path) {
        return CompletableFuture.supplyAsync(() -> {
            try (MonoSource music = new MonoSource(new JOrbisAudioStream(Minecraft.getInstance().getResourceManager().open(path)))) {
                return Rhythm.of(music);
            } catch (Exception e) {
                // Music that is not in any resource pack, for example. They still nod, only not to the beat.
                LOGGER.debug("Cannot find the beat of {}", path, e);
                return Rhythm.PLAIN;
            }
        }, Util.nonCriticalIoPool());
    }

    boolean isOver(Minecraft minecraft) {
        if (minecraft.getSoundManager().isActive(this.sound)) {
            this.heard = true;
            return false;
        }
        if (this.heard) return true;
        if (this.seconds() < 1) return false;
        // Somebody who has turned the music off can still see them nod.
        if (minecraft.level == null || this.sound.getSound() == null || this.seconds() > this.rhythm().length()) return true;
        BlockState jukebox = minecraft.level.getBlockState(BlockPos.containing(this.place()));
        return !(jukebox.hasProperty(JukeboxBlock.HAS_RECORD) && jukebox.getValue(JukeboxBlock.HAS_RECORD));
    }

    /** Whether there is something to sing along to. */
    boolean isHeard() {
        return this.heard;
    }

    Sound file() {
        return this.sound.getSound();
    }
}

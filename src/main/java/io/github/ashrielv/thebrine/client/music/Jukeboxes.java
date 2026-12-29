package io.github.ashrielv.thebrine.client.music;

import io.github.ashrielv.thebrine.metal.BrassBlaze;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.event.sound.SoundEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Knows what music is playing around the player, and who sings along to it. */
public final class Jukeboxes {
    /** How far away the brass ones hear a jukebox, and how far the player may be from one that sings. */
    private static final double HEARS = 24, NEAR = 30;
    /** The game cannot play more than eight long sounds at once, and the jukeboxes need some of those. */
    private static final int SINGERS = 3;
    private static final int PACE = 10, PATIENCE = 200;

    /** Read by the sound thread as well. */
    private static final List<Song> SONGS = new CopyOnWriteArrayList<>();
    private static final List<SingAlong> CHOIR = new ArrayList<>();
    private static int ticks, wait;

    private Jukeboxes() {
    }

    /**
     * Where somebody is in the music that they hear.
     *
     * @param beat  how many beats there have been, and after the point, how much of the time to the next one has passed
     * @param loud  from 0 to 1
     */
    public record Groove(double beat, float loud) {
    }

    /** What this one hears, or null if there is no music. */
    @Nullable
    public static Groove groove(Entity listener) {
        return groove(listener.position());
    }

    /** The same for somebody at this place. */
    @Nullable
    public static Groove groove(Vec3 listener) {
        Song song = SONGS.isEmpty() ? null : nearest(listener);
        if (song == null) return null;
        Rhythm rhythm = song.rhythm();
        double seconds = song.seconds();
        return new Groove(rhythm.beat(seconds), rhythm.loudness(seconds));
    }

    @Nullable
    private static Song nearest(Vec3 listener) {
        Song nearest = null;
        double least = HEARS * HEARS;
        for (Song song : SONGS) {
            if (!song.isMusic) continue;
            double distance = listener.distanceToSqr(song.place());
            if (distance >= least) continue;
            least = distance;
            nearest = song;
        }
        return nearest;
    }

    public static void listen(IEventBus bus) {
        // Whatever is played as a record in some place. Whether that is music shows once the game has picked a file for it.
        bus.addListener(EventPriority.LOWEST, (PlaySoundEvent event) -> {
            SoundInstance sound = event.getSound();
            if (sound == null || sound instanceof SingAlong || sound.getSource() != SoundSource.RECORDS || sound.isRelative() || Minecraft.getInstance().level == null) return;
            SONGS.add(new Song(sound));
        });
        bus.addListener((PlayStreamingSourceEvent event) -> begin(event));
        bus.addListener((PlaySoundSourceEvent event) -> begin(event));
        bus.addListener((ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> forgetAll());
    }

    /** Called by the sound thread at the very moment at which something begins to play. */
    private static void begin(SoundEvent.SoundSourceEvent event) {
        for (Song song : SONGS) if (song.sound == event.getSound()) song.begin();
    }

    /** The game makes all of its sounds stand still. */
    public static void pause() {
        for (Song song : SONGS) song.pause();
    }

    /** It lets them go on, which it also says when they have never stopped. */
    public static void resume() {
        for (Song song : SONGS) song.resume();
    }

    private static void forgetAll() {
        CHOIR.forEach(SingAlong::end);
        CHOIR.clear();
        SONGS.clear();
    }

    /** Note blocks count as records too, but what they play is over at once. */
    private static boolean isMusic(ClientLevel level, SoundInstance instance) {
        Sound sound = instance.getSound();
        if (sound == null || sound == SoundManager.EMPTY_SOUND || sound == SoundManager.INTENTIONALLY_EMPTY_SOUND) return false;
        if (sound.shouldStream()) return true;
        Set<ResourceLocation> discs = new HashSet<>();
        level.registryAccess().registry(Registries.JUKEBOX_SONG).ifPresent(songs -> songs.forEach(song -> discs.add(song.soundEvent().value().getLocation())));
        return discs.contains(instance.getLocation());
    }

    private static void tick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        SONGS.removeIf(song -> {
            if (!song.isMusic && !isMusic(level, song.sound)) return true;
            song.isMusic = true;
            return song.isOver(minecraft);
        });
        CHOIR.removeIf(singer -> {
            if (!SONGS.contains(singer.song)) singer.leave();
            else if (nearest(singer.blaze.position()) != singer.song || singer.blaze.distanceTo(minecraft.player) > NEAR + 6) singer.leave();
            return singer.isStopped();
        });
        if (minecraft.isPaused() || ++ticks % PACE != 0 || SONGS.isEmpty()) return;
        wait -= PACE;
        if (wait > 0 || CHOIR.size() >= SINGERS) return;
        List<BrassBlaze> singers = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering())
            if (entity instanceof BrassBlaze blaze && blaze.isAlive() && blaze.distanceTo(minecraft.player) < NEAR && CHOIR.stream().noneMatch(singer -> singer.blaze == blaze)) singers.add(blaze);
        singers.sort(Comparator.comparingDouble(blaze -> blaze.distanceTo(minecraft.player)));
        for (BrassBlaze blaze : singers) {
            Song song = nearest(blaze.position());
            if (song == null || !song.isHeard() || CHOIR.size() >= SINGERS) continue;
            SingAlong singer = new SingAlong(song, blaze);
            minecraft.getSoundManager().play(singer);
            if (minecraft.getSoundManager().isActive(singer)) CHOIR.add(singer);
            // Too much is playing already. The game complains about that each time, so it does not try again soon.
            else wait = PATIENCE;
        }
    }
}

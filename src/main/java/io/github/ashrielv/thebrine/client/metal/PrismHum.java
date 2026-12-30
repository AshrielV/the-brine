package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.PrismPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** What can be heard of a blaze in a prism for as long as its power goes on. It comes from wherever on the beam is closest to whoever listens, and fades away when nobody keeps it up. */
public final class PrismHum extends AbstractTickableSoundInstance {
    private static final Map<PrismPower, PrismHum> ALL = new WeakHashMap<>();
    /** Something that is heard only once has to begin at its beginning, more or less. That is how late it may be, in ticks. */
    private static final int LATE = 10;
    /** How long it goes on without any news, in ticks, and how far away from where one can hear it that is worth it. */
    private static final int PATIENCE = 3, MARGIN = 12;
    /** Every so often it finds out whether it can be heard at all, as it does not even begin with the sound turned off. */
    private static final int CHECK = 20;

    private PrismPower.Hum hum;
    private int left = PATIENCE, age;

    private PrismHum(PrismPower.Hum hum) {
        super(hum.sound(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.hum = hum;
        this.looping = hum.since() < 0;
        this.volume = this.looping ? hum.volume() * 0.1F : hum.volume();
        this.follow();
    }

    /** Every tick for each of them. */
    public static void listen(PrismPower power, @Nullable PrismPower.Hum hum) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        if (hum != null && distance(hum) > Math.max(hum.volume(), 1) * 16 + MARGIN) hum = null;
        PrismHum now = ALL.get(power);
        if (now != null) {
            boolean over = now.isStopped() || ++now.age % CHECK == 0 && !sounds.isActive(now);
            // Another one begins while this one fades.
            if (over || hum == null || hum.sound() != now.hum.sound() || hum.since() >= 0 && hum.since() < now.age - LATE) {
                ALL.remove(power);
                now = null;
            }
        }
        if (hum == null) return;
        if (now != null) {
            now.hum = hum;
            now.left = PATIENCE;
        } else if (hum.since() < LATE) {
            now = new PrismHum(hum);
            ALL.put(power, now);
            sounds.play(now);
        }
    }

    private static Vec3 ear() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private static double distance(PrismPower.Hum hum) {
        Vec3 ear = ear();
        return PrismPower.nearest(hum.from(), hum.to(), ear).distanceTo(ear);
    }

    private void follow() {
        Vec3 at = PrismPower.nearest(this.hum.from(), this.hum.to(), ear());
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    @Override
    public void tick() {
        boolean goesOn = --this.left >= 0;
        this.volume = Mth.approach(this.volume, goesOn ? this.hum.volume() : 0, Math.max(this.hum.volume(), 0.3F) * 0.15F);
        if (goesOn) this.follow();
        else if (this.volume <= 0) this.stop();
    }
}

package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/** What can be heard of a bubble core for as long as it runs. It goes along with the ship, and fades away when the core stops. */
public final class CoreHum extends AbstractTickableSoundInstance {
    private static final Map<BubbleCoreEntity, CoreHum> ALL = new WeakHashMap<>();
    private static final float VOLUME = 0.9F, FADE = 0.06F;
    /** How far away it is worth it to begin, in blocks, and how often it finds out whether it can be heard at all, as it does not even begin with the sound turned off. */
    private static final double FAR = 24;
    private static final int CHECK = 20;

    /** Not held on to for good, as the level may be gone. */
    private final WeakReference<BubbleCoreEntity> core;
    private int age;

    private CoreHum(BubbleCoreEntity core) {
        super(Content.CORE_HUM.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.core = new WeakReference<>(core);
        this.looping = true;
        this.volume = FADE;
        this.follow(core);
    }

    /** Every tick for each one that runs. */
    public static void listen(BubbleCoreEntity core) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        CoreHum now = ALL.get(core);
        if (now != null && (now.isStopped() || ++now.age % CHECK == 0 && !sounds.isActive(now))) {
            ALL.remove(core);
            now = null;
        }
        if (now != null || place(core).distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > FAR) return;
        now = new CoreHum(core);
        ALL.put(core, now);
        sounds.play(now);
    }

    private static Vec3 place(BubbleCoreEntity core) {
        return SubLevels.outsideShown(core.getLevel(), core.getBlockPos(), Vec3.atCenterOf(core.getBlockPos()), 1);
    }

    private void follow(BubbleCoreEntity core) {
        Vec3 at = place(core);
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    @Override
    public void tick() {
        BubbleCoreEntity core = this.core.get();
        boolean goesOn = core != null && !core.isRemoved() && core.getLevel() == Minecraft.getInstance().level && core.isRunning();
        this.volume = Mth.approach(this.volume, goesOn ? VOLUME : 0, FADE);
        if (goesOn) this.follow(core);
        else if (this.volume <= 0) this.stop();
    }
}

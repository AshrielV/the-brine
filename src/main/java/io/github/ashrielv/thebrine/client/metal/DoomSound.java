package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Predicate;

/** The long sounds of a uranium blaze. They come from wherever it is, and nothing of them is left once it is dead or has changed its mind. */
public final class DoomSound extends AbstractTickableSoundInstance {
    private final UraniumBlaze blaze;
    private final Predicate<UraniumBlaze> goesOn;
    private final float fade;

    private DoomSound(UraniumBlaze blaze, SoundEvent sound, float volume, Predicate<UraniumBlaze> goesOn) {
        super(sound, blaze.getSoundSource(), SoundInstance.createUnseededRandom());
        this.blaze = blaze;
        this.goesOn = goesOn;
        this.volume = volume;
        this.fade = volume / 4;
        this.follow();
    }

    /** It has just begun with this. */
    public static void begin(UraniumBlaze blaze) {
        if (blaze.isSilent()) return;
        DoomSound sound = blaze.moves().is(Move.MELTDOWN) ? new DoomSound(blaze, Content.URANIUM_MELTDOWN.get(), 3, any -> any.moves().is(Move.MELTDOWN))
                // The last of the glow can still be heard when the beam comes out.
                : new DoomSound(blaze, Content.URANIUM_CHARGE.get(), 1.5F, any -> any.moves().is(Move.LOOM) || any.moves().is(Move.NOVA));
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    private void follow() {
        this.x = this.blaze.getX();
        this.y = this.blaze.getY();
        this.z = this.blaze.getZ();
    }

    @Override
    public void tick() {
        if (!this.blaze.isRemoved() && this.blaze.isAlive() && this.goesOn.test(this.blaze)) {
            this.follow();
            return;
        }
        this.volume -= this.fade;
        if (this.volume <= 0) this.stop();
    }
}

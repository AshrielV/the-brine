package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.BrassBlaze;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/** The hum of a brass blaze, and of those of copper that join in, for as long as it goes on. Whoever it is meant for hears it right inside of their head. */
public final class HumSound extends AbstractTickableSoundInstance {
    private static final Map<Mob, HumSound> ALL = new HashMap<>();
    private final Mob blaze;
    private final float loud;

    private HumSound(Mob blaze) {
        super(Content.BRASS_THRUM.get(), blaze.getSoundSource(), SoundInstance.createUnseededRandom());
        this.blaze = blaze;
        this.looping = true;
        this.loud = blaze instanceof BrassBlaze ? 1 : 0.55F;
        this.volume = 0.4F * this.loud;
        // A fifth above it.
        this.pitch = blaze instanceof BrassBlaze ? 1 : 1.5F;
        this.follow();
    }

    public static void listen(IEventBus bus) {
        bus.addListener((ClientTickEvent.Post event) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                ALL.clear();
                return;
            }
            // One that was never heard, as with the sound turned off, does not end by itself.
            ALL.values().removeIf(sound -> sound.isStopped() || !hums(sound.blaze) && !minecraft.getSoundManager().isActive(sound));
            if (minecraft.isPaused()) return;
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (!(entity instanceof Mob blaze) || !hums(blaze) || ALL.containsKey(blaze)) continue;
                HumSound sound = new HumSound(blaze);
                ALL.put(blaze, sound);
                minecraft.getSoundManager().play(sound);
            }
        });
    }

    private static boolean hums(Mob blaze) {
        return (blaze instanceof BrassBlaze || blaze instanceof CopperMob) && !blaze.isRemoved() && blaze.isAlive() && ((MetalMob) blaze).moves().is(Move.THRUM) && ((MetalMob) blaze).moves().phase() == 1;
    }

    private void follow() {
        Vec3 at = this.blaze.getEyePosition();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && this.blaze instanceof BrassBlaze brass && brass.victim() == player) {
            Vec3 ear = player.getEyePosition(), way = at.subtract(ear);
            if (way.lengthSqr() > 1) at = ear.add(way.normalize());
        }
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    @Override
    public void tick() {
        boolean goesOn = hums(this.blaze);
        this.volume = Math.clamp(this.volume + (goesOn ? 0.3F : -0.25F), 0, this.loud);
        if (goesOn) this.follow();
        else if (this.volume <= 0) this.stop();
    }
}

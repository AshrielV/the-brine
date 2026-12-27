package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Dazzled;
import io.github.ashrielv.thebrine.metal.NuclearBlast;
import io.github.ashrielv.thebrine.metal.Radiation;
import io.github.ashrielv.thebrine.metal.RadiationWave;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What the uranium ones do to the eyes and the balance of the player at this computer: a white screen, and a head that gets thrown about. */
public final class Shock {
    /** Ticks for which the screen stays white after a flash of full strength, until that is over, and for which somebody is shaken. */
    private static final float BLIND = 9, OVER = 55, SHAKEN = 13;
    /** How far away the flash of a nuclear explosion can still be seen, and its blow be felt. */
    private static final double SEEN = 110, FELT = 70;

    private static float flash, flashAge = OVER, shake, shakeAge = SHAKEN;

    private Shock() {
    }

    public static void listen(IEventBus bus) {
        UraniumBlaze.watcher = Shock::hit;
        RadiationWave.watcher = Shock::pass;
        NuclearBlast.watcher = Shock::explode;
        bus.addListener((ClientTickEvent.Post event) -> {
            if (Minecraft.getInstance().isPaused()) return;
            flashAge++;
            shakeAge++;
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            flashAge = OVER;
            shakeAge = SHAKEN;
        });
        bus.addListener(Shock::rock);
    }

    // What happens

    private static void hit(Entity victim) {
        if (victim == Minecraft.getInstance().player) flash(1);
    }

    /** When a side of a wave goes over the player. */
    private static void pass(RadiationWave wave) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || player.getAbilities().invulnerable || wave.tickCount > RadiationWave.GROWN || Radiation.exposure(player) <= 0) return;
        if (wave.cube(wave.tickCount).intersects(player.getBoundingBox()) && !wave.cube(wave.tickCount - 1).intersects(player.getBoundingBox())) shake(0.55F + 0.045F * wave.size());
    }

    private static void explode(NuclearBlast blast) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        double far = player.distanceTo(blast);
        if (blast.tickCount == 1) flash((float) (1.15 - far / SEEN));
        // It takes a moment to get there.
        if (blast.tickCount < 60 && blast.tickCount % 4 == 0 && far < FELT && blast.tickCount > far / 6) shake((float) ((1 - far / FELT) * (1 - blast.tickCount / 60F) * 1.8));
    }

    private static void flash(float strength) {
        if (strength <= 0 || strength < whiteness(0)) return;
        flash = Math.min(strength, 1);
        flashAge = 0;
    }

    private static void shake(float strength) {
        if (strength <= shake * (1 - shakeAge / SHAKEN)) return;
        shake = strength;
        shakeAge = 0;
    }

    // What there is to see

    /** How bright a flash may be. Those who do not want to see lightning do not want to see these either. */
    static float brightness() {
        return Minecraft.getInstance().options.hideLightningFlash().get() ? 0.3F : 1;
    }

    private static float whiteness(float partialTick) {
        return flash * brightness() * (1 - Ease.smooth(flashAge + partialTick, BLIND * flash, OVER * (0.4F + 0.6F * flash)));
    }

    public static void render(GuiGraphics graphics, DeltaTracker time) {
        LocalPlayer player = Minecraft.getInstance().player;
        float partialTick = time.getGameTimeDeltaPartialTick(true), white = player == null ? 0 : Dazzled.whiteness(player, partialTick) * brightness();
        if (flashAge < OVER) white = Math.max(white, whiteness(partialTick));
        if (white > 0.004F) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), FastColor.ARGB32.color((int) (255 * Math.min(white, 1)), 0xFFFFFF));
    }

    private static void rock(ViewportEvent.ComputeCameraAngles event) {
        if (shakeAge >= SHAKEN) return;
        float age = shakeAge + (float) event.getPartialTick(), left = 1 - Ease.part(age, 0, SHAKEN);
        float strength = shake * left * left * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
        event.setRoll(event.getRoll() + Mth.sin(age * 1.7F) * 7 * strength);
        event.setPitch(event.getPitch() + Mth.sin(age * 2.3F + 0.6F) * 3.2F * strength);
        event.setYaw(event.getYaw() + Mth.sin(age * 1.9F + 2) * 2.2F * strength);
    }
}

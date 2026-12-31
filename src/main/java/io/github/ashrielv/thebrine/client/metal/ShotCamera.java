package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ashrielv.thebrine.compat.tether.Chase;
import io.github.ashrielv.thebrine.compat.tether.Flight;
import io.github.ashrielv.thebrine.compat.tether.Follow;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Looks after a shot instead of through the eyes of whoever has fired it. All that the mouse does meanwhile is to go around that. Everything else ends it. */
public final class ShotCamera {
    /** So long it stays where the shot has hit, and so long it waits for any news, in ticks. */
    private static final int STAY = 30, PATIENCE = 20;
    /** How far away from it that is, in blocks, and what each block of its width adds to that. */
    private static final float DISTANCE = 4, WIDER = 1.5F;

    /** Whether somebody has asked for one, and nothing has come back yet. */
    private static boolean asked;
    private static boolean active;
    private static int shot, since, stay;
    @Nullable
    private static Level level;
    private static Vec3 at = Vec3.ZERO, before = Vec3.ZERO, told = Vec3.ZERO;
    private static float yaw, pitch, distance;
    /** So that the key that has ended it does not begin the next one. */
    private static int rest;

    private ShotCamera() {
    }

    static void listen(IEventBus bus) {
        Flight.listener = ShotCamera::hear;
        bus.addListener((ClientTickEvent.Post event) -> tick());
        bus.addListener(EventPriority.HIGHEST, (InputEvent.MouseButton.Pre event) -> {
            if (event.getAction() == InputConstants.PRESS && stop()) event.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (InputEvent.MouseScrollingEvent event) -> {
            if (stop()) event.setCanceled(true);
        });
        bus.addListener((InputEvent.Key event) -> {
            if (event.getAction() == InputConstants.PRESS) stop();
        });
        bus.addListener((ScreenEvent.Opening event) -> {
            if (stop() && event.getNewScreen() instanceof PauseScreen) event.setCanceled(true);
        });
        bus.addListener((RenderHandEvent event) -> {
            if (active) event.setCanceled(true);
        });
        bus.addListener((RenderGuiLayerEvent.Pre event) -> {
            if (active && event.getName().equals(VanillaGuiLayers.CROSSHAIR)) event.setCanceled(true);
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> active = asked = false);
    }

    static void ask() {
        if (active || rest > 0) return;
        asked = true;
        since = 0;
        PacketDistributor.sendToServer(new Follow(true));
    }

    /** Back to their own eyes. Returns whether it was anywhere else. */
    private static boolean stop() {
        boolean was = active;
        if ((active || asked) && Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new Follow(false));
        if (was) rest = 2;
        active = asked = false;
        level = null;
        return was;
    }

    private static void hear(Flight flight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (flight.news() == Flight.News.BEGINS) {
            if (!asked || minecraft.screen != null || minecraft.level == null) return;
            asked = false;
            active = true;
            shot = flight.shot();
            level = minecraft.level;
            stay = 0;
            told = at = before = flight.at();
            Camera camera = minecraft.gameRenderer.getMainCamera();
            yaw = camera.getYRot();
            pitch = Mth.clamp(camera.getXRot(), -90, 90);
            Entity entity = level.getEntity(shot);
            distance = DISTANCE + (entity == null ? 0 : entity.getBbWidth() * WIDER);
        }
        if (!active || flight.shot() != shot) return;
        since = 0;
        told = flight.at();
        if (flight.news() == Flight.News.IS_LOST) stop();
        else if (flight.news() == Flight.News.HITS) stay = 1;
    }

    private static void tick() {
        if (rest > 0) rest--;
        if (asked && ++since > PATIENCE) asked = false;
        if (!active) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) return;
        if (minecraft.level != level || minecraft.player == null || !minecraft.player.isAlive() || stay > STAY || stay == 0 && ++since > PATIENCE) {
            stop();
            return;
        }
        before = at;
        // It may have gone on through the wall by now, but that is where it has hit.
        if (stay > 0) {
            stay++;
            at = at.lerp(told, 0.6);
        } else at = level.getEntity(shot) instanceof Projectile entity && !entity.isRemoved() ? Chase.place(entity, at) : told;
    }

    public static boolean isActive() {
        return active;
    }

    /** What it looks at. */
    public static Vec3 at(float partialTick) {
        return before.lerp(at, partialTick);
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    public static float distance() {
        return distance;
    }

    /** The mouse has moved so far. Returns whether that is for the player, as it always is. */
    public static boolean turnsPlayer(double x, double y) {
        if (!active) return true;
        // As much as it would turn them.
        yaw += (float) x * 0.15F;
        pitch = Mth.clamp(pitch + (float) y * 0.15F, -90, 90);
        return false;
    }
}

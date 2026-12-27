package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.client.Tint;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

/**
 * What players see of the zinc Flicker that sits on them while they look through their own eyes:
 * its rods swing by at the lower edge of the screen, where they are in nobody's way.
 */
public final class RidingBars {
    private static final ResourceLocation TEXTURE = texture(""), GLOW = texture("_glow"), HEAT = texture("_heat");
    /** How much of the lower half of the screen they take up. */
    private static final float PEEK = 0.15F;
    /** The size of a rod, and half of the height of what a player sees of their hands one block away. */
    private static final float SIZE = 0.72F, EDGE = 0.7F;
    private static final ModelPart[] RODS = new ModelPart[4];
    private static float shown, spin, jolt, time = Float.NaN;

    private RidingBars() {
    }

    private static ResourceLocation texture(String layer) {
        return TheBrine.id("textures/entity/metal/zinc_flicker" + layer + ".png");
    }

    static void bake(ModelPart root) {
        for (int i = 0; i < RODS.length; i++) RODS[i] = root.getChild("rod" + i);
    }

    /** Called right before the hands of the player are drawn, in the same coordinates: x to the right, y up, and z towards the viewer. */
    public static void render(LocalPlayer player, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float now = player.tickCount + partialTick, passed = Float.isNaN(time) || now < time || now - time > 20 ? 0 : now - time;
        time = now;
        ZincFlicker guard = player.getFirstPassenger() instanceof ZincFlicker flicker && flicker.isAlive() ? flicker : null;
        // They come up from below, and sink back when it leaves.
        shown = Mth.approach(shown, guard == null ? 0 : 1, 0.1F * passed);
        if (shown <= 0 || RODS[0] == null) return;
        int guards = 0;
        if (guard != null) {
            spin = guard.getSpin(partialTick);
            jolt = 0;
            for (Entity rider = guard; rider instanceof ZincFlicker other; rider = other.getFirstPassenger()) {
                jolt = Math.max(jolt, other.jolt(partialTick));
                guards++;
            }
        } else spin += passed;
        int glow = Math.max(LightTexture.block(light), 9);
        int lit = LightTexture.pack(glow, LightTexture.sky(light));
        for (int ring = 0; ring < Math.max(1, Math.min(guards, 3)); ring++) ring(poseStack, buffers, lit, ring);
    }

    private static void ring(PoseStack poseStack, MultiBufferSource buffers, int light, int ring) {
        float turn = (ring & 1) == 0 ? 1 : -1;
        for (int i = 0; i < 6; i++) {
            float around = Mth.positiveModulo((i * Mth.TWO_PI / 6 + spin * 0.085F) * turn + ring * 0.5F, Mth.TWO_PI) - Mth.PI;
            // Those behind them are out of sight.
            if (Math.abs(around) > 1.75F) continue;
            float x = Mth.sin(around) * 1.35F, far = 0.8F + 0.2F * Mth.cos(around) + ring * 0.08F, half = SIZE / 4;
            float bob = Mth.sin(spin * 0.12F + i * 1.3F) * 0.015F, rise = Ease.smooth(shown);
            float top = far * (PEEK * rise + jolt * 0.05F - EDGE) + bob - (1 - rise) * 0.12F;
            poseStack.pushPose();
            poseStack.translate(x, top - half, -far);
            // It leans into its turn, with the end up that glows.
            poseStack.mulPose(new Quaternionf().rotationZ(Mth.PI + turn * (0.2F + 0.1F * Mth.cos(around))).rotateX(0.25F));
            poseStack.scale(SIZE, -SIZE, -SIZE);
            ModelPart rod = RODS[i % RODS.length];
            rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
            Tint.render(rod, poseStack, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFB0B0B0);
            if (jolt > 0.02F) Tint.render(rod, poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HEAT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Tint.color((int) (jolt * 230), -1));
            poseStack.popPose();
        }
    }
}

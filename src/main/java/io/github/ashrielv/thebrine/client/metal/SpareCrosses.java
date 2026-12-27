package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.metal.Rods;
import io.github.ashrielv.thebrine.metal.Spares;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws the crosses that a bronze Flicker has from those of tin, one on each side of it. */
final class SpareCrosses {
    /** Of a tin Flicker and of a tin blaze: the metal, and how it looks while it is hot. */
    private static final ResourceLocation[][] TEXTURES = {{texture("flicker"), texture("flicker_heat")}, {texture("blaze"), texture("blaze_heat")}};
    private static final float SIZE = 0.875F * BronzeMotions.SIZE;
    private static final ModelPart[] RODS = new ModelPart[4];

    private SpareCrosses() {
    }

    private static ResourceLocation texture(String name) {
        return TheBrine.id("textures/entity/metal/tin_" + name + ".png");
    }

    static void bake(ModelPart root) {
        for (int i = 0; i < RODS.length; i++) RODS[i] = root.getChild("rod" + i);
    }

    /** One rod with its middle here. It is bronze as far as it can be told, except for what it is made of. */
    static void rod(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Quaternionf turn, int look, float heat, int light) {
        ResourceLocation[] textures = TEXTURES[look >> 4 & 1];
        ModelPart rod = RODS[look & 3];
        if (rod == null) return;
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(turn);
        poseStack.scale(SIZE, SIZE * BronzeMotions.LENGTH, SIZE);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(textures[0])), light, OverlayTexture.NO_OVERLAY);
        if (heat > 0.02F) {
            poseStack.scale(1.01F, 1.01F, 1.01F);
            rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(textures[1])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (Math.min(heat, 1) * 255), -1));
        }
        poseStack.popPose();
    }

    private static Vec3 way(float yaw) {
        return Vec3.directionFromRotation(0, yaw);
    }

    static void render(BronzeFlicker flicker, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Spares spares = flicker.spares();
        if (!spares.has(0) && !spares.has(1) && !spares.has(2) && !spares.has(3)) return;
        int real = LevelRenderer.getLightColor(flicker.level(), BlockPos.containing(flicker.getEyePosition(partialTick))), light = LightTexture.pack(Math.max(LightTexture.block(real), 11), LightTexture.sky(real));
        float age = flicker.tickCount + partialTick, yaw = flicker.getViewYRot(partialTick), t = flicker.moves().ticks(partialTick);
        float ready = Ease.smooth(Math.max(Motion.value(flicker, BronzeMotions.GUARD), Motion.value(flicker, BronzeMotions.PRESS)));
        boolean swoops = flicker.moves().is(Move.SWOOP);
        float out = !swoops ? 0 : Ease.smooth(t, BronzeFlicker.WIND - 1, BronzeFlicker.WIND + 3) * (1 - Ease.smooth(t, BronzeFlicker.WIND + BronzeFlicker.SWING, BronzeFlicker.SWOOP_END - 1));
        for (int cross = 0; cross < Spares.CROSSES; cross++) {
            if (spares.isOut(cross)) continue;
            int side = cross == 0 ? -1 : 1;
            float ring = spares.ring(cross, partialTick), draw = Ease.smooth(spares.draw(cross, partialTick)), bob = Mth.sin(age * 0.17F + cross * 2.1F);
            Vec3 look = way(yaw), aside = way(yaw + side * 90);
            // Low and a little behind while nothing happens, and like the leaves of a door as soon as there is trouble.
            Vec3 at = aside.scale(Mth.lerp(ready, 0.74, 0.7)).add(look.scale(Mth.lerp(ready, -0.12, 0.26))).add(0, Mth.lerp(ready, 0.55, 0.74) + bob * 0.025, 0);
            float facing = yaw + side * Mth.lerp(ready, 78, 46) * (1 - draw), roll = bob * 0.05F - side * draw * 2.4F, heat = Math.max(ring, draw * 0.6F);
            at = at.add(look.scale(-0.5 * draw)).add(aside.scale(0.18 * draw)).add(0, 0.28 * draw, 0);
            if (ring > 0) {
                Vec3 push = way(facing);
                at = at.subtract(push.scale(ring * 0.16)).add(aside.scale(Mth.sin(age * 5.1F) * ring * 0.03));
            }
            Quaternionf turn = new Quaternionf().rotationY(-facing * Mth.DEG_TO_RAD).rotateZ(roll);
            if (out > 0) {
                // The three of them in a row, like a long arm that lags behind a little.
                double around = (Mth.rotLerp(partialTick, flicker.yBodyRotO, flicker.yBodyRot) + 90) * Mth.DEG_TO_RAD + BronzeFlicker.swing(t) - 0.13 * (cross + 1);
                Vec3 far = new Vec3(Math.cos(around), 0, Math.sin(around)).scale(1.75 + (cross + 1) * 1.15).add(0, 0.72, 0);
                at = at.lerp(far, out);
                turn.slerp(new Quaternionf().rotationY((float) (Math.PI / 2 - around)).rotateX(Mth.HALF_PI).rotateZ(-t * 0.45F), out);
                heat = Math.max(heat, out * 0.8F);
            }
            for (int half = 0; half < 2; half++) {
                int seat = cross * 2 + half;
                if (!spares.has(seat)) continue;
                Quaternionf held = new Quaternionf(turn).rotateZ((half * 2 - 1) * Mth.PI / 4);
                Vec3 place = at.add(new Vec3(turn.transform(new org.joml.Vector3f(0, 0, (half - 0.5F) * 0.125F))));
                float warm = heat;
                Rods.Arrival arrival = spares.arrival(seat);
                if (arrival != null) {
                    float share = Ease.smooth((flicker.tickCount - arrival.since() + partialTick) / Rods.ARRIVAL);
                    place = arrival.at().subtract(flicker.getPosition(partialTick)).lerp(place, share);
                    Quaternionf from = new Quaternionf(arrival.turn());
                    if (from.dot(held) < 0) from.mul(-1);
                    held = from.slerp(held, share);
                    warm = Math.max(warm, Ease.hit(share, 0.7F, 0.3F) * 0.8F);
                }
                rod(poseStack, buffers, place, held, spares.look(seat), warm, light);
            }
            if (ring > 0) Light.star(poseStack, buffers, at.add(way(facing).scale(0.12)), Math.round(ring * 8), Metal.TIN.flame, 0xFFFFFF, ring * 1.3F);
        }
    }
}

/*
 * Ported from ACPotionEffectLayer and ACRenderTypes of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: rearranged, and only the bubble.
 */
package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/** A wobbling cube of water with a shiny skin. */
public final class Bubble extends RenderStateShard {
    static final ResourceLocation SKIN = TheBrine.id("textures/entity/bubble.png");
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("textures/block/water_still.png");
    private static final int WATER_FRAMES = 32;
    @Nullable
    static ShaderInstance shader;

    private static final ShaderStateShard SHADER = new ShaderStateShard(() -> shader);
    private static final Function<ResourceLocation, RenderType> CULLED = Util.memoize(texture -> create("the_brine_bubble", texture, true));
    private static final Function<ResourceLocation, RenderType> TWO_SIDED = Util.memoize(texture -> create("the_brine_bubble_no_cull", texture, false));

    private Bubble() {
        super("the_brine_bubble", () -> {
        }, () -> {
        });
    }

    private static RenderType create(String name, ResourceLocation texture, boolean cull) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, cull, cull, RenderType.CompositeState.builder()
                .setShaderState(SHADER)
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(cull ? CULL : NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOutputState(ITEM_ENTITY_TARGET)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_DEPTH_WRITE)
                .createCompositeState(true));
    }

    /** Wobbles and shows both sides, for anything made of water. */
    static RenderType wobbling(ResourceLocation texture) {
        return TWO_SIDED.apply(texture);
    }

    static int waterColor(Entity entity) {
        return 0xFF000000 | entity.level().getBiome(entity.blockPosition()).value().getWaterColor();
    }

    /** Draws the bubble around the origin of the pose. */
    static void render(PoseStack poseStack, MultiBufferSource buffers, Entity entity, float size, float age, int light) {
        float frame = (int) (age * 0.4F) % WATER_FRAMES;
        cube(poseStack.last(), buffers.getBuffer(CULLED.apply(WATER)), size - 0.1F, size * 0.5F, frame / WATER_FRAMES, size * 0.5F / WATER_FRAMES,
                waterColor(entity) & 0xFFFFFF | 200 << 24, light);
        cube(poseStack.last(), buffers.getBuffer(TWO_SIDED.apply(SKIN)), size, 1, 0, 1, -1, light);
    }

    /** Only its skin, of any size. The larger it is, the coarser are its pixels, but not as much as that. */
    public static void skin(PoseStack poseStack, MultiBufferSource buffers, float size, int color, int light) {
        VertexConsumer buffer = buffers.getBuffer(TWO_SIDED.apply(SKIN));
        float half = size / 2, rim = Math.min(half, Math.max(0.4F, size / 12));
        float[] at = {-half, -half + rim, half - rim, half}, uv = {0, 0.3125F, 0.6875F, 1};
        for (Direction side : Direction.values()) {
            poseStack.pushPose();
            poseStack.mulPose(side.getRotation());
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                float[][] corners = {{at[i], half, at[j + 1]}, {at[i + 1], half, at[j + 1]}, {at[i + 1], half, at[j]}, {at[i], half, at[j]}};
                for (int k = 0; k < 4; k++) buffer.addVertex(poseStack.last(), corners[k][0], corners[k][1], corners[k][2]).setColor(color)
                        .setUv(uv[k == 1 || k == 2 ? i + 1 : i], uv[k < 2 ? j + 1 : j]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            }
            poseStack.popPose();
        }
    }

    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, float size, float u, float v, float vSize, int color, int light) {
        float a = -size / 2, b = size / 2;
        face(pose, buffer, new float[][]{{a, a, b}, {b, a, b}, {b, b, b}, {a, b, b}}, u, v, vSize, color, light);
        face(pose, buffer, new float[][]{{b, a, a}, {a, a, a}, {a, b, a}, {b, b, a}}, u, v, vSize, color, light);
        face(pose, buffer, new float[][]{{b, a, b}, {b, a, a}, {b, b, a}, {b, b, b}}, u, v, vSize, color, light);
        face(pose, buffer, new float[][]{{a, a, a}, {a, a, b}, {a, b, b}, {a, b, a}}, u, v, vSize, color, light);
        face(pose, buffer, new float[][]{{a, b, b}, {b, b, b}, {b, b, a}, {a, b, a}}, u, v, vSize, color, light);
        face(pose, buffer, new float[][]{{a, a, a}, {b, a, a}, {b, a, b}, {a, a, b}}, u, v, vSize, color, light);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float[][] corners, float u, float v, float vSize, int color, int light) {
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(pose, corners[i][0], corners[i][1], corners[i][2]).setColor(color)
                    .setUv(i == 1 || i == 2 ? u : 0, i < 2 ? v + vSize : v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }
}

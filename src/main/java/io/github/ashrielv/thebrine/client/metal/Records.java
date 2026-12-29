package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Music discs as they look from above. Their icons show them from the side, so each of them is stretched until it is round. */
final class Records {
    /** How many pixels a disc is wide, and what the middle of that is. */
    private static final int SIZE = 15, HALF = SIZE / 2;
    /** Half the height of an icon with the face of a disc in it, where the lowest two of ten rows are its edge, and where the middle of that face is. */
    private static final float FACE = 0.45F, MIDDLE = 0.45F;
    /** What is missing of a broken one. */
    private static final int DARK = 0xFF1C1C1C;
    private static final Map<Item, Disc> DISCS = new HashMap<>();

    /** @param colors by rows, or 0 for outside of it */
    private record Disc(ResourceLocation texture, int[] colors) {
    }

    private Records() {
    }

    /** The textures may be others now. */
    static void forget() {
        DISCS.values().forEach(disc -> Minecraft.getInstance().getTextureManager().release(disc.texture));
        DISCS.clear();
    }

    /** One pixel thick and flat, with its middle here, and each pixel of it as large as one of a block. */
    static void draw(ItemStack stack, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Disc disc = DISCS.computeIfAbsent(stack.getItem(), item -> make(stack));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutout(disc.texture));
        PoseStack.Pose pose = poseStack.last();
        float edge = SIZE / 32F, thick = 1 / 32F;
        face(buffer, pose, edge, thick, 1, light);
        face(buffer, pose, edge, -thick, -1, light);
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                if (disc.colors[y * SIZE + x] == 0) continue;
                for (int side = 0; side < 4; side++) {
                    int across = side == 0 ? 1 : side == 2 ? -1 : 0, along = side == 1 ? 1 : side == 3 ? -1 : 0, nextX = x + across, nextY = y + along;
                    if (nextX >= 0 && nextY >= 0 && nextX < SIZE && nextY < SIZE && disc.colors[nextY * SIZE + nextX] != 0) continue;
                    float u = (x + 0.5F) / SIZE, v = (y + 0.5F) / SIZE, middleX = (x - HALF + across * 0.5F) / 16, middleZ = (y - HALF + along * 0.5F) / 16, halfX = -along / 32F, halfZ = across / 32F;
                    vertex(buffer, pose, middleX - halfX, thick, middleZ - halfZ, u, v, across, 0, along, light);
                    vertex(buffer, pose, middleX + halfX, thick, middleZ + halfZ, u, v, across, 0, along, light);
                    vertex(buffer, pose, middleX + halfX, -thick, middleZ + halfZ, u, v, across, 0, along, light);
                    vertex(buffer, pose, middleX - halfX, -thick, middleZ - halfZ, u, v, across, 0, along, light);
                }
            }
        }
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose pose, float edge, float height, int up, int light) {
        for (int i = 0; i < 4; i++) {
            int corner = up > 0 ? i : 3 - i;
            boolean right = corner == 2 || corner == 3, low = corner == 1 || corner == 2;
            vertex(buffer, pose, right ? edge : -edge, height, low ? edge : -edge, right ? 1 : 0, low ? 1 : 0, 0, up, 0, light);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ, int light) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normalX, normalY, normalZ);
    }

    private static Disc make(ItemStack stack) {
        TextureAtlasSprite icon = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0).getParticleIcon();
        int width = icon.contents().width(), height = icon.contents().height(), left = width, right = -1, top = height, bottom = -1;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (isClear(icon.getPixelRGBA(0, x, y))) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
        }
        int[] colors = new int[SIZE * SIZE];
        NativeImage image = new NativeImage(SIZE, SIZE, true);
        float wide = right - left + 1, high = bottom - top + 1;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int across = x - HALF, along = y - HALF;
                if (across * across + along * along > (HALF + 0.4F) * (HALF + 0.4F)) continue;
                int color = 0;
                // What one half lacks may be there on the other.
                for (int turned = 1; right >= left && isClear(color) && turned >= -1; turned -= 2) {
                    int from = (int) (left + (turned * across / (float) SIZE + 0.5F) * wide), down = (int) (top + (turned * along * 2F / SIZE * FACE + MIDDLE) * high);
                    color = icon.getPixelRGBA(0, Math.clamp(from, left, right), Math.clamp(down, top, bottom));
                }
                colors[y * SIZE + x] = isClear(color) ? DARK : color | 0xFF000000;
                image.setPixelRGBA(x, y, colors[y * SIZE + x]);
            }
        }
        ResourceLocation name = TheBrine.id("disc/" + BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().replace(':', '/'));
        Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(image));
        return new Disc(name, colors);
    }

    private static boolean isClear(int color) {
        return FastColor.ABGR32.alpha(color) < 128;
    }
}

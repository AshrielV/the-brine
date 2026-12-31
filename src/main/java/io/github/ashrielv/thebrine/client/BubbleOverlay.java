package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.deck.Undertow;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** What a bubble looks like from the inside. */
final class BubbleOverlay {
    private static final ResourceLocation WATER = TheBrine.id("textures/misc/inside_bubble.png");

    private BubbleOverlay() {
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !player.hasEffect(Content.BUBBLED) && !(player.getVehicle() instanceof Undertow) || !minecraft.options.getCameraType().isFirstPerson()) return;
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        float light = LightTexture.getBrightness(player.level().dimensionType(), player.level().getMaxLocalRawBrightness(eyes));
        float yaw = -player.getYRot() / 64, pitch = player.getXRot() / 64;
        cover(graphics, WATER, yaw, pitch, 4, light, 0.3F);
        cover(graphics, Bubble.SKIN, 0, 0, 1, light, 1);
    }

    private static void cover(GuiGraphics graphics, ResourceLocation texture, float u, float v, float tiles, float light, float alpha) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(light, light, light, alpha);
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(pose, 0, graphics.guiHeight(), 0).setUv(u, v + tiles);
        buffer.addVertex(pose, graphics.guiWidth(), graphics.guiHeight(), 0).setUv(u + tiles, v + tiles);
        buffer.addVertex(pose, graphics.guiWidth(), 0, 0).setUv(u + tiles, v);
        buffer.addVertex(pose, 0, 0, 0).setUv(u, v);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}

package io.github.ashrielv.thebrine.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A sign on the plaque of a pylon that does not come from the picture with those of Create. */
public final class PlaqueIcon extends AllIcons {
    private final ResourceLocation picture;

    private PlaqueIcon(ResourceLocation picture) {
        super(0, 0);
        this.picture = picture;
    }

    public static AllIcons of(String name) {
        return new PlaqueIcon(TheBrine.id("textures/gui/" + name + ".png"));
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(this.picture, x, y, 0, 0, 0, 16, 16, 16, 16);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int color) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.text(this.picture));
        for (int i = 0; i < 4; i++) {
            float u = i / 2, v = i == 1 || i == 2 ? 1 : 0;
            buffer.addVertex(poseStack.last(), u, v, 0).setColor(0xFF000000 | color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
        }
    }
}

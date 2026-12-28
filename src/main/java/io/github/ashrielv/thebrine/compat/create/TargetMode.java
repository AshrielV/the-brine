package io.github.ashrielv.thebrine.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Whom a blaze in a pylon goes for. */
public enum TargetMode implements INamedIconOptions {
    HOSTILE("hostile"), ALL("all");

    private final String key;
    private final AllIcons icon;

    TargetMode(String name) {
        this.key = "the_brine.pylon.targets." + name;
        this.icon = new Icon(TheBrine.id("textures/gui/targets_" + name + ".png"));
    }

    @Override
    public AllIcons getIcon() {
        return this.icon;
    }

    @Override
    public String getTranslationKey() {
        return this.key;
    }

    /** One that does not come from the picture with those of Create. */
    private static final class Icon extends AllIcons {
        private final ResourceLocation picture;

        Icon(ResourceLocation picture) {
            super(0, 0);
            this.picture = picture;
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
}

package io.github.ashrielv.thebrine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.FastColor;

/** Drawing models in a color that is a single number, with the alpha in front. */
public final class Tint {
    private Tint() {
    }

    /** @param alpha from 0 to 255 */
    public static int color(int alpha, int rgb) {
        return alpha << 24 | rgb & 0xFFFFFF;
    }

    public static int color(float alpha, float red, float green, float blue) {
        return FastColor.ARGB32.color(channel(alpha), channel(red), channel(green), channel(blue));
    }

    private static int channel(float value) {
        return (int) (value * 255);
    }

    public static void render(ModelPart part, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        part.render(poseStack, buffer, light, overlay, red(color), green(color), blue(color), alpha(color));
    }

    public static void render(Model model, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        model.renderToBuffer(poseStack, buffer, light, overlay, red(color), green(color), blue(color), alpha(color));
    }

    public static float alpha(int color) {
        return FastColor.ARGB32.alpha(color) / 255F;
    }

    public static float red(int color) {
        return FastColor.ARGB32.red(color) / 255F;
    }

    public static float green(int color) {
        return FastColor.ARGB32.green(color) / 255F;
    }

    public static float blue(int color) {
        return FastColor.ARGB32.blue(color) / 255F;
    }
}

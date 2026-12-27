package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The glow of a sign that one of another metal has put some of its power into, in the color of that. */
public class RuneRenderer implements BlockEntityRenderer<InvarRune.Origin> {
    /** A bit more than how far the sign stands out. */
    private static final double OUT = 0.066;

    public RuneRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(InvarRune.Origin rune, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Metal metal = rune.metal();
        BlockState state = rune.getBlockState();
        if (metal == null || rune.getLevel() == null || !state.hasProperty(InvarRune.SIGN)) return;
        Direction face = state.getValue(InvarRune.FACING);
        int sign = state.getValue(InvarRune.SIGN), dots = InvarRune.dots(sign);
        // No two of them are in time with each other.
        float age = (rune.getLevel().getGameTime() % 24000) + partialTick + Math.floorMod(rune.getBlockPos().asLong() * 31, 97), breath = 0.5F + 0.5F * Mth.sin(age * 0.09F);
        for (int dot = 0; dot < dots; dot++) {
            // A bright spot runs along it all the time.
            float behind = Mth.positiveModulo(age * 0.5F - dot, dots + 14), hot = Math.max(0, 1 - behind / 5);
            InvarMotions.dot(poseStack, buffers, InvarRune.dot(face, sign, dot, OUT), face, 1 / 32.0, Light.mix(Light.mix(metal.flame, 0x000000, 0.22F * (1 - breath)), metal.core, Math.max(hot, breath * 0.25F)), 1);
        }
        Light.glow(poseStack, buffers, InvarRune.middle(face).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.12)), 0.95F + breath * 0.2F, metal.flame, 0.3F + breath * 0.2F);
    }
}

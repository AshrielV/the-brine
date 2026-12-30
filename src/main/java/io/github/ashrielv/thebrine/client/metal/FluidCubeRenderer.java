package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.metal.FluidCube;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** A piece of a pool with the same picture on it as the rest of that. */
public class FluidCubeRenderer extends EntityRenderer<FluidCube> {
    public FluidCubeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FluidCube cube, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Liquid.block(cube, cube.edge(partialTick), cube.turned(partialTick), cube.tickCount + partialTick, poseStack, buffers);
        super.render(cube, yaw, partialTick, poseStack, buffers, light);
    }

    /** It is larger than what the game takes it for. */
    @Override
    public boolean shouldRender(FluidCube cube, Frustum frustum, double x, double y, double z) {
        return cube.shouldRender(x, y, z) && frustum.isVisible(cube.getBoundingBox().inflate(3));
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(FluidCube cube) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

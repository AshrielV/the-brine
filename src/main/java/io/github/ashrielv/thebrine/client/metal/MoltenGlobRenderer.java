package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MoltenGlob;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A big drop that boils and wobbles as it flies, like the particles of lava. */
public class MoltenGlobRenderer extends EntityRenderer<MoltenGlob> {
    private static final int FRAMES = 3;

    public MoltenGlobRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(MoltenGlob glob, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        draw(poseStack, buffers, new Vec3(0, glob.getBbHeight() / 2, 0), 0.8F * glob.size(), glob.metal(), glob.tickCount + partialTick);
        super.render(glob, yaw, partialTick, poseStack, buffers, light);
    }

    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, Metal metal, float age) {
        int frame = (int) (age / 4) % FRAMES;
        float wobble = 1 + 0.08F * Mth.sin(age * 0.9F);
        Light.glow(poseStack, buffers, at, size * 2, metal.flame, 0.5F);
        Light.sprite(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(texture(metal))), at, size * wobble, Mth.sin(age * 0.23F) * 0.3F, -1, frame / (float) FRAMES, (frame + 1) / (float) FRAMES);
    }

    private static ResourceLocation texture(Metal metal) {
        return TheBrine.id("textures/entity/metal/" + metal.getSerializedName() + "_glob.png");
    }

    @Override
    public ResourceLocation getTextureLocation(MoltenGlob glob) {
        return texture(glob.metal());
    }
}

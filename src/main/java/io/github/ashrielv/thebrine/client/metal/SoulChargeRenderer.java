package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.SoulCharge;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws the blue fire that a bone blaze spits. */
public class SoulChargeRenderer extends EntityRenderer<SoulCharge> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/soul_charge.png");
    private static final RenderType FIRE = RenderType.entityTranslucentEmissive(TEXTURE);
    private static final int FRAMES = 4, COLOR = 0x1FC3C9;

    public SoulChargeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SoulCharge charge, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Vec3 middle = new Vec3(0, charge.getBbHeight() / 2, 0), way = charge.getDeltaMovement();
        float age = charge.tickCount + partialTick, frame = (int) age % FRAMES;
        if (way.lengthSqr() > 0.01) Light.streak(poseStack, buffers, middle.subtract(way.normalize().scale(Math.min(age * 0.8, 1.7))), middle, 0.24F, COLOR, 0.8F);
        Light.glow(poseStack, buffers, middle, 1.3F, COLOR, 0.7F);
        Light.sprite(poseStack, Overwater.of(buffers).getBuffer(FIRE), middle, 0.62F, 0, -1, frame / FRAMES, (frame + 1) / FRAMES);
        super.render(charge, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    protected int getBlockLightLevel(SoulCharge charge, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(SoulCharge charge) {
        return TEXTURE;
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Mote;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class MoteRenderer extends EntityRenderer<Mote> {
    public MoteRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Mote mote, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Light.flare(poseStack, buffers, new Vec3(0, mote.getBbHeight() / 2, 0), 0.5F, mote.gift().color, mote.gift().core, mote.tickCount + partialTick);
        super.render(mote, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Mote mote) {
        return TheBrine.id("textures/particle/glow.png");
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.SilverSpike;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A spike or a spear of silver that flies like an arrow. */
public class SilverSpikeRenderer extends EntityRenderer<SilverSpike> {
    private final SilverShape shape;
    private final float glow, shine;

    /** @param shine how far ahead of its middle the glow is, which should be where it is the widest */
    SilverSpikeRenderer(EntityRendererProvider.Context context, SilverShape shape, float glow, float shine) {
        super(context);
        this.shape = shape;
        this.glow = glow;
        this.shine = shine;
    }

    @Override
    public void render(SilverSpike spike, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float yRot = Mth.rotLerp(partialTick, spike.yRotO, spike.getYRot()) * Mth.DEG_TO_RAD, xRot = Mth.lerp(partialTick, spike.xRotO, spike.getXRot()) * Mth.DEG_TO_RAD;
        Vec3 way = new Vec3(Mth.sin(yRot) * Mth.cos(xRot), Mth.sin(xRot), Mth.cos(yRot) * Mth.cos(xRot)), at = new Vec3(0, spike.getBbHeight() / 2, 0);
        this.shape.draw(poseStack, Overwater.of(buffers).getBuffer(Extras.spikes()), at, way, spike.bulk(), 1);
        Light.glow(poseStack, buffers, at.add(way.scale(this.shine * spike.bulk())), this.glow * spike.bulk(), Metal.SILVER.flame, 0.25F);
        super.render(spike, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SilverSpike spike) {
        return TheBrine.id("textures/entity/metal/silver_spike.png");
    }
}

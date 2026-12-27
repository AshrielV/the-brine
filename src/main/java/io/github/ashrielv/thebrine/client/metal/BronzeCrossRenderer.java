package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.BronzeCross;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the thrown cross of a bronze Flicker, which spins like a disc. */
public class BronzeCrossRenderer extends EntityRenderer<BronzeCross> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/bronze_flicker.png"), HEAT = TheBrine.id("textures/entity/metal/bronze_flicker_heat.png");
    private static final float SCALE = 0.875F * BronzeMotions.SIZE;
    private final ModelPart[] rods = new ModelPart[2];

    public BronzeCrossRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        this.rods[0] = root.getChild("rod" + BronzeFlicker.LEFT);
        this.rods[1] = root.getChild("rod" + BronzeFlicker.RIGHT);
    }

    @Override
    public void render(BronzeCross cross, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Vec3 middle = cross.middle();
        float bounced = cross.bounced(partialTick), flash = bounced < 0 ? 0 : Ease.hit(bounced, 0, 6), heat = 0.35F + 0.65F * flash;
        for (int rod = 0; rod < 2; rod++) {
            if (cross.number() > 0) {
                Quaternionf turn = BronzeFlicker.turn(cross.heading(), cross.spin(partialTick), rod);
                SpareCrosses.rod(poseStack, buffers, middle.add(new Vec3(turn.transform(new Vector3f(0, 0, (rod - 0.5F) * 0.125F)))), turn, cross.look(rod), heat, light);
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(middle.x, middle.y, middle.z);
            poseStack.mulPose(BronzeFlicker.turn(cross.heading(), cross.spin(partialTick), rod));
            // One lies on top of the other.
            poseStack.translate(0, 0, (rod - 0.5F) * 0.125F);
            poseStack.scale(SCALE, SCALE * BronzeMotions.LENGTH, SCALE);
            this.rods[rod].render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
            poseStack.scale(1.01F, 1.01F, 1.01F);
            this.rods[rod].render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HEAT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (heat * 255), -1));
            poseStack.popPose();
        }
        // What the eye makes of its ends.
        Vec3 axis = new Vec3(BronzeFlicker.turn(cross.heading(), 0, 0).transform(new Vector3f(0, 0, 1)));
        Light.ring(poseStack, buffers, middle, axis, 0.31F, 0.09F, Metal.BRONZE.flame, 0.5F);
        Light.star(poseStack, buffers, middle, Math.round(flash * 7), Metal.BRONZE.flame, 0xFFFFFF, flash * 1.3F);
        super.render(cross, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    protected int getBlockLightLevel(BronzeCross cross, BlockPos pos) {
        return Math.max(13, super.getBlockLightLevel(cross, pos));
    }

    @Override
    public ResourceLocation getTextureLocation(BronzeCross cross) {
        return TEXTURE;
    }
}

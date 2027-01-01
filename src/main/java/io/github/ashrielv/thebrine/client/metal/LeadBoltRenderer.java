package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.LeadPin;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import io.github.ashrielv.thebrine.metal.LeadBolt;

/** The rods of lead that come out of a prism: large ones that still glow, and small ones that cool down in the wall. */
public class LeadBoltRenderer<T extends Entity> extends EntityRenderer<T> {
    private static final ResourceLocation COLD = TheBrine.id("textures/entity/metal/lead_blaze.png"), HOT = TheBrine.id("textures/entity/metal/lead_blaze_heat.png");
    private static final float LARGE = 3, SMALL = 0.95F, GAP = 0.22F;
    private static final int COOLING = 40;
    /** The one that all of them have in common. */
    @Nullable
    private static ModelPart rod;

    public LeadBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        rod = context.bakeLayer(MetalModel.LAYER).getChild("rod1");
    }

    /** A large one around this place that points this way. */
    static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Vec3 way, float grown, float heat, float bulk) {
        if (grown > 0.01F) draw(poseStack, buffers, at, way.toVector3f(), LARGE * bulk * (0.55F + 0.45F * grown), grown, heat, LightTexture.FULL_BRIGHT);
    }

    /** @param length how much of its length there is */
    private static void draw(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Vector3f way, float size, float length, float heat, int light) {
        if (rod == null) return;
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), way));
        poseStack.scale(size, size * length, size);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(COLD)), light, OverlayTexture.NO_OVERLAY);
        if (heat > 0) {
            poseStack.scale(1.01F, 1.01F, 1.01F);
            rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HOT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (Math.min(heat, 1) * 255), -1));
        }
        poseStack.popPose();
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) * Mth.DEG_TO_RAD, xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) * Mth.DEG_TO_RAD;
        Vector3f way = new Vector3f(Mth.sin(yRot) * Mth.cos(xRot), Mth.sin(xRot), Mth.cos(yRot) * Mth.cos(xRot));
        boolean small = entity instanceof LeadPin;
        float bulk = entity instanceof LeadPin pin ? pin.bulk() : entity instanceof LeadBolt bolt ? bolt.bulk() : 1;
        if (entity instanceof LeadPin pin && pin.isCold()) {
            // All of these are drawn together at once, so there can be hundreds.
            draw(poseStack, buffers, Vec3.ZERO, way, SMALL * bulk, 1, 0, light);
            super.render(entity, yaw, partialTick, poseStack, buffers, light);
            return;
        }
        float stuck = entity instanceof LeadPin pin ? pin.stuckTicks(partialTick) : -1, heat = stuck < 0 ? 1 : 1 - Math.min(stuck / COOLING, 1), quiver = stuck < 0 ? 0 : Mth.sin(stuck * 3.1F) * 0.16F * Math.max(0, 1 - stuck / 9);
        // The air behind it glows, as far back as it has come.
        int most = small ? 9 : 24, tail = stuck < 0 ? Math.min(most, (int) ((entity.tickCount + partialTick) * entity.getDeltaMovement().length() / GAP)) : 0;
        for (int i = 0; i < tail; i++) {
            float share = i / (float) most;
            Light.glow(poseStack, buffers, new Vec3(way).scale(0.3 - i * GAP), (small ? 0.6F : 2) * bulk * (1 - share * 0.7F), Light.mix(0xFFD08A, 0xD02A10, share * 1.6F), 0.7F * (1 - share));
        }
        if (!small) Light.glow(poseStack, buffers, Vec3.ZERO, 2.6F * bulk, Metal.IRON.flame, 0.8F);
        Vector3f turned = quiver == 0 ? way : new Quaternionf().rotationXYZ(quiver, 0, quiver * 0.6F).transform(new Vector3f(way));
        draw(poseStack, buffers, new Vec3(way).scale(stuck < 0 ? 0 : -0.12), turned, (small ? SMALL : LARGE) * bulk, 1, heat, stuck < COOLING ? LightTexture.pack(Math.max(LightTexture.block(light), (int) (15 * heat)), LightTexture.sky(light)) : light);
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return COLD;
    }
}

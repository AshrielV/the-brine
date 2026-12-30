package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Afterimage;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MithrilBlaze;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws what a mithril blaze leaves behind: exactly how it looked just there, pale and see-through, and then the spark that this folds up into. */
public class AfterimageRenderer extends EntityRenderer<Afterimage> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/mithril_blaze.png");
    private static final RenderType GHOST = RenderType.entityTranslucentEmissive(TEXTURE);
    private static final Map<Afterimage, Look> LOOKS = new WeakHashMap<>();
    /** How far the middle of the blaze is below the origin of its model, in blocks. */
    private static final float MIDDLE = 1.501F - 0.9F;

    /** How it looked. */
    private record Look(Pose pose, float yaw) {
    }

    private final MetalModel<MithrilBlaze> model;

    public AfterimageRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new MetalModel<>(context.bakeLayer(MetalModel.LAYER), MetalBlaze.RODS, -1, (blaze, now) -> {
        });
    }

    static void forgetAll() {
        LOOKS.clear();
    }

    private static Look look(Afterimage image, float partialTick) {
        Look look = LOOKS.get(image);
        if (look != null) return look;
        Pose pose = new Pose(MetalBlaze.RODS, -1);
        float yaw = 0;
        if (image.level().getEntity(image.source()) instanceof MithrilBlaze blaze && Motion.shown(blaze, 0) != null) {
            for (int i = 0; i < pose.parts.length; i++) pose.parts[i].set(Motion.shown(blaze, i));
            yaw = Mth.rotLerp(partialTick, blaze.yBodyRotO, blaze.yBodyRot);
        } else {
            // Nobody has seen the blaze itself.
            for (int i = 0; i < MetalBlaze.RODS; i++) {
                float around = i * Mth.HALF_PI + i / 4;
                pose.rod(i).at(Mth.cos(around) * (9 - i / 4 * 2), 2 + i / 4 * 6, Mth.sin(around) * (9 - i / 4 * 2));
            }
        }
        LOOKS.put(image, look = new Look(pose, yaw));
        return look;
    }

    @Override
    public void render(Afterimage image, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float sparks = image.sparks(partialTick), age = image.tickCount + partialTick;
        Vec3 middle = new Vec3(0, image.getBbHeight() / 2, 0);
        if (sparks < 0 && !image.isGift()) this.ghost(image, age, sparks, partialTick, middle, poseStack, buffers);
        else {
            Vec3 here = image.getPosition(partialTick);
            List<Vec3> places = new ArrayList<>();
            places.add(here.add(middle));
            image.trail().forEach(places::add);
            Light.pixelTrail(poseStack, buffers, here, places, Afterimage.TRAIL, Metal.MITHRIL.flame, Metal.MITHRIL.core, 0.95F);
            // Its points grow and shrink, one step at a time.
            int beat = (int) (age * 0.7F) % 4;
            Light.star(poseStack, buffers, middle, beat == 0 ? 2 : beat == 2 ? 4 : 3, Metal.MITHRIL.flame, 0xFFFFFF, Math.min(1, 0.4F + sparks * 0.2F));
        }
        super.render(image, yaw, partialTick, poseStack, buffers, light);
    }

    private void ghost(Afterimage image, float age, float sparks, float partialTick, Vec3 middle, PoseStack poseStack, MultiBufferSource buffers) {
        Look look = look(image, partialTick);
        float fold = Ease.in(-sparks, Afterimage.FOLD, 0), alpha = Mth.lerp(Ease.part(age, 0, 8), 0.85F, 0.42F + 0.05F * Mth.sin(age * 1.9F)) + fold * 0.4F;
        for (int i = 0; i < this.model.pose.parts.length; i++) {
            Pose.Part part = this.model.pose.parts[i];
            part.set(look.pose.parts[i]);
            // All of it falls into its middle.
            part.at.lerp(new Vector3f(0, MIDDLE * 16, 0), fold * 0.92F);
            part.size *= 1 - fold * 0.75F;
        }
        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - look.yaw + fold * 200));
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -MIDDLE, 0);
        this.model.draw(poseStack, Overwater.of(buffers).getBuffer(GHOST), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (255 * Mth.clamp(alpha, 0, 1)), Light.mix(Metal.MITHRIL.flame, 0xFFFFFF, 0.5F)), MetalModel.Pass.NORMAL);
        Entity source = image.level().getEntity(image.source());
        if (Rainbow.isOn(source)) this.model.draw(poseStack, Overwater.of(buffers).getBuffer(Rainbow.of(source)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Rainbow.color(source, partialTick, alpha), MetalModel.Pass.RAINBOW);
        poseStack.popPose();
        if (fold <= 0) return;
        Light.glow(poseStack, buffers, middle, 0.5F + fold * 1.1F, Metal.MITHRIL.flame, fold * 0.8F);
        Light.star(poseStack, buffers, middle, (int) (fold * 6), Metal.MITHRIL.flame, 0xFFFFFF, fold);
    }

    @Override
    protected int getBlockLightLevel(Afterimage image, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(Afterimage image) {
        return TEXTURE;
    }
}

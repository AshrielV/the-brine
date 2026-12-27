package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.Tint;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeRod;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.Metal;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws a rod that a bronze blaze has sent out, and the flame that burns on it like on a torch. */
public class BronzeRodRenderer extends EntityRenderer<BronzeRod> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/bronze_blaze.png"), HEAT = TheBrine.id("textures/entity/metal/bronze_blaze_heat.png");
    /** Ticks until it is where it really is. */
    private static final float LAUNCH = 4;
    private static final TinMotions.Place NONE = new TinMotions.Place(Vec3.ZERO, new Quaternionf());
    /** Where the blaze held it when it left, seen from where it was itself. */
    private final Map<BronzeRod, TinMotions.Place> launches = new WeakHashMap<>();
    private final ModelPart[] rods = new ModelPart[4];

    public BronzeRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
    }

    @Override
    public void render(BronzeRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        BronzeRod.State state = entity.state();
        float age = entity.tickCount + partialTick, since = entity.stateTicks(partialTick), left = 0;
        boolean stands = state == BronzeRod.State.STANDING || state == BronzeRod.State.LIT;
        // It still quivers from the impact.
        float quiver = stands ? Mth.sin(age * 2.7F) * (float) Math.exp(-(since + (state == BronzeRod.State.LIT ? 9 : 0)) * 0.24F) * 0.32F : 0;
        Vec3 pointing = entity.pointing(partialTick), shown = entity.middle();
        if (stands) {
            Vec3 foot = shown.add(0, -0.25, 0);
            pointing = new Vec3(quiver, -1, quiver * 0.6).normalize();
            shown = foot.subtract(pointing.scale(0.25));
        }
        Quaternionf turn = ElectrumRod.turn(pointing);
        TinMotions.Place launch = this.launches.computeIfAbsent(entity, rod -> this.launch(rod, partialTick));
        if (launch != NONE) left = 1 - Ease.smooth(age / LAUNCH);
        if (left > 0) {
            shown = shown.add(launch.at().scale(left));
            turn = new Quaternionf(turn).slerp(launch.turn(), left);
        }
        float heat = switch (state) {
            case FLYING -> 0.35F;
            case FALLING -> 0.35F + 0.6F * Ease.part(since, 0, 6);
            case STANDING -> 0.3F + 0.6F * (float) Math.exp(-since * 0.2F);
            case LIT -> 0.4F + 0.1F * Mth.sin(age * 0.3F);
            case RETURNING -> Math.max(0.2F, 1 - since / 20);
        };
        if (stands) {
            float hit = state == BronzeRod.State.STANDING ? Ease.hit(since, 0, 9) : 0;
            Light.pixelRing(poseStack, buffers, new Vec3(0, shown.y - 0.12, 0), 0.2F + (1 - hit) * 0.8F, 0.9F, Metal.BRONZE.flame, Metal.BRONZE.core, hit * 0.9F);
        }
        if (state == BronzeRod.State.LIT) {
            float lit = Ease.over(since, 0, 7), flare = Ease.hit(since, 0, 9);
            BronzeFire.draw(poseStack, buffers, shown.subtract(pointing.scale(0.48)), 0.5F * lit, age, flare * 0.8F);
            // The ground glows until somebody has come out of it.
            float rise = 1 - Ease.part(since, 26, 40);
            Light.pixelRing(poseStack, buffers, new Vec3(0, shown.y - 0.13, 0), 0.5F + 0.03F * Mth.sin(age * 0.6F), 0.7F, Metal.BRONZE.flame, Metal.BRONZE.core, Math.min(lit, rise) * 0.7F);
        }

        poseStack.pushPose();
        poseStack.translate(shown.x, shown.y, shown.z);
        poseStack.mulPose(turn);
        ModelPart rod = this.rods[entity.slot() & 3];
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        poseStack.scale(1.01F, 1.01F, 1.01F);
        Tint.render(rod, poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HEAT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, Tint.color((int) (Math.min(heat, 1) * 255), -1));
        Rainbow.paint(entity.master(), partialTick, poseStack, buffers, rod, heat);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    private TinMotions.Place launch(BronzeRod rod, float partialTick) {
        BronzeBlaze master = rod.master();
        if (rod.tickCount > 2 || master == null) return NONE;
        TinMotions.Place place = TinMotions.place(master, rod.slot(), partialTick);
        if (place == null) return NONE;
        Vec3 off = place.at().subtract(rod.getPosition(partialTick)).subtract(rod.middle());
        return off.lengthSqr() > 9 ? NONE : new TinMotions.Place(off, place.turn());
    }

    @Override
    protected int getBlockLightLevel(BronzeRod rod, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(BronzeRod rod) {
        return TEXTURE;
    }
}

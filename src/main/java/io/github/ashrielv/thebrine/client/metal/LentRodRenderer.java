package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.LentRod;
import io.github.ashrielv.thebrine.metal.Loans;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws a copper rod on the corner of a field of force, and on its way there and back. */
public class LentRodRenderer extends EntityRenderer<LentRod> {
    private static final int STAGES = 8;
    private static final Look FLICKER = new Look("flicker"), BLAZE = new Look("blaze");
    /** Ticks until it is where it really is, ticks for it to swing itself in on a corner, and how large those of a Flicker are. */
    private static final float LAUNCH = 5, SETTLE = 9, SMALL = 0.875F;
    private static final TinMotions.Place NONE = new TinMotions.Place(Vec3.ZERO, new Quaternionf());
    private final Map<LentRod, TinMotions.Place> launches = new WeakHashMap<>();
    private final ModelPart[] rods = new ModelPart[4];

    private record Look(ResourceLocation metal, ResourceLocation heat, ResourceLocation[] patina) {
        Look(String kind) {
            this(texture(kind, ""), texture(kind, "_heat"), new ResourceLocation[STAGES]);
            for (int i = 0; i < STAGES; i++) this.patina[i] = texture(kind, "_patina_" + (i + 1));
        }

        private static ResourceLocation texture(String kind, String layer) {
            return TheBrine.id("textures/entity/metal/copper_" + kind + layer + ".png");
        }
    }

    public LentRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
    }

    @Override
    public void render(LentRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Loans master = entity.master();
        boolean blaze = master != null && master.mob() instanceof MetalBlaze, guards = entity.state() == LentRod.State.GUARDING;
        Look look = blaze ? BLAZE : FLICKER;
        float age = entity.tickCount + partialTick, since = entity.stateTicks(partialTick), size = blaze ? 1 : SMALL, heat, stretch = 1;
        Vec3 pointing = entity.pointing(partialTick), shown = entity.shown(partialTick);
        Quaternionf turn = ElectrumRod.turn(pointing);
        if (guards) {
            // It snaps into its place like a bolt, and hangs there breathing a little.
            float swing = 1 - Ease.part(since, 0, SETTLE), bump = Ease.hit(since, 0, 6);
            turn.mul(new Quaternionf().rotationX(Mth.sin(since * 1.1F) * 0.7F * swing * swing));
            stretch = 1 - 0.3F * bump;
            shown = shown.add(pointing.scale(Mth.sin(age * 0.12F + entity.corner() * 1.9F) * 0.03));
            heat = 0.15F + 0.6F * bump;
        } else {
            // End over end through the air.
            turn.mul(new Quaternionf().rotationX(age * (entity.state() == LentRod.State.RETURNING ? 0.95F : 0.7F)));
            heat = 0.5F;
        }
        TinMotions.Place launch = this.launches.computeIfAbsent(entity, rod -> launch(rod, partialTick));
        float left = launch == NONE ? 0 : 1 - Ease.smooth(age / LAUNCH);
        if (left > 0) {
            shown = shown.add(launch.at().scale(left));
            turn = new Quaternionf(turn).slerp(launch.turn(), left);
        }
        Light.glow(poseStack, buffers, shown, 0.45F + heat * 0.6F, Metal.COPPER.flame, 0.2F + heat * 0.35F);
        ModelPart rod = this.rods[entity.slot() % this.rods.length];
        poseStack.pushPose();
        poseStack.translate(shown.x, shown.y, shown.z);
        poseStack.mulPose(turn);
        poseStack.scale(size, size * stretch, size);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(look.metal)), light, OverlayTexture.NO_OVERLAY);
        // As green as the one it belongs to.
        int stage = master != null && master.mob() instanceof CopperMob copper ? Math.round(copper.oxidation() * STAGES) : 0;
        if (stage > 0) rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(look.patina[stage - 1])), light, OverlayTexture.NO_OVERLAY);
        poseStack.scale(1.01F, 1.01F, 1.01F);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(look.heat)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (heat * 255), -1));
        if (master != null) Rainbow.paint(master.mob(), partialTick, poseStack, buffers, rod, heat);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    /** Where its owner had it when it left, seen from where it was itself. */
    private static TinMotions.Place launch(LentRod rod, float partialTick) {
        Loans master = rod.master();
        if (rod.tickCount > 2 || master == null) return NONE;
        TinMotions.Place place = TinMotions.place(master.mob(), rod.slot(), partialTick);
        if (place == null) return NONE;
        Vec3 off = place.at().subtract(rod.getPosition(partialTick)).subtract(0, rod.getBbHeight() / 2, 0);
        return off.lengthSqr() > 9 ? NONE : new TinMotions.Place(off, place.turn());
    }

    @Override
    protected int getBlockLightLevel(LentRod rod, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(LentRod rod) {
        return FLICKER.metal;
    }
}

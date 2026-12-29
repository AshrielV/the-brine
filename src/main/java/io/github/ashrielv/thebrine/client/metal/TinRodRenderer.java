package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Scavengers;
import io.github.ashrielv.thebrine.metal.TinRod;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws a rod that is out on its own, from where its mob lets go of it. */
public class TinRodRenderer extends EntityRenderer<TinRod> {
    private static final ResourceLocation[] FLICKER = textures("flicker", "", "_heat", "_glow"), BLAZE = textures("blaze", "", "_heat");
    private static final ResourceLocation BRONZE = TheBrine.id("textures/entity/metal/bronze_blaze.png"), BRONZE_HEAT = TheBrine.id("textures/entity/metal/bronze_blaze_heat.png");
    /** Ticks until it is where it really is. */
    private static final float LAUNCH = 5;
    private static final int LIGHT = 9;
    /** Where the mob held it when it left, seen from where it was itself. */
    private final Map<TinRod, TinMotions.Place> launches = new WeakHashMap<>();
    private static final TinMotions.Place NONE = new TinMotions.Place(Vec3.ZERO, new Quaternionf());

    private final ModelPart[] rods = new ModelPart[4];
    private final ItemRenderer items;

    public TinRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
        this.items = context.getItemRenderer();
        this.shadowRadius = 0.15F;
    }

    private static ResourceLocation[] textures(String kind, String... layers) {
        ResourceLocation[] textures = new ResourceLocation[layers.length];
        for (int i = 0; i < layers.length; i++) textures[i] = TheBrine.id("textures/entity/metal/tin_" + kind + layers[i] + ".png");
        return textures;
    }

    @Override
    public void render(TinRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Vec3 at = entity.middle(partialTick);
        Quaternionf turn = entity.turn(partialTick);
        TinMotions.Place launch = this.launches.computeIfAbsent(entity, rod -> this.launch(rod, at, partialTick));
        float age = entity.tickCount + partialTick, left = launch == NONE ? 0 : 1 - Ease.smooth(age / LAUNCH);
        Vec3 shown = at.add(launch.at().scale(left));
        if (left > 0) turn = new Quaternionf(turn).slerp(launch.turn(), left);

        float bronze = Ease.smooth(entity.bronze(partialTick)), since = entity.stateTicks(partialTick);
        TinRod.State state = entity.state();
        if (entity.isPlanted()) {
            // It still quivers from the impact.
            float quiver = Mth.sin(age * 2.7F) * (float) Math.exp(-(since + (state == TinRod.State.LIT ? 9 : 0)) * 0.24F) * 0.32F;
            Vec3 pointing = new Vec3(quiver, -1, quiver * 0.6).normalize();
            shown = new Vec3(0, TinRod.PLANTED - 0.25, 0).subtract(pointing.scale(0.25));
            turn = ElectrumRod.turn(pointing);
            if (state == TinRod.State.LIT) {
                BronzeFire.draw(poseStack, buffers, shown.subtract(pointing.scale(0.48)), 0.46F * Ease.over(since, 0, 7), age, Ease.hit(since, 0, 9) * 0.8F);
                float rise = 1 - Ease.part(since, 26, 40);
                Light.pixelRing(poseStack, buffers, new Vec3(0, 0.04, 0), 0.45F + 0.03F * Mth.sin(age * 0.6F), 0.7F, Metal.BRONZE.flame, Metal.BRONZE.core, Math.min(Ease.smooth(since, 0, 7), rise) * 0.7F);
            }
        }
        // It glows while it changes.
        float change = Mth.sin(Mth.PI * Mth.clamp(entity.bronze(partialTick), 0, 1));

        ResourceLocation[] textures = entity.isOfBlaze() ? BLAZE : FLICKER;
        int overlay = OverlayTexture.pack(0, entity.hurtTime > 0);
        ModelPart rod = this.rods[entity.design()];
        float size = entity.scale(), heat = entity.isHasty() ? 0.75F + 0.25F * Mth.sin(age * 1.7F) : Math.max(0, 1 - age / 12) * 0.6F;
        if (entity.isHasty()) Light.glow(poseStack, buffers, shown, 1.1F, Metal.TIN.flame, 0.4F);
        poseStack.pushPose();
        poseStack.translate(shown.x, shown.y, shown.z);
        poseStack.mulPose(turn);
        poseStack.scale(size, size, size);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(bronze >= 1 ? BRONZE : textures[0])), light, overlay);
        if (bronze > 0.02F) {
            poseStack.scale(1.005F, 1.005F, 1.005F);
            if (bronze < 1) rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(BRONZE)), light, overlay, FastColor.ARGB32.color((int) (bronze * 255), -1));
            float hot = Math.max(change * 0.5F, state == TinRod.State.LIT ? 0.4F + 0.1F * Mth.sin(age * 0.3F) : bronze * 0.25F);
            rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(BRONZE_HEAT)), LightTexture.FULL_BRIGHT, overlay, FastColor.ARGB32.color((int) (hot * 255), -1));
        }
        if (heat > 0.02F) {
            poseStack.scale(1.01F, 1.01F, 1.01F);
            rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(textures[1])), LightTexture.FULL_BRIGHT, overlay, FastColor.ARGB32.color((int) (heat * 255), -1));
        }
        Scavengers crew = entity.crew();
        Rainbow.paint(crew != null && crew.pylon().soul() != null ? PylonRenderer.face(crew.pylon().soul()) : entity.master(), partialTick, poseStack, buffers, rod, heat);
        if (!entity.isOfBlaze() && bronze < 0.5F) rod.render(poseStack, buffers.getBuffer(RenderType.eyes(textures[2])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFC0C0C0);
        poseStack.popPose();

        if (!entity.load().isEmpty()) {
            // On top of it, like something that is carried on a finger.
            poseStack.pushPose();
            poseStack.translate(0, 0.62 + Mth.sin(age * 0.5F) * 0.04, 0);
            poseStack.mulPose(new Quaternionf().rotationY(age * 0.12F));
            this.items.renderStatic(entity.load(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId());
            poseStack.popPose();
        }
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    private TinMotions.Place launch(TinRod rod, Vec3 at, float partialTick) {
        Mob master = rod.master();
        Scavengers crew = master == null ? rod.crew() : null;
        if (rod.tickCount > 2 || master == null && crew == null) return NONE;
        TinMotions.Place place = crew != null ? PylonActs.place(crew, rod.slot()) : TinMotions.place(master, rod.slot(), partialTick);
        if (place == null) return NONE;
        Vec3 off = place.at().subtract(rod.getPosition(partialTick)).subtract(at);
        return off.lengthSqr() > 9 ? NONE : new TinMotions.Place(off, place.turn());
    }

    @Override
    protected int getBlockLightLevel(TinRod rod, BlockPos pos) {
        return rod.isOfBlaze() || rod.isPlanted() ? 15 : Math.max(LIGHT, super.getBlockLightLevel(rod, pos));
    }

    @Override
    public ResourceLocation getTextureLocation(TinRod rod) {
        return (rod.isOfBlaze() ? BLAZE : FLICKER)[0];
    }
}

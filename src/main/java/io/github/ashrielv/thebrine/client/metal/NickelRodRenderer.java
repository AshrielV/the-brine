package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Arms;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.NickelRod;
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

/** Draws a rod that a nickel Flicker or blaze has sent out, and the tether that holds it. */
public class NickelRodRenderer extends EntityRenderer<NickelRod> {
    private static final ResourceLocation FLICKER = TheBrine.id("textures/entity/metal/nickel_flicker.png"), FLICKER_HEAT = TheBrine.id("textures/entity/metal/nickel_flicker_heat.png");
    private static final ResourceLocation BLAZE = TheBrine.id("textures/entity/metal/nickel_blaze.png"), BLAZE_HEAT = TheBrine.id("textures/entity/metal/nickel_blaze_heat.png");
    /** Ticks until it is where it really is, how large it is drawn while it is held, and how much larger out there, as it is far away then. */
    private static final float LAUNCH = 4, SMALL = 0.875F, GROWN = 1.3F;
    private static final TinMotions.Place NONE = new TinMotions.Place(Vec3.ZERO, new Quaternionf());
    private final Map<NickelRod, TinMotions.Place> launches = new WeakHashMap<>();
    private final ModelPart[] rods = new ModelPart[4];

    public NickelRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
    }

    @Override
    public void render(NickelRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        NickelRod.State state = entity.state();
        Arms master = entity.master();
        boolean blaze = master != null && master.mob() instanceof MetalBlaze;
        float age = entity.tickCount + partialTick, since = entity.stateTicks(partialTick), pull = entity.pull(partialTick), jolt = entity.jolt(partialTick);
        Vec3 pointing = entity.pointing(partialTick), shown = entity.middle();
        Quaternionf turn = ElectrumRod.turn(pointing);
        float heat = 0.25F, held = blaze ? 1 : SMALL, size = held * GROWN;
        if (state == NickelRod.State.WINDING) {
            // It trembles more and more.
            float drawn = Ease.part(since, 0, NickelRod.WIND_UP);
            heat = 0.25F + 0.6F * drawn;
            shown = shown.add(Mth.sin(age * 4.7F) * 0.03 * drawn, Mth.sin(age * 5.9F) * 0.03 * drawn, Mth.cos(age * 5.1F) * 0.03 * drawn);
        } else if (state == NickelRod.State.STRIKING) heat = 1;
        else if (state == NickelRod.State.REACHING) {
            // It never hangs there quite still.
            turn.premul(new Quaternionf().rotationXYZ(Mth.sin(age * 0.21F) * 0.16F, 0, Mth.cos(age * 0.17F) * 0.16F));
            heat = 0.25F + 0.5F * Ease.hit(since, 0, 12);
        } else if (state == NickelRod.State.GRIPPING) {
            heat = 0.65F + 0.2F * Mth.sin(age * 0.8F);
            shown = shown.add(Mth.sin(age * 4.1F) * 0.015, Mth.sin(age * 5.3F) * 0.015, Mth.cos(age * 4.7F) * 0.015);
        }
        if (jolt > 0) {
            turn.premul(new Quaternionf().rotationXYZ(Mth.sin(age * 2.6F) * jolt * 0.9F, 0, Mth.cos(age * 2.2F) * jolt * 0.9F));
            heat = Math.max(heat, jolt);
        }
        TinMotions.Place launch = this.launches.computeIfAbsent(entity, rod -> launch(rod, partialTick));
        float left = launch == NONE ? 0 : 1 - Ease.smooth(age / LAUNCH);
        if (left > 0) {
            shown = shown.add(launch.at().scale(left));
            turn = new Quaternionf(turn).slerp(launch.turn(), left);
            size = Mth.lerp(left, size, held);
        }
        if (master != null) {
            Vec3 socket = NickelMotions.socket(master, entity.arm(), partialTick);
            Vec3 end = shown.subtract(pointing.scale(0.22 * size));
            float strength = (0.8F + 0.2F * Mth.sin(age * 0.9F)) * (1 - jolt * 0.5F * (((int) age & 1) == 0 ? 1 : 0));
            Tether.draw(poseStack, buffers, socket.subtract(entity.getPosition(partialTick)), end, entity.getId(), age, pull, strength);
        }
        Light.glow(poseStack, buffers, shown, 0.6F + heat * 0.7F, Tether.color(pull), 0.3F + heat * 0.5F);
        poseStack.pushPose();
        poseStack.translate(shown.x, shown.y, shown.z);
        poseStack.mulPose(turn);
        poseStack.scale(size, size * (state == NickelRod.State.STRIKING ? 1.25F : 1), size);
        ModelPart rod = this.rods[master == null ? 0 : master.rod(entity.arm()) % this.rods.length];
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(blaze ? BLAZE : FLICKER)), light, OverlayTexture.pack(OverlayTexture.u(0), jolt > 0.5F));
        poseStack.scale(1.01F, 1.01F, 1.01F);
        rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(blaze ? BLAZE_HEAT : FLICKER_HEAT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (Math.min(heat, 1) * 255), -1));
        if (master != null) Rainbow.paint(master.mob(), partialTick, poseStack, buffers, rod, heat);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    /** Where its owner held it when it left, seen from where it was itself. */
    private static TinMotions.Place launch(NickelRod rod, float partialTick) {
        Arms master = rod.master();
        if (rod.tickCount > 2 || master == null) return NONE;
        TinMotions.Place place = TinMotions.place(master.mob(), master.rod(rod.arm()), partialTick);
        if (place == null) return NONE;
        Vec3 off = place.at().subtract(rod.getPosition(partialTick)).subtract(rod.middle());
        return off.lengthSqr() > 9 ? NONE : new TinMotions.Place(off, place.turn());
    }

    @Override
    protected int getBlockLightLevel(NickelRod rod, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(NickelRod rod) {
        return FLICKER;
    }
}

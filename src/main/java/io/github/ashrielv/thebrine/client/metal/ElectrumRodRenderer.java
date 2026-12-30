package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.ElectrumRod;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws a rod that an electrum blaze has shot, and the lightning that ties it to the others. */
public class ElectrumRodRenderer extends EntityRenderer<ElectrumRod> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/electrum_blaze.png"), HEAT = TheBrine.id("textures/entity/metal/electrum_blaze_heat.png");
    /** Ticks until it is where it really is. */
    private static final float LAUNCH = 3;
    /** Half of its length. */
    private static final double HALF = 0.25;
    private static final TinMotions.Place NONE = new TinMotions.Place(Vec3.ZERO, new Quaternionf());
    /** Where the blaze held it when it left, seen from where it was itself. */
    private final Map<ElectrumRod, TinMotions.Place> launches = new WeakHashMap<>();
    private final ModelPart[] rods = new ModelPart[4];

    public ElectrumRodRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
    }

    @Override
    public void render(ElectrumRod entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        ElectrumRod.State state = entity.state();
        float age = entity.tickCount + partialTick, since = entity.stateTicks(partialTick), left = 0;
        Vec3 pointing = pointing(entity, partialTick), end = end(entity, partialTick), shown = end.add(pointing.scale(HALF));
        Quaternionf turn = ElectrumRod.turn(pointing);
        TinMotions.Place launch = this.launches.computeIfAbsent(entity, rod -> this.launch(rod, partialTick));
        if (launch != NONE) left = 1 - Ease.smooth(age / LAUNCH);
        if (left > 0) {
            shown = shown.add(launch.at().scale(left));
            turn = new Quaternionf(turn).slerp(launch.turn(), left);
        }
        float heat = switch (state) {
            case FLYING -> 0.35F;
            case LODGED -> entity.isHidden() ? entity.jolt(partialTick) * 0.8F : 0.3F + 0.4F * (float) Math.exp(-since * 0.2F);
            case SHAKING -> 0.3F + 0.7F * Mth.clamp(since / ElectrumBlaze.CHARGE, 0, 1);
            case STRIKING -> 1;
            case RETURNING -> Math.max(0.2F, 1 - since / 20);
        };

        float strength = state == ElectrumRod.State.LODGED ? Ease.part(since, 0, 3) : 1;
        Vec3 here = entity.getPosition(partialTick);
        for (ElectrumRod other : entity.tied()) {
            Vec3 there = other.getPosition(partialTick).subtract(here).add(end(other, partialTick));
            long seed = entity.getId() * 131L + other.getId();
            // Between two that stick in the floor it would not be seen in there. The same goes for the ceiling.
            double down = pointing.y, otherDown = other.pointing(partialTick).y;
            Vec3 into = down * otherDown > 0 ? new Vec3(0, Math.signum(down), 0) : Vec3.ZERO;
            float width = Lightning.WIDTH * (0.9F + 0.2F * Mth.sin(age * 1.3F + entity.getId()));
            if (entity.isSilver()) Lightning.draw(poseStack, buffers, end, there, seed * 7919 + (long) (age / 2.5F), width, strength, 0, 1, into, 0xC9D4F0, 0xFFFFFF);
            else Lightning.draw(poseStack, buffers, end, there, seed * 7919 + (long) (age / 2.5F), width, strength, into);
        }
        if (entity.isSilver()) {
            // Deeper in the ground than a rod, with nothing but its end out there.
            SilverShape.SPIKE.draw(poseStack, Overwater.of(buffers).getBuffer(Extras.spikes()), shown, pointing, 1, 1);
            Light.glow(poseStack, buffers, shown, 0.9F + heat * 0.6F, Metal.SILVER.flame, 0.5F + heat * 0.4F);
            super.render(entity, yaw, partialTick, poseStack, buffers, light);
            return;
        }
        if (!entity.isHidden() && state != ElectrumRod.State.FLYING) Light.glow(poseStack, buffers, isStuck(state) ? end : shown, 0.5F + heat * 0.5F, Metal.ELECTRUM.flame, 0.35F + heat * 0.5F);

        poseStack.pushPose();
        poseStack.translate(shown.x, shown.y, shown.z);
        poseStack.mulPose(turn);
        ModelPart rod = this.rods[entity.slot() & 3];
        rod.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        if (heat > 0.02F) {
            poseStack.scale(1.01F, 1.01F, 1.01F);
            rod.render(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(HEAT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (Math.min(heat, 1) * 255), -1));
        }
        Rainbow.paint(entity.master(), partialTick, poseStack, buffers, rod, heat);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    private static boolean isStuck(ElectrumRod.State state) {
        return state == ElectrumRod.State.LODGED || state == ElectrumRod.State.SHAKING;
    }

    /** Which way it points. One that is stuck still quivers from the impact, and later it shakes more and more, until it comes out. */
    private static Vec3 pointing(ElectrumRod rod, float partialTick) {
        Vec3 pointing = rod.pointing(partialTick);
        ElectrumRod.State state = rod.state();
        if (!isStuck(state)) return pointing;
        float since = rod.stateTicks(partialTick), pull = Mth.clamp(since / ElectrumBlaze.CHARGE, 0, 1), age = rod.tickCount + partialTick;
        float angle = state == ElectrumRod.State.SHAKING ? Mth.sin(since * (1.3F + pull * 1.2F)) * (0.16F + 0.36F * pull * pull) : Mth.sin(since * 2.6F) * ((float) Math.exp(-since * 0.35F) * 0.4F + rod.jolt(partialTick) * 0.45F);
        Vec3 side = pointing.cross(Math.abs(pointing.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(pointing);
        return pointing.add(side.scale(Mth.cos(age * 0.31F)).add(up.scale(Mth.sin(age * 0.31F))).scale(Math.tan(angle))).normalize();
    }

    /** Where the end is that sticks out, seen from the feet of the rod. The other one stays where it is, or is pulled out a little. */
    private static Vec3 end(ElectrumRod rod, float partialTick) {
        float out = rod.state() == ElectrumRod.State.SHAKING ? Mth.square(Mth.clamp(rod.stateTicks(partialTick) / ElectrumBlaze.CHARGE, 0, 1)) * 0.09F : 0;
        return rod.middle().add(rod.pointing(partialTick).scale(HALF - out)).subtract(pointing(rod, partialTick).scale(HALF * 2));
    }

    private TinMotions.Place launch(ElectrumRod rod, float partialTick) {
        ElectrumBlaze master = rod.master();
        if (rod.tickCount > 2 || master == null) return NONE;
        TinMotions.Place place = TinMotions.place(master, rod.slot(), partialTick);
        if (place == null) return NONE;
        Vec3 off = place.at().subtract(rod.getPosition(partialTick)).subtract(rod.middle());
        return off.lengthSqr() > 9 ? NONE : new TinMotions.Place(off, place.turn());
    }

    /** The hidden one has gone dark, so that it does not shine through half a cave. */
    @Override
    protected int getBlockLightLevel(ElectrumRod rod, BlockPos pos) {
        return rod.isHidden() ? Math.max(4, super.getBlockLightLevel(rod, pos)) : 15;
    }

    @Override
    public ResourceLocation getTextureLocation(ElectrumRod rod) {
        return TEXTURE;
    }
}

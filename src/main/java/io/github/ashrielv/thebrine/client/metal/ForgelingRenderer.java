package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.client.Tint;
import io.github.ashrielv.thebrine.metal.Forgeling;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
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
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A cube that rolls over its edges, the fire it shoots, and the bars that hang around it while it is made into something else. */
public class ForgelingRenderer extends EntityRenderer<Forgeling> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("forgeling"), "main");
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/forgeling.png");
    private static final RenderType HEAT = RenderType.entityTranslucentEmissive(TheBrine.id("textures/entity/metal/forgeling_heat.png")), GLOW = RenderType.eyes(TheBrine.id("textures/entity/metal/forgeling_glow.png"));
    private static final float SMALL = 0.875F, BIRTH = 13, FALL = 16;

    private final ModelPart cube;
    private final ModelPart[] rods = new ModelPart[4];

    public ForgelingRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.cube = context.bakeLayer(LAYER).getChild("cube");
        ModelPart root = context.bakeLayer(MetalModel.LAYER);
        for (int i = 0; i < this.rods.length; i++) this.rods[i] = root.getChild("rod" + i);
        this.shadowRadius = 0.28F;
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("cube", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 16);
    }

    /** How the Flicker is turned that is made at this place. */
    static Quaternionf facing(BlockPos spot) {
        return new Quaternionf().rotationY(Mth.PI - Forgeling.facing(spot) * Mth.DEG_TO_RAD).rotateZ(Mth.PI);
    }

    @Override
    public void render(Forgeling entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partialTick, heat = entity.heat(), air = entity.air(partialTick), blast = entity.blast(partialTick);
        Quaternionf turn = entity.turn(partialTick);
        Matrix3f matrix = new Matrix3f().rotation(turn);
        // On the ground it stands on whichever corner or edge is the lowest.
        float ground = Forgeling.SIZE / 2 * (Math.abs(matrix.m01) + Math.abs(matrix.m11) + Math.abs(matrix.m21));
        float size = entity.state() == Forgeling.State.NEWBORN ? Math.max(0, Ease.over(age, 0, BIRTH)) : 1, swell = 1 + 0.16F * Ease.hit(blast, 0, 5);
        Vec3 middle = new Vec3(0, Mth.lerp(air, ground, Forgeling.SIZE / 2), 0);
        int overlay = OverlayTexture.pack(0, entity.hurtTime > 0 || entity.deathTime > 0);

        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        poseStack.mulPose(turn);
        // The eye of the model is on the other side, and it hangs upside down.
        poseStack.mulPose(new Quaternionf().rotationY(Mth.PI).rotateZ(Mth.PI));
        poseStack.scale(size, size, size * (2 - swell));
        poseStack.scale(swell, swell, 1);
        this.cube.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
        if (heat > 0.01F) {
            // White at first, then in the color of the metal, and then less and less.
            int color = Light.mix(Metal.INVAR.flame, 0xFFFFFF, heat * 1.6F - 0.6F);
            poseStack.scale(1.006F, 1.006F, 1.006F);
            Tint.render(this.cube, poseStack, buffers.getBuffer(HEAT), LightTexture.FULL_BRIGHT, overlay, Tint.color((int) (255 * Math.min(1, heat * 1.5F)), color));
        }
        boolean bereft = entity.state() == Forgeling.State.BEREFT;
        float lit = bereft ? 0.4F + 0.15F * Mth.sin(age * 0.9F) : 0.8F + 0.2F * Mth.sin(age * 0.17F);
        int brightness = (int) (255 * lit);
        poseStack.scale(1.002F, 1.002F, 1.002F);
        Tint.render(this.cube, poseStack, buffers.getBuffer(GLOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, brightness, brightness, brightness));
        poseStack.popPose();

        Vector3f eye = turn.transform(new Vector3f(0, 0, 0.27F * size));
        Vec3 front = middle.add(eye.x, eye.y, eye.z);
        if (entity.isAiming()) Light.glow(poseStack, buffers, front, 0.45F + 0.12F * Mth.sin(age * 1.9F), Metal.INVAR.flame, 0.9F);
        if (heat > 0.05F) Light.glow(poseStack, buffers, middle, 1.25F * size, Metal.INVAR.flame, heat * 0.5F);
        this.blast(entity, blast, poseStack, buffers);
        this.bars(entity, age, partialTick, poseStack, buffers);
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    /** A jet of fire no thicker than a finger. It leaves the eye first. */
    private void blast(Forgeling entity, float ticks, PoseStack poseStack, MultiBufferSource buffers) {
        if (ticks >= Forgeling.BLAST) return;
        Vec3 way = entity.shot(), middle = new Vec3(0, Forgeling.SIZE / 2, 0);
        double length = way.length();
        if (length < 0.4) return;
        Vec3 ahead = way.scale(1 / length), from = middle.add(ahead.scale(0.25)).add(ahead.scale((length - 0.3) * Ease.in(ticks, 2, Forgeling.BLAST))), to = middle.add(ahead.scale(length * Ease.out(ticks + 1, 0, 2.5F)));
        float left = 1 - Ease.part(ticks, 1, Forgeling.BLAST);
        Light.bar(poseStack, buffers, from, to, 0.2F * left + 0.03F, Metal.INVAR.flame, 0.35F * left, true);
        Light.bar(poseStack, buffers, from, to, 0.1F * left + 0.02F, Light.mix(Metal.INVAR.flame, 0xFFFFFF, left * 0.6F), 0.85F * left, false);
        Light.bar(poseStack, buffers, from, to, 0.045F, 0xFFFFFF, left, false);
        Light.glow(poseStack, buffers, middle.add(ahead.scale(0.35)), 0.9F, Metal.INVAR.core, left);
        Light.glow(poseStack, buffers, middle.add(ahead.scale(length)), 0.8F, Metal.INVAR.flame, left);
    }

    /** The bars that are drawn from what it floats on, where the rods of the Flicker are going to be. */
    private void bars(Forgeling entity, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        int bars = entity.bars(), count = Math.abs(bars);
        float since = entity.barsSince(partialTick);
        if (count == 0 || bars < 0 && since > FALL) return;
        BlockPos pos = entity.blockPosition();
        Metal metal = null;
        for (int down = 0; down < 3 && metal == null; down++) metal = Metal.of(entity.level().getFluidState(pos.below(down)));
        RenderType molten = RenderType.entityTranslucentEmissive(TheBrine.id(metal == null ? "textures/entity/flicker/flicker_heat.png" : "textures/entity/metal/" + metal.getSerializedName() + "_flicker_heat.png"));
        poseStack.pushPose();
        poseStack.translate(0, entity.base() - entity.getPosition(partialTick).y, 0);
        poseStack.mulPose(facing(pos));
        poseStack.scale(SMALL, SMALL, SMALL);
        poseStack.translate(0, -Moment.FEET / 16, 0);
        for (int bar = 0; bar < Math.min(count, InvarMotions.ORDER.length); bar++) {
            Vector3f at = InvarMotions.bar(bar);
            // The last one is still on its way.
            float up = bars > 0 && bar == count - 1 ? InvarMotions.raised(since) : 1, fallen = bars < 0 ? since * since * (0.11F + 0.013F * (bar * 5 % 7)) : 0;
            float y = Mth.lerp(up, 32, at.y) + fallen;
            if (y > 32) continue;
            poseStack.pushPose();
            poseStack.translate(at.x / 16, y / 16, at.z / 16);
            if (bars < 0) poseStack.mulPose(new Quaternionf().rotationXYZ(since * 0.09F * (bar % 3 - 1), 0, since * 0.11F * (bar % 2 * 2 - 1)));
            // Drawn out like something that does not want to let go.
            float drawn = 1 + 0.5F * Mth.sin(Mth.PI * Mth.clamp(up, 0, 1)) * (up < 1 ? 1 : 0);
            poseStack.scale(1 / Mth.sqrt(drawn), drawn, 1 / Mth.sqrt(drawn));
            this.rods[InvarMotions.ORDER[bar] % 4].render(poseStack, buffers.getBuffer(molten), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    @Override
    protected int getBlockLightLevel(Forgeling entity, BlockPos pos) {
        return Math.max(super.getBlockLightLevel(entity, pos), (int) (4 + entity.heat() * 11));
    }

    @Override
    public ResourceLocation getTextureLocation(Forgeling entity) {
        return TEXTURE;
    }
}

package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.InvarFlicker;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.BronzeBlaze;
import io.github.ashrielv.thebrine.metal.BronzeFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.ElectrumBlaze;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.NickelMob;
import io.github.ashrielv.thebrine.metal.TinMob;
import io.github.ashrielv.thebrine.metal.ZincFlicker;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.BiConsumer;

/** A head and some rods that can go anywhere. What they do is up to the animations. */
class MetalModel<T extends LivingEntity & MetalMob> extends EntityModel<T> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("metal"), "main");
    /** The same with bones: they have knobs at both ends. */
    static final ModelLayerLocation BONES = new ModelLayerLocation(TheBrine.id("metal"), "bones");
    private static final int DESIGNS = 4;

    /** What to draw of each part. */
    enum Pass {
        /** All that has not gone cold. */
        NORMAL, HEAT, DULL,
        /** Only the head. */
        HEAD,
        /** Only the rods, unless they have gone cold, and less where they are hot. */
        RAINBOW
    }

    private final ModelPart head;
    private final ModelPart[] rods = new ModelPart[DESIGNS];
    private final BiConsumer<T, Moment> animation;
    final Pose pose;
    /** One bit for each part that is drawn: not those that are made of something else than the rest of it. */
    int mask = -1;
    /** How visible it is in this frame. */
    float presence = 1;

    MetalModel(ModelPart root, int rods, int hot, BiConsumer<T, Moment> animation) {
        this.head = root.getChild("head");
        for (int i = 0; i < DESIGNS; i++) this.rods[i] = root.getChild("rod" + i);
        this.pose = new Pose(rods, hot);
        this.animation = animation;
    }

    /** For the texture of an ordinary blaze, where all rods are the same. It does not move on its own. */
    static MetalModel<?> plain(ModelPart root, int rods) {
        MetalModel<?> model = new MetalModel<MetalBlaze>(root, rods, -1, (blaze, now) -> {
        });
        for (int i = 1; i < DESIGNS; i++) model.rods[i] = model.rods[0];
        return model;
    }

    /** Puts everything where it is in there. Rods that are not in it are not drawn. */
    void take(Pose other) {
        this.pose.reset();
        for (int i = 0; i < this.pose.rods; i++) {
            if (i < other.rods) this.pose.rod(i).set(other.rod(i));
            else this.pose.rod(i).size = 0;
        }
        this.pose.head().set(other.head());
        this.presence = 1;
        this.mask = -1;
    }

    static LayerDefinition createBones() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
        for (int i = 0; i < DESIGNS; i++) {
            int knobs = i % 2 * 5;
            mesh.getRoot().addOrReplaceChild("rod" + i, CubeListBuilder.create().texOffs(8 * i, 16).addBox(-1, -4, -1, 2, 8, 2)
                    .texOffs(32, 16 + knobs).addBox(-1.5F, -5, -1.5F, 3, 2, 3).texOffs(32, 21 - knobs).addBox(-1.5F, 3, -1.5F, 3, 2, 3), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
        for (int i = 0; i < DESIGNS; i++) {
            mesh.getRoot().addOrReplaceChild("rod" + i, CubeListBuilder.create().texOffs(8 * i, 16).addBox(-1, -4, -1, 2, 8, 2), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(T mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.pose.reset();
        Moment moment = new Moment(mob, this.pose, age, headYaw, headPitch);
        this.animation.accept(mob, moment);
        moment.motion.settle(this.pose, mob.moves().serial(), moment.blend);
        if (mob instanceof TinMob tin) TinMotions.finish(tin, mob, moment);
        if (mob instanceof ZincFlicker zinc) ZincMotions.finish(zinc, moment);
        if (mob instanceof ElectrumBlaze electrum) ElectrumMotions.finish(electrum, moment);
        if (mob instanceof NickelMob nickel) NickelMotions.finish(nickel.arms(), moment);
        if (mob instanceof CopperMob copper) CopperMotions.finish(copper.loans(), moment);
        if (mob instanceof BronzeFlicker bronze) BronzeMotions.finish(bronze, moment);
        if (mob instanceof BronzeBlaze bronze) BronzeMotions.finish(bronze, moment);
        if (mob instanceof Flicker) InvarMotions.forged(mob, moment);
        this.mask = -1;
        if (!(mob instanceof InvarFlicker invar)) return;
        InvarMotions.finish(invar, moment);
        if (!invar.isDoused()) for (int i = 0; i < InvarFlicker.RODS; i++) if (invar.copied(i) != null) this.mask &= ~(1 << i);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        this.draw(poseStack, buffer, light, overlay, color, Pass.NORMAL);
    }

    void draw(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Pass pass) {
        for (int i = 0; i < this.pose.parts.length; i++) {
            if ((this.mask >> i & 1) == 0) continue;
            Pose.Part part = this.pose.parts[i];
            float alpha = this.presence * switch (pass) {
                case NORMAL -> part.dull >= 1 ? 0 : 1;
                case HEAD -> i == this.pose.rods ? 1 : 0;
                case RAINBOW -> i == this.pose.rods ? 0 : (1 - part.dull) * (1 - Math.min(part.heat, 1) * 0.55F);
                case HEAT -> part.heat * (1 - part.dull);
                case DULL -> part.dull;
            };
            if (alpha < 0.02F || part.size < 0.02F) continue;
            poseStack.pushPose();
            poseStack.translate(part.at.x / 16, part.at.y / 16, part.at.z / 16);
            poseStack.mulPose(part.turn);
            // Just enough for what lies on top not to flicker.
            float size = part.size * (pass == Pass.NORMAL ? 1 : 1.004F);
            poseStack.scale(size, size * part.stretch, size);
            (i == this.pose.rods ? this.head : this.rods[i % DESIGNS]).render(poseStack, buffer, light, overlay,
                    FastColor.ARGB32.color((int) (Mth.clamp(alpha, 0, 1) * FastColor.ARGB32.alpha(color)), color));
            poseStack.popPose();
        }
    }
}

package io.github.ashrielv.thebrine.client;

import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Forged;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** The model of a blaze without its middle layer of rods. */
public class FlickerModel extends HierarchicalModel<Flicker> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TheBrine.id("flicker"), "main");
    private static final int LAYERS = 2, PER_LAYER = 4, RODS = LAYERS * PER_LAYER;
    /** Distance from the middle, height, speed and phase of each layer. The outer one turns the other way, as on a blaze. */
    private static final float[] RADIUS = {7.5F, 5}, HEIGHT = {1.5F, 8}, SPEED = {-0.09F * Mth.PI, 0.05F * Mth.PI}, PHASE = {0, Mth.PI / 4};
    /** Where the rods go when it draws them in: a tight ring around the head. */
    private static final float TIGHT_RADIUS = 5.4F, TIGHT_HEIGHT = -4;

    private final ModelPart root, head;
    private final ModelPart[] rods = new ModelPart[RODS];

    FlickerModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        for (int i = 0; i < RODS; i++) this.rods[i] = root.getChild("rod" + i);
    }

    static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.offset(0, 4, 0));
        for (int i = 0; i < RODS; i++) {
            // Four different rods, shared by both layers.
            mesh.getRoot().addOrReplaceChild("rod" + i, CubeListBuilder.create().texOffs(8 * (i % 4), 16).addBox(-1, 0, -1, 2, 8, 2), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(Flicker flicker, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float partialTick = age - flicker.tickCount, spin = flicker.getSpin(partialTick);
        float unwinding = flicker.unwinding(partialTick), heat = flicker.heat(partialTick);
        // Quickly in and held there while it heats up. Afterwards they fly out and swing back into their orbits.
        float tight = unwinding < 0 ? Mth.sin(Math.min(heat * 1.8F, 1) * Mth.HALF_PI) : Math.max(0, 1 - unwinding * 5);
        float flung = unwinding < 0 ? 0 : Mth.sin(Mth.clamp((unwinding - 0.1F) / 0.9F, 0, 1) * Mth.PI);
        boolean fountain = flicker.getAttack() == Flicker.Attack.FOUNTAIN;
        boolean doused = flicker.isDoused();

        for (int i = 0; i < RODS; i++) {
            int layer = i / PER_LAYER;
            ModelPart rod = this.rods[i];
            float angle = PHASE[layer] + i * Mth.HALF_PI + spin * SPEED[layer];
            float radius = RADIUS[layer], height = HEIGHT[layer] + 4 + Mth.cos((i * 2 + spin) * 0.25F);
            if (doused) {
                // They sag, and hang closer to the ground.
                radius -= 1.5F;
                height += layer == 0 ? 3.5F : 1.5F;
            }
            // In the ring they stand evenly next to each other.
            float ring = (layer == 0 ? i % PER_LAYER : i % PER_LAYER + 0.5F) * Mth.HALF_PI + spin * SPEED[0];
            angle = Mth.lerp(tight, angle, angle + Mth.wrapDegrees((ring - angle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD);
            radius = Mth.lerp(tight, radius, TIGHT_RADIUS) + flung * (fountain ? 1.5F : 4);
            height = Mth.lerp(tight, height, TIGHT_HEIGHT + 4) - flung * (fountain ? 4 : 0);
            rod.setPos(Mth.cos(angle) * radius, height, Mth.sin(angle) * radius);
            rod.yRot = tight * -angle;
            // Tilts outwards at the top while it is flung, and hangs crooked when it is out.
            float tilt = flung * (fountain ? 0.35F : 0.7F) + (doused ? 0.12F + 0.06F * (i % 3) : 0);
            rod.xRot = -Mth.sin(angle) * tilt;
            rod.zRot = Mth.cos(angle) * tilt;
        }
        // While it is being made, they wait above it until it has come up to them.
        float lift = (float) Forged.lift(flicker, partialTick) * 16 / FlickerRenderer.SCALE;
        if (lift > 0) for (ModelPart rod : this.rods) rod.y -= lift;
        this.head.yRot = headYaw * Mth.DEG_TO_RAD;
        this.head.xRot = headPitch * Mth.DEG_TO_RAD + (doused ? 0.25F : 0);
        this.head.y = doused ? 6 : 4 + Mth.cos(spin * 0.11F) * 0.4F;
    }
}

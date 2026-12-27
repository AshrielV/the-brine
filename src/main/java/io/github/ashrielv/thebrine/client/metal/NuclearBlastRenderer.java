package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.NuclearBlast;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A mushroom cloud made of blocks: a cap that rolls up from below, a stem that feeds it, and dust that runs away over the ground. */
public class NuclearBlastRenderer extends EntityRenderer<NuclearBlast> {
    private static final ResourceLocation TEXTURE = TheBrine.id("textures/entity/metal/mushroom_smoke.png");
    private static final RenderType SMOKE = RenderType.entityCutoutNoCull(TEXTURE);
    private static final int CAP = 130, CORE = 46, STEM = 64, DUST = 60;
    /** What it looks like from its coldest to its hottest parts. */
    private static final int[] COLORS = {0x67695F, 0x787C6B, 0x6F8F50, 0x93D955, 0xDDF59A, 0xFFFFFF};
    /** How far below its middle the ground is, and how high it rises. */
    private static final float GROUND = -2.5F, TOP = 31;
    private static final float GOLDEN = 2.39996F;

    public NuclearBlastRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static float random(int i, int salt) {
        return (HashCommon.murmurHash3(i * 31 + salt * 7919) & 0xFFFF) / 65535F;
    }

    private static int color(float heat) {
        float at = Mth.clamp(heat, 0, 1) * (COLORS.length - 1);
        int step = Math.min((int) at, COLORS.length - 2);
        return Light.mix(COLORS[step], COLORS[step + 1], at - step);
    }

    @Override
    public void render(NuclearBlast blast, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = blast.tickCount + partialTick, flash = Ease.hit(age, 0, 13);
        Light.glow(poseStack, buffers, Vec3.ZERO, 20 + 50 * Ease.out(age, 0, 5), 0xFFFFFF, flash);
        if (age < 20) Light.ring(poseStack, buffers, new Vec3(0, GROUND + 1, 0), new Vec3(0, 1, 0), 2 + age * 2.4F, 3, 0xFFFFFF, Ease.hit(age, 0, 20));
        VertexConsumer buffer = buffers.getBuffer(SMOKE);
        PoseStack.Pose pose = poseStack.last();
        int sky = LightTexture.sky(light);
        float hot = 1.15F - Ease.smooth(age, 14, 125) * 1.15F, rise = 1 - (1 - Ease.part(age, 0, 120)) * (1 - Ease.part(age, 0, 120)), height = TOP * rise, grown = Ease.over(age, 0, 12);
        float wide = 3.5F + 9.5F * Ease.out(age, 0, 95), thick = 3.2F + 2.6F * Ease.out(age, 0, 80);
        for (int i = 0; i < CAP; i++) {
            // Up on the inside, out over the top, down and back in.
            float around = i * GOLDEN + age * 0.003F, roll = random(i, 1) * Mth.TWO_PI - age * 0.05F, bulge = 0.75F + 0.35F * random(i, 2), out = wide + Mth.cos(roll) * thick * bulge;
            float heat = hot - 0.22F * Mth.sin(roll) - 0.3F * Mth.cos(roll) * (1 - hot) - random(i, 3) * 0.22F;
            cube(buffer, pose, Mth.cos(around) * out, height + Mth.sin(roll) * thick * 0.8F * bulge, Mth.sin(around) * out, (1.5F + 1.3F * random(i, 4)) * grown * left(i, age, 0), heat, sky);
        }
        for (int i = 0; i < CORE; i++) {
            float around = i * GOLDEN, out = wide * 0.85F * Mth.sqrt((i + 0.5F) / CORE), dome = Mth.sqrt(1 - (i + 0.5F) / CORE * 0.8F);
            cube(buffer, pose, Mth.cos(around) * out, height + thick * (0.25F + 0.75F * dome), Mth.sin(around) * out, (2 + random(i, 5)) * grown * left(i, age, 1), hot - 0.12F - random(i, 6) * 0.25F, sky);
        }
        for (int i = 0; i < STEM; i++) {
            float up = Mth.frac(i / (float) STEM + age * 0.009F), foot = (1 - up) * (1 - up) * (1 - up), around = i * GOLDEN + age * 0.025F, out = 1.5F + foot * 4 + up * up * 1.4F;
            cube(buffer, pose, Mth.cos(around) * out, GROUND + up * (height - GROUND), Mth.sin(around) * out, (1.25F + 0.8F * random(i, 7)) * grown * left(i, age, 2), hot - 0.1F + 0.15F * up - random(i, 8) * 0.25F, sky);
        }
        for (int i = 0; i < DUST; i++) {
            float around = i * GOLDEN + random(i, 9), fast = 0.7F + 0.45F * random(i, 10), out = 3 + 19 * fast * Ease.out(age, 1, 70), size = (1 + 1.2F * random(i, 11)) * Ease.part(age, 1, 8) * (1 - Ease.smooth(age, 40 + random(i, 12) * 40, 90 + random(i, 12) * 40));
            cube(buffer, pose, Mth.cos(around) * out, GROUND + 0.6F + random(i, 13) * 1.4F + age * 0.008F, Mth.sin(around) * out, size, 0.24F * (1 - Ease.part(age, 0, 30)) + 0.08F + random(i, 14) * 0.08F, sky);
        }
        super.render(blast, yaw, partialTick, poseStack, buffers, light);
    }

    /** One lump after the other gets smaller until it is gone. */
    private static float left(int i, float age, int salt) {
        float start = 112 + random(i, 20 + salt) * 45;
        return 1 - Ease.smooth(age, start, start + 30);
    }

    private static void cube(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float half, float heat, int sky) {
        if (half < 0.05F) return;
        int color = color(heat), light = LightTexture.pack((int) (15 * Mth.clamp(heat * 1.6F, 0, 1)), sky);
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
            float a = corner == 1 || corner == 2 ? half : -half, b = corner > 1 ? half : -half, c = side * half;
            buffer.vertex(pose.pose(), x + (axis == 0 ? c : a), y + (axis == 1 ? c : axis == 0 ? a : b), z + (axis == 2 ? c : b)).color(color).uv(a > 0 ? 1 : 0, b > 0 ? 1 : 0)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), axis == 0 ? side : 0, axis == 1 ? side : 0, axis == 2 ? side : 0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(NuclearBlast blast) {
        return TEXTURE;
    }
}

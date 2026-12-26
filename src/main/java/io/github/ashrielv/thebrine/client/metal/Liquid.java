package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What a copper blaze carries and sprays, with the texture and the color of whatever fluid it is. */
final class Liquid {
    private static final RenderType SHEET = RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    private static final int SIDES = 6;
    /** How large the cube is with a single bucket in it and when it is full, in blocks. */
    private static final float SMALLEST = 0.2F, LARGEST = 0.36F;

    /** @param half whether only half of the texture belongs to one side of a block, as with those of flowing fluids */
    private record Look(TextureAtlasSprite sprite, int color, int light, boolean half) {
        float u(float u) {
            return this.sprite.getU(this.half ? u / 2 : u);
        }

        float v(float v) {
            return this.sprite.getV(this.half ? v / 2 : v);
        }
    }

    private Liquid() {
    }

    private static Look look(CopperBlaze blaze, Fluid fluid, boolean flowing) {
        IClientFluidTypeExtensions looks = IClientFluidTypeExtensions.of(fluid);
        BlockPos pos = BlockPos.containing(blaze.position().add(0, CopperBlaze.HEART, 0));
        BlockState block = fluid.defaultFluidState().createLegacyBlock();
        ResourceLocation name = flowing ? looks.getFlowingTexture() : looks.getStillTexture();
        TextureAtlasSprite sprite = name == null ? null : Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(name);
        boolean known = sprite != null && !sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
        // Some fluids are drawn like ordinary blocks.
        if (!known) sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block);
        int tint = looks.getTintColor(fluid.defaultFluidState(), blaze.level(), pos), light = LevelRenderer.getLightColor(blaze.level(), pos);
        // It sits in the middle of glowing rods.
        int glow = Math.max(Math.max(LightTexture.block(light), 11), Math.max(block.getLightEmission(), fluid.getFluidType().getLightLevel()));
        return new Look(sprite, tint >>> 24 == 0 ? tint | 0xFF000000 : tint, LightTexture.pack(glow, LightTexture.sky(light)), known && flowing);
    }

    static void render(CopperBlaze blaze, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        streak(blaze, blaze.getBbHeight() / 2, partialTick, poseStack, buffers);
        Fluid fluid = blaze.fluid();
        float power = blaze.beamPower(partialTick);
        if (fluid == Fluids.EMPTY) return;
        cube(blaze, look(blaze, fluid, false), power, partialTick, age, poseStack, buffers);
        if (power > 0) stream(look(blaze, fluid, true), new Vec3(0, CopperBlaze.HEART, 0), blaze.beamEnd(partialTick), power, age, poseStack, buffers);
    }

    /** What the eye sees of the rod on its way out. */
    static void streak(CopperMob mob, float height, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!mob.moves().is(Move.KICK)) return;
        float t = mob.moves().ticks(partialTick), hit = CopperMotions.hit(mob), rush = CopperMotions.rush(t, hit);
        if (rush <= 0 || t < hit - 2.5F) return;
        Vec3 way = (mob instanceof CopperFlicker flicker ? flicker.getViewVector(partialTick) : ((CopperBlaze) mob).getViewVector(partialTick));
        double far = mob.kickReach() * Math.min(CopperMotions.thrust(Math.min(t, hit), hit, hit + 8), 1);
        if (mob instanceof CopperBlaze blaze) height = new float[]{1.25F, 0.94F, 0.56F}[blaze.activeRod() / 4];
        Vec3 from = new Vec3(0, height, 0).add(way.scale(0.3)), to = new Vec3(0, height, 0).add(way.scale(Math.max(far, 0.4)));
        Light.streak(poseStack, buffers, from, to, 0.08F, 0xB8582C, rush * 0.55F);
        if (t >= hit) Light.glow(poseStack, buffers, to, 1.4F, Metal.COPPER.core, Ease.hit(t, hit, 5) * 0.8F);
    }

    /** It turns slowly around two axes, wobbles, and comes up from the ground while the blaze drinks. */
    private static void cube(CopperBlaze blaze, Look look, float power, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        float up = CopperMotions.drunk(blaze, partialTick), size = Mth.lerp(Mth.sqrt(blaze.fullness()), SMALLEST, LARGEST);
        // The first bucket comes from below, and so does every further one, to join those that are there.
        if (up < 1 && blaze.moves().ticks() >= CopperBlaze.LIFT) {
            float y = Mth.lerp(up, (float) -CopperBlaze.ABOVE - 0.3F, (float) CopperBlaze.HEART), grown = Mth.lerp(up, 0.8F, SMALLEST);
            box(look, new Vec3(0, y, 0), grown, 1 + 0.5F * Mth.sin(up * Mth.PI), new Quaternionf().rotationY(up * 7 + age * 0.05F).rotateX(up * 1.2F), poseStack, buffers);
            if (blaze.fullness() < 0.11F) return;
            size = Mth.lerp(Mth.sqrt(blaze.fullness() - 0.1F), SMALLEST, LARGEST);
        }
        float gulp = blaze.moves().is(Move.DRINK) ? Ease.hit(blaze.moves().ticks(partialTick), CopperBlaze.DRUNK - 4, 8) : 0, wobble = Mth.sin(age * 0.31F) * 0.05F + Mth.sin(age * 2.1F) * 0.1F * power;
        box(look, new Vec3(0, CopperBlaze.HEART + Mth.sin(age * 0.11F) * 0.02F, 0), size * (1 + gulp * 0.4F), 1 + wobble,
                new Quaternionf().rotationY(age * (0.07F + power * 0.25F)).rotateX(age * 0.043F).rotateZ(0.6F), poseStack, buffers);
    }

    /** @param tall how much it is stretched, and made thinner for that */
    private static void box(Look look, Vec3 at, float size, float tall, Quaternionf turn, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(turn);
        poseStack.scale(size / Mth.sqrt(tall), size * tall, size / Mth.sqrt(tall));
        VertexConsumer buffer = buffers.getBuffer(SHEET);
        PoseStack.Pose pose = poseStack.last();
        for (int side = 0; side < 6; side++) {
            Quaternionf facing = side < 4 ? new Quaternionf().rotationY(side * Mth.HALF_PI) : new Quaternionf().rotationX(side == 4 ? Mth.HALF_PI : -Mth.HALF_PI);
            Vector3f normal = facing.transform(new Vector3f(0, 0, 1));
            for (int i = 0; i < 4; i++) {
                float u = i == 1 || i == 2 ? 1 : 0, v = i / 2;
                Vector3f corner = facing.transform(new Vector3f(u - 0.5F, v - 0.5F, 0.5F));
                buffer.addVertex(pose, corner.x, corner.y, corner.z).setColor(look.color).setUv(look.u(u), look.v(1 - v)).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(look.light).setNormal(pose, normal.x, normal.y, normal.z);
            }
        }
        poseStack.popPose();
    }

    /** A thick stream in two layers that rushes along, bends down a little under its weight, and gets wider on the way. */
    private static void stream(Look look, Vec3 from, Vec3 to, float power, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 way = to.subtract(from);
        float length = (float) way.length();
        if (length < 0.2F) return;
        VertexConsumer buffer = buffers.getBuffer(SHEET);
        Vec3 ahead = way.scale(1 / length), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        PoseStack.Pose pose = poseStack.last();
        for (int layer = 0; layer < 2; layer++) {
            float thick = (layer == 0 ? 0.095F : 0.17F) * power, speed = layer == 0 ? 0.55F : 0.4F;
            int color = layer == 0 ? look.color : FastColor.ARGB32.color((int) (FastColor.ARGB32.alpha(look.color) * 0.55F), look.color);
            // Each piece shows the whole texture once, and all of them move with the stream.
            float step = 0.5F;
            for (float start = -step + Mth.positiveModulo(age * speed, step); start < length; start += step) {
                float a = Math.max(start, 0), b = Math.min(start + step, length);
                if (b <= a) continue;
                for (int i = 0; i < SIDES; i++) {
                    float left = Mth.TWO_PI * i / SIDES + age * 0.12F, right = left + Mth.TWO_PI / SIDES;
                    float ul = i / (float) SIDES, ur = (i + 1) / (float) SIDES, va = 1 - (a - start) / step, vb = 1 - (b - start) / step;
                    corner(buffer, pose, look, color, from, ahead, side, up, a, left, thick, length, age, ul, va);
                    corner(buffer, pose, look, color, from, ahead, side, up, a, right, thick, length, age, ur, va);
                    corner(buffer, pose, look, color, from, ahead, side, up, b, right, thick, length, age, ur, vb);
                    corner(buffer, pose, look, color, from, ahead, side, up, b, left, thick, length, age, ul, vb);
                }
            }
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Look look, int color, Vec3 from, Vec3 ahead, Vec3 side, Vec3 up, float along, float angle, float thick, float length, float age, float u, float v) {
        float share = along / length, radius = thick * (0.55F + 0.75F * Math.min(along / 6, 1)) * (1 + 0.22F * Mth.sin(along * 2.6F - age * 1.5F) + 0.12F * Mth.sin(along * 5.3F - age * 2.4F + angle));
        Vec3 out = side.scale(Mth.cos(angle)).add(up.scale(Mth.sin(angle)));
        Vec3 at = from.add(ahead.scale(along)).add(out.scale(radius)).add(0, length * 0.09 * share * (1 - share), 0);
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(look.u(u), look.v(v)).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(look.light).setNormal(pose, (float) out.x, (float) out.y, (float) out.z);
    }
}

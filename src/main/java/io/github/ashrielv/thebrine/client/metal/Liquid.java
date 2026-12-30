package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.CopperBlaze;
import io.github.ashrielv.thebrine.metal.CopperFlicker;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.FluidCube;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Move;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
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
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What a copper blaze carries and sprays, with the texture and the color of whatever fluid it is. */
final class Liquid {
    private static final RenderType SHEET = RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    /** Everything about the stream is made of whole pixels, as large as those of blocks. */
    private static final int PIXELS = 16;
    /** How many of those it flows along in a tick. */
    private static final float FLOW = 7;
    /** How large the cube is with a single bucket in it and when it is full, in blocks. */
    private static final float SMALLEST = 0.2F, LARGEST = 0.36F;
    /** How much one sees of a stream that is not clear, as there may be somebody in it. */
    private static final float MURKY = 0.88F;

    /** @param half whether only half of the texture belongs to one side of a block, as with those of flowing fluids */
    record Look(TextureAtlasSprite sprite, int color, int light, boolean half) {
        float u(float u) {
            return this.sprite.getU(this.half ? u / 2 : u);
        }

        float v(float v) {
            return this.sprite.getV(this.half ? v / 2 : v);
        }
    }

    private Liquid() {
    }

    /** @param glow how bright it is there in any case */
    static Look look(BlockAndTintGetter level, BlockPos pos, Fluid fluid, boolean flowing, int glow) {
        IClientFluidTypeExtensions looks = IClientFluidTypeExtensions.of(fluid);
        return look(level, pos, fluid, flowing ? looks.getFlowingTexture() : looks.getStillTexture(), looks.getTintColor(fluid.defaultFluidState(), level, pos), flowing, glow);
    }

    /** Some have more to them than what kind of fluid they are, such as potions. */
    private static Look look(BlockAndTintGetter level, BlockPos pos, FluidStack stack, int glow) {
        if (stack.isComponentsPatchEmpty()) return look(level, pos, stack.getFluid(), false, glow);
        IClientFluidTypeExtensions looks = IClientFluidTypeExtensions.of(stack.getFluid());
        return look(level, pos, stack.getFluid(), looks.getStillTexture(stack), looks.getTintColor(stack), false, glow);
    }

    private static Look look(BlockAndTintGetter level, BlockPos pos, Fluid fluid, @Nullable ResourceLocation name, int tint, boolean flowing, int glow) {
        BlockState block = fluid.defaultFluidState().createLegacyBlock();
        TextureAtlasSprite sprite = name == null ? null : Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(name);
        boolean known = sprite != null && !sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
        // Some fluids are drawn like ordinary blocks.
        if (!known) sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block);
        int light = LevelRenderer.getLightColor(level, pos);
        glow = Math.max(Math.max(LightTexture.block(light), glow), Math.max(block.getLightEmission(), fluid.getFluidType().getLightLevel()));
        return new Look(sprite, tint >>> 24 == 0 ? tint | 0xFF000000 : tint, LightTexture.pack(glow, LightTexture.sky(light)), known && flowing);
    }

    static void render(CopperBlaze blaze, float partialTick, float age, PoseStack poseStack, MultiBufferSource buffers) {
        streak(blaze, blaze.getBbHeight() / 2, partialTick, poseStack, buffers);
        Fluid fluid = blaze.fluid();
        float power = blaze.beamPower(partialTick);
        if (fluid == Fluids.EMPTY) return;
        // It sits in the middle of glowing rods.
        BlockPos pos = BlockPos.containing(blaze.position().add(0, CopperBlaze.HEART, 0));
        cube(blaze, look(blaze.level(), pos, fluid, false, 11), power, partialTick, age, poseStack, buffers);
        if (power <= 0) return;
        Vec3 viewer = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(blaze.getPosition(partialTick));
        stream(look(blaze.level(), pos, fluid, true, 11), new Vec3(0, CopperBlaze.HEART, 0), blaze.beamEnd(partialTick), viewer, power, age, poseStack, buffers);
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

    /**
     * What a rod of the one in a pylon carries. The origin is the corner of the block.
     *
     * @param size how much of its usual size it has right now, which is up to how much it is
     * @param tall how much it is stretched
     */
    static void drop(FluidStack fluid, Vec3 at, float size, float tall, float spin, BlockPos pylon, PoseStack poseStack, MultiBufferSource buffers) {
        Level level = Minecraft.getInstance().level;
        BlockPos pos = pylon.offset(BlockPos.containing(at));
        if (level == null || size <= 0.02F) return;
        float full = Mth.lerp(Mth.sqrt(Math.min(fluid.getAmount() / (float) Cupbearers.BUCKET, 1)), 0.1F, 0.27F);
        box(look(level, level.isLoaded(pos) ? pos : pylon, fluid, 7), at, full * size, tall, new Quaternionf().rotationY(spin).rotateX(spin * 0.15F).rotateZ(0.6F), poseStack, buffers);
    }

    /**
     * What is in the chamber of a prism. The origin is its corner, in a prism that stands on the ground.
     *
     * @param full from 0 to 1
     */
    static void basin(FluidStack fluid, BlockPos pos, Mount mount, float full, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        // It lies on whatever side is the lowest one.
        poseStack.mulPose(mount.level());
        float half = 5.8F / PIXELS, low = -5.9F / PIXELS, high = low + (11.8F * full + Mth.sin(age * 0.08F) * 0.12F * Math.min(full * 8, 1) * Math.min((1 - full) * 8, 1)) / PIXELS;
        tiles(look(level, pos, fluid, 7), new Vector3f(-half, low, -half), new Vector3f(half, high, half), new Quaternionf(), poseStack, buffers);
        poseStack.popPose();
    }

    /**
     * A stream that goes straight up or down, as in a pipe of glass, but not everywhere as wide. The origin is the corner of the block, it is in the middle of that, and everything is in pixels.
     *
     * @param steps  where each part of it begins, from below, and at last where it ends
     * @param widths half of how wide each of them is
     * @param low    there is nothing of it below here
     * @param high   nor above here
     * @param rising which way it goes
     */
    static void stream(FluidStack fluid, BlockPos pos, float[] steps, float[] widths, float low, float high, boolean rising, PoseStack poseStack, MultiBufferSource buffers) {
        Level level = Minecraft.getInstance().level;
        if (level == null || high - low <= 0.05F) return;
        IClientFluidTypeExtensions looks = IClientFluidTypeExtensions.of(fluid.getFluid());
        Look look = look(level, pos, fluid.getFluid(), looks.getFlowingTexture(fluid), looks.getTintColor(fluid), true, 7);
        // One can still see a bit of what is in there, also in lava.
        boolean clear = ItemBlockRenderTypes.getRenderLayer(fluid.getFluid().defaultFluidState()) == RenderType.translucent();
        VertexConsumer buffer = buffers.getBuffer(SHEET);
        PoseStack.Pose pose = poseStack.last();
        for (int part = 0; part < widths.length; part++) {
            float from = Math.max(low, steps[part]), to = Math.min(high, steps[part + 1]), wide = widths[part];
            if (from >= to) continue;
            for (int side = 0; side < 4; side++) {
                float nx = side == 1 ? 1 : side == 3 ? -1 : 0, nz = side == 0 ? -1 : side == 2 ? 1 : 0;
                int color = shade(look.color, nx == 0 ? 1 : 0.9F, clear ? 1 : MURKY);
                for (int i = 0; i < 4; i++) {
                    boolean top = i == 0 || i == 3;
                    float along = i < 2 ? -1 : 1, y = top ? to : from;
                    // The picture of a stream runs down.
                    corner(buffer, pose, look, 8 + (nx - nz * along) * wide, y, 8 + (nz + nx * along) * wide, 8 + along * wide, rising ? y - steps[0] : steps[steps.length - 1] - y, color);
                }
            }
            // Where it ends for now, or where it gets as narrow as its neighbor.
            float below = from > steps[part] || part == 0 ? 0 : widths[part - 1], above = to < steps[part + 1] || part == widths.length - 1 ? 0 : widths[part + 1];
            if (below < wide) ledge(buffer, pose, look, from, below, wide, shade(look.color, 0.6F, clear ? 1 : MURKY));
            if (above < wide) ledge(buffer, pose, look, to, above, wide, shade(look.color, 1, clear ? 1 : MURKY));
        }
    }

    /** A level square with a hole in the middle. Both are half as wide as they are. */
    private static void ledge(VertexConsumer buffer, PoseStack.Pose pose, Look look, float y, float hole, float wide, int color) {
        for (int side = 0; side < 4; side++) {
            float nx = side == 1 ? 1 : side == 3 ? -1 : 0, nz = side == 0 ? -1 : side == 2 ? 1 : 0;
            for (int i = 0; i < 4; i++) {
                float far = i == 0 || i == 3 ? hole : wide, along = i < 2 ? -far : far, x = 8 + nx * far - nz * along, z = 8 + nz * far + nx * along;
                corner(buffer, pose, look, x, y, z, x, z, color);
            }
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Look look, float x, float y, float z, float u, float v, int color) {
        // As bright as in a tank, no matter which way it lies.
        buffer.addVertex(pose, x / PIXELS, y / PIXELS, z / PIXELS).setColor(color).setUv(look.u(u / PIXELS), look.v(v / PIXELS)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(look.light).setNormal(0, 1, 0);
    }

    private static int shade(int color, float bright, float dense) {
        return FastColor.ARGB32.color((int) (FastColor.ARGB32.alpha(color) * dense), (int) (FastColor.ARGB32.red(color) * bright), (int) (FastColor.ARGB32.green(color) * bright), (int) (FastColor.ARGB32.blue(color) * bright));
    }

    /**
     * A cube with the same pictures as a pool, around its middle. It tumbles like the one in a copper blaze.
     *
     * @param turned for how many ticks it has done that
     */
    static void block(FluidCube cube, float edge, float turned, float age, PoseStack poseStack, MultiBufferSource buffers) {
        if (edge <= 0.02F) return;
        // It wobbles, but not by much, and it is a little smaller than the hole that it has left.
        float half = edge / 2 * 0.985F, swell = 1 + 0.025F * Mth.sin(age * 0.23F);
        poseStack.pushPose();
        Quaternionf turn = new Quaternionf().rotationY(turned * 0.07F).rotateX(turned * 0.043F).rotateZ(0.6F * Ease.smooth(turned, 0, 30));
        poseStack.mulPose(turn);
        tiles(look(cube.level(), cube.blockPosition(), cube.fluid(), false, 5), new Vector3f(-half / swell, -half * swell, -half / swell), new Vector3f(half / swell, half * swell, half / swell), turn, poseStack, buffers);
        poseStack.popPose();
    }

    /**
     * A box with a picture for every block, which is cut off where the box ends.
     *
     * @param turn how it has been turned, as the light keeps coming from above
     */
    private static void tiles(Look look, Vector3f from, Vector3f to, Quaternionf turn, PoseStack poseStack, MultiBufferSource buffers) {
        VertexConsumer buffer = buffers.getBuffer(SHEET);
        PoseStack.Pose pose = poseStack.last();
        Vector3f up = turn.transformInverse(new Vector3f(0, 1, 0));
        for (int axis = 0; axis < 3; axis++) {
            int across = axis == 0 ? 2 : 0, along = axis == 1 ? 2 : 1;
            float wide = to.get(across) - from.get(across), high = to.get(along) - from.get(along);
            for (int side = 0; side < 2; side++) {
                Vector3f normal = turn.transform(new Vector3f().setComponent(axis, side * 2 - 1));
                // The sides of a pool are a little darker than its surface.
                float shade = normal.y * normal.y * (normal.y > 0 ? 1 : 0.6F) + normal.x * normal.x * 0.75F + normal.z * normal.z * 0.88F;
                int color = FastColor.ARGB32.color(FastColor.ARGB32.alpha(look.color), (int) (FastColor.ARGB32.red(look.color) * shade), (int) (FastColor.ARGB32.green(look.color) * shade), (int) (FastColor.ARGB32.blue(look.color) * shade));
                for (float a = 0; a < wide - 1.0E-4F; a += 1) {
                    for (float b = 0; b < high - 1.0E-4F; b += 1) {
                        float right = Math.min(wide - a, 1), top = Math.min(high - b, 1);
                        for (int i = 0; i < 4; i++) {
                            float u = i == 1 || i == 2 ? right : 0, v = i > 1 ? top : 0;
                            Vector3f at = new Vector3f().setComponent(axis, side == 0 ? from.get(axis) : to.get(axis)).setComponent(across, from.get(across) + a + u).setComponent(along, from.get(along) + b + v);
                            buffer.addVertex(pose, at.x, at.y, at.z).setColor(color).setUv(look.u(u), look.v(1 - v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(look.light).setNormal(pose, up.x, up.y, up.z);
                        }
                    }
                }
            }
        }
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

    /**
     * Flat like a drawing, and always turned towards the viewer. It is made of slices that are one pixel long. Each of them is moved up or down
     * and starts and ends by whole pixels only, so that the wobble looks like it was drawn, and the picture on it flows along by whole pixels too.
     */
    private static void stream(Look look, Vec3 from, Vec3 to, Vec3 viewer, float power, float age, PoseStack poseStack, MultiBufferSource buffers) {
        Vec3 way = to.subtract(from);
        double length = Light.length(way);
        if (length < 0.2) return;
        Vec3 ahead = way.normalize(), across = ahead.cross(viewer.subtract(from)), up = new Vec3(0, 1, 0);
        // Right along the stream there is no such side.
        if (across.lengthSqr() < 1.0E-4) across = ahead.cross(Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : up);
        across = across.normalize();
        if (across.y < 0) across = across.scale(-1);
        VertexConsumer buffer = buffers.getBuffer(SHEET);
        PoseStack.Pose pose = poseStack.last();
        int slices = Mth.ceil(length * PIXELS), flow = (int) (age * FLOW), beat = (int) age;
        double rise = across.dot(up);
        for (int slice = 0; slice < slices; slice++) {
            float along = (slice + 0.5F) / PIXELS, share = along / (float) length;
            // It hangs through a little, and waves run along it.
            double bow = length * 0.09 * share * (1 - share), loose = Math.min(along / 2, 1);
            float wave = Mth.sin(along * 1.9F - beat * 0.95F) * 1.5F + Mth.sin(along * 4.3F - beat * 1.7F) * 0.8F;
            float half = (1.6F + 1.7F * Math.min(along / 5, 1)) * power;
            double middle = bow * rise * PIXELS + wave * loose;
            // Both edges are ragged on their own, and those frays flow along too.
            int fray = Math.floorMod(slice - flow, 1 << 20), top = (int) Math.round(middle + half + fray(fray, 0) * loose), bottom = (int) Math.round(middle - half - fray(fray, 1) * loose);
            if (top <= bottom) top = bottom + 1;
            Vec3 at = from.add(ahead.scale(slice / (double) PIXELS)).add(up.subtract(across.scale(rise)).scale(bow));
            Vec3 next = at.add(ahead.scale(1.0 / PIXELS));
            slice(buffer, pose, look, at, next, across, bottom, bottom + 1, fray, 0.68F);
            if (top - bottom > 2) {
                slice(buffer, pose, look, at, next, across, bottom + 1, top - 1, fray, 0.88F);
                slice(buffer, pose, look, at, next, across, top - 1, top, fray, 1);
            } else if (top - bottom > 1) slice(buffer, pose, look, at, next, across, bottom + 1, top, fray, 1);
            // Single drops fly along beside it.
            int drop = Math.floorDiv(fray, 3), which = hash(drop, 2) % 9;
            if (which > 1 || loose < 1) continue;
            int off = which == 0 ? top + 1 + hash(drop, 3) % 3 : bottom - 3 - hash(drop, 3) % 3;
            slice(buffer, pose, look, at, next, across, off, off + 2, fray, 0.9F);
        }
    }

    /** Which pixels of its edge stick out: runs of a few of them, by up to two pixels. */
    private static int fray(int pixel, int edge) {
        int run = hash(Math.floorDiv(pixel + edge * 2, 4), edge) % 8;
        return run < 4 ? 0 : run < 7 ? 1 : 2;
    }

    private static int hash(int number, int kind) {
        int mixed = (number * 31 + kind) * 0x9E3779B1;
        return (mixed ^ mixed >>> 15) * 0x85EBCA6B >>> 8;
    }

    /** One pixel along the stream and some across, with the matching pixels of the picture. */
    private static void slice(VertexConsumer buffer, PoseStack.Pose pose, Look look, Vec3 at, Vec3 next, Vec3 across, int low, int high, int pixel, float shade) {
        int color = look.color, column = Math.floorMod(pixel, PIXELS);
        color = FastColor.ARGB32.color(FastColor.ARGB32.alpha(color), (int) (FastColor.ARGB32.red(color) * shade), (int) (FastColor.ARGB32.green(color) * shade), (int) (FastColor.ARGB32.blue(color) * shade));
        // The picture must not end in the middle of it.
        int row = Math.floorMod(low, PIXELS - (high - low) + 1);
        float left = look.u(row / 16F), right = look.u((row + high - low) / 16F), top = look.v(1 - column / 16F), bottom = look.v(1 - (column + 1) / 16F);
        Vec3 down = across.scale(low / (double) PIXELS), up = across.scale(high / (double) PIXELS);
        corner(buffer, pose, look, color, at.add(down), left, top);
        corner(buffer, pose, look, color, next.add(down), left, bottom);
        corner(buffer, pose, look, color, next.add(up), right, bottom);
        corner(buffer, pose, look, color, at.add(up), right, top);
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Look look, int color, Vec3 at, float u, float v) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(look.light).setNormal(pose, 0, 1, 0);
    }
}

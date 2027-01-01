package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import io.github.ashrielv.thebrine.TheBrine;
import it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Draws things that are made of light: flares, flames and beams. */
final class Light extends RenderStateShard {
    private static final int SIDES = 8, FLAME_FRAMES = 6;
    /** In blocks. No beam reaches that far. */
    private static final int LONGEST = 256;
    private static final RenderType GLOW = RenderType.eyes(TheBrine.id("textures/particle/glow.png"));
    private static final RenderType[] FLAMES = new RenderType[FLAME_FRAMES];
    /** Adds to what is behind it, and covers it. */
    private static final RenderType BRIGHT = create("the_brine_bright", LIGHTNING_TRANSPARENCY), SOLID = create("the_brine_solid", TRANSLUCENT_TRANSPARENCY);

    /** The same as {@link RenderType#entityCutout}, but the game does not put it off until the fire in the cage is there already. */
    static final RenderType CAGE = RenderType.create("the_brine_cage", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, false, RenderType.CompositeState.builder()
            .setShaderState(RENDERTYPE_ENTITY_CUTOUT_SHADER)
            .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
            .setTransparencyState(NO_TRANSPARENCY)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .createCompositeState(true));

    static {
        for (int i = 0; i < FLAME_FRAMES; i++) FLAMES[i] = RenderType.entityTranslucentEmissive(TheBrine.id("textures/particle/metal_flame_" + i + ".png"));
    }

    private Light() {
        super("the_brine_light", () -> {
        }, () -> {
        });
    }

    /** It covers what is behind it, and nobody sees its other side through it. */
    static final RenderType PLASMA = RenderType.create("the_brine_plasma", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
            .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setWriteMaskState(COLOR_DEPTH_WRITE)
            .createCompositeState(false));

    private static RenderType create(String name, TransparencyStateShard transparency) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, true, RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                .setTransparencyState(transparency)
                .setCullState(NO_CULL)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false));
    }

    static int fade(int color, float strength) {
        strength = Mth.clamp(strength, 0, 1);
        return FastColor.ARGB32.color(255, (int) ((color >> 16 & 255) * strength), (int) ((color >> 8 & 255) * strength), (int) ((color & 255) * strength));
    }

    static int mix(int from, int to, float share) {
        return FastColor.ARGB32.lerp(Mth.clamp(share, 0, 1), 0xFF000000 | from, 0xFF000000 | to);
    }

    /** A soft glow that faces the camera. */
    static void glow(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, int color, float strength) {
        if (size <= 0.01F || strength <= 0.01F) return;
        sprite(poseStack, Overwater.of(buffers).getBuffer(GLOW), at, size, 0, fade(color, strength), 0, 1);
    }

    /** A flare: the glow, a hot core, and a cross of light that turns. */
    static void flare(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, int color, int core, float age) {
        glow(poseStack, buffers, at, size * 1.9F, color, 0.75F);
        glow(poseStack, buffers, at, size * (0.95F + 0.1F * Mth.sin(age * 1.9F)), core, 1);
        glow(poseStack, buffers, at, size * 0.55F, core, 1);
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        poseStack.mulPose(Axis.ZP.rotation(age * 0.13F));
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        for (int i = 0; i < 4; i++) {
            poseStack.mulPose(Axis.ZP.rotation(Mth.HALF_PI));
            float length = size * (0.85F + 0.25F * Mth.sin(age * 1.3F + i * 2)), width = size * 0.07F;
            PoseStack.Pose pose = poseStack.last();
            buffer.addVertex(pose, 0, -width, 0).setColor(core | 0xFF000000);
            buffer.addVertex(pose, length, 0, 0).setColor(color & 0xFFFFFF);
            buffer.addVertex(pose, length, 0, 0).setColor(color & 0xFFFFFF);
            buffer.addVertex(pose, 0, width, 0).setColor(core | 0xFF000000);
        }
        poseStack.popPose();
    }

    /** Which picture of a flame to show at this age, where it starts over after 1. */
    static int flameFrame(float age) {
        return Math.min((int) (Mth.positiveModulo(age, 1) * FLAME_FRAMES), FLAME_FRAMES - 1);
    }

    /** A lick of fire. Those with the same frame should be drawn one after the other, as each change costs time. */
    static void flame(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, int color, int frame, float alpha) {
        sprite(poseStack, Overwater.of(buffers).getBuffer(FLAMES[frame]), at, size, 0, FastColor.ARGB32.color((int) (255 * Mth.clamp(alpha, 0, 1)), color), 0, 1);
    }

    /** Whatever comes next faces the camera, also if all of it has been turned before, as on a wall or on a sub-level. */
    private static void face(PoseStack poseStack) {
        Matrix3f turned = new Matrix3f(poseStack.last().pose());
        // In an inventory the game takes care of that by itself, and everything there is much larger.
        if (Math.abs(turned.determinant() - 1) < 0.01F) poseStack.mulPose(turned.getNormalizedRotation(new Quaternionf()).invert());
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
    }

    static void sprite(PoseStack poseStack, VertexConsumer buffer, Vec3 at, float size, float roll, int color, float v0, float v1) {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        face(poseStack);
        if (roll != 0) poseStack.mulPose(Axis.ZP.rotation(roll));
        poseStack.scale(size, size, size);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? 1 : 0, y = i / 2;
            buffer.addVertex(pose, x - 0.5F, y - 0.5F, 0).setColor(color).setUv(x, Mth.lerp(y, v1, v0)).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
        poseStack.popPose();
    }

    /**
     * A round beam with a white-hot core, two strands that wind around it, and flares at both ends. It is narrow at the mouth.
     *
     * @param width how thick the core is, in blocks
     * @param power from 0 to 1, how much of the beam there is
     */
    static void beam(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, int color, int core, float power, float age) {
        beam(poseStack, buffers, from, to, width, width, color, core, power, age);
    }

    /** Whatever goes wrong with one of its ends, nothing may be so long that the game never gets done with it. */
    static float length(Vec3 way) {
        return (float) Math.min(way.length(), LONGEST);
    }

    /** The same, but it gets wider or narrower on its way. */
    static void beam(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, float end, int color, int core, float power, float age) {
        Vec3 way = to.subtract(from);
        float length = length(way);
        if (length < 0.05F || power <= 0) return;
        to = from.add(way = way.normalize().scale(length));
        Vec3 ahead = way.scale(1 / length), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        float wider = end / width, pulse = width * (0.4F + 0.6F * power) * (1 + 0.07F * Mth.sin(age * 2.3F) + 0.05F * Mth.sin(age * 3.7F));
        VertexConsumer bright = Overwater.of(buffers).getBuffer(BRIGHT);
        tube(poseStack, bright, from, ahead, side, up, length, wider, pulse * 2.6F, fadeAlpha(color, 0.16F * power), age);
        tube(poseStack, bright, from, ahead, side, up, length, wider, pulse * 1.7F, fadeAlpha(color, 0.3F * power), age);
        VertexConsumer solid = Overwater.of(buffers).getBuffer(SOLID);
        tube(poseStack, solid, from, ahead, side, up, length, wider, pulse * 1.15F, fadeAlpha(mix(color, core, 0.5F), 0.6F * power), age);
        tube(poseStack, solid, from, ahead, side, up, length, wider, pulse * 0.7F, fadeAlpha(core, 0.96F * power), age);
        bright = Overwater.of(buffers).getBuffer(BRIGHT);
        for (int strand = 0; strand < 2; strand++) helix(poseStack, bright, from, ahead, side, up, length, wider, pulse * 1.75F, fadeAlpha(core, 0.75F * power), age, strand * Mth.PI);
        flare(poseStack, buffers, from, Math.max(width, end * 0.7F) * 5 * power, color, core, age);
        flare(poseStack, buffers, to.subtract(ahead.scale(0.08)), Math.max(width * 6.5F, end * 4) * power, color, core, -age);
    }

    /** What is left in the air behind something fast: nothing where it came from, and more and more towards where it is. */
    static void streak(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, int color, float strength) {
        Vec3 way = to.subtract(from);
        float length = (float) way.length();
        if (length < 0.05F || strength <= 0.01F) return;
        Vec3 ahead = way.scale(1 / length), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < SIDES; i++) {
            float a = Mth.TWO_PI * i / SIDES, b = a + Mth.TWO_PI / SIDES;
            vertex(buffer, pose, ring(from, ahead, side, up, 0, a, width * 0.25F), fadeAlpha(color, 0));
            vertex(buffer, pose, ring(from, ahead, side, up, 0, b, width * 0.25F), fadeAlpha(color, 0));
            vertex(buffer, pose, ring(from, ahead, side, up, length, b, width), fadeAlpha(color, strength));
            vertex(buffer, pose, ring(from, ahead, side, up, length, a, width), fadeAlpha(color, strength));
        }
    }

    /**
     * Rows of glowing pixels behind something fast that spins, one behind each of its tips. They get thinner and darker in steps.
     *
     * @param back  where they go, away from its movement
     * @param twist how far they wind around that line, in radians per block
     */
    static void wake(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Vec3 back, float radius, float length, int strands, float phase, float twist, int color, float strength) {
        if (strength <= 0.01F) return;
        Vec3 side = Math.abs(back.y) > 0.99 ? new Vec3(1, 0, 0) : back.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(back);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        PoseStack.Pose pose = poseStack.last();
        float step = 0.125F;
        int steps = (int) (length / step);
        for (int i = 0; i < steps; i++) {
            float left = Mth.ceil((1 - i / (float) steps) * 4) / 4F, half = (left > 0.5F ? 1 : 0.5F) / 16;
            int tint = fadeAlpha(color, strength * left);
            for (int strand = 0; strand < strands; strand++) {
                Vec3 middle = ring(at, back, side, up, i * step, phase + strand * Mth.TWO_PI / strands + i * step * twist, radius);
                for (int face = 0; face < 4; face++) {
                    float a = Mth.HALF_PI * face + Mth.PI / 4, b = a + Mth.HALF_PI, corner = half * Mth.SQRT_OF_TWO;
                    vertex(buffer, pose, ring(middle, back, side, up, 0, a, corner), tint);
                    vertex(buffer, pose, ring(middle, back, side, up, 0, b, corner), tint);
                    vertex(buffer, pose, ring(middle, back, side, up, step, b, corner), tint);
                    vertex(buffer, pose, ring(middle, back, side, up, step, a, corner), tint);
                }
            }
        }
    }

    /** A straight bit of something that glows, with four flat sides. It either adds to what is behind it, or covers it. */
    static void bar(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, int color, float strength, boolean adds) {
        Vec3 way = to.subtract(from);
        float length = (float) way.length();
        if (length < 0.001F) return;
        Vec3 ahead = way.scale(1 / length), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(adds ? BRIGHT : SOLID);
        PoseStack.Pose pose = poseStack.last();
        int tint = fadeAlpha(color, strength);
        // A little longer than it has to be, so that there are no gaps at the corners.
        float corner = width / 2 * Mth.SQRT_OF_TWO, extra = adds ? 0 : width * 0.3F;
        for (int face = 0; face < 4; face++) {
            float a = Mth.HALF_PI * face + Mth.PI / 4, b = a + Mth.HALF_PI;
            vertex(buffer, pose, ring(from, ahead, side, up, -extra, a, corner), tint);
            vertex(buffer, pose, ring(from, ahead, side, up, -extra, b, corner), tint);
            vertex(buffer, pose, ring(from, ahead, side, up, length + extra, b, corner), tint);
            vertex(buffer, pose, ring(from, ahead, side, up, length + extra, a, corner), tint);
        }
    }

    /** A thin streak that fades towards both of its ends. */
    static void wisp(PoseStack poseStack, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, int color, float strength) {
        Vec3 way = to.subtract(from);
        if (strength <= 0.01F || way.lengthSqr() < 1.0E-5) return;
        Vec3 ahead = way.normalize(), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead), middle = from.add(way.scale(0.5));
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        PoseStack.Pose pose = poseStack.last();
        int full = fadeAlpha(color, strength), none = fadeAlpha(color, 0);
        for (Vec3 across : new Vec3[]{side.scale(width), up.scale(width)}) {
            vertex(buffer, pose, from, none);
            vertex(buffer, pose, middle.add(across), full);
            vertex(buffer, pose, to, none);
            vertex(buffer, pose, middle.subtract(across), full);
        }
    }

    /** A ring around this direction, brightest in the middle of its band. */
    static void ring(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, Vec3 ahead, float radius, float width, int color, float strength) {
        if (strength <= 0.01F) return;
        Vec3 side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        PoseStack.Pose pose = poseStack.last();
        int steps = 28, none = fadeAlpha(color, 0), full = fadeAlpha(color, strength);
        for (int i = 0; i < steps; i++) {
            float a = Mth.TWO_PI * i / steps, b = a + Mth.TWO_PI / steps;
            for (int half = -1; half <= 1; half += 2) {
                vertex(buffer, pose, ring(at, ahead, side, up, 0, a, radius), full);
                vertex(buffer, pose, ring(at, ahead, side, up, 0, b, radius), full);
                vertex(buffer, pose, ring(at, ahead, side, up, 0, b, radius + width * half), none);
                vertex(buffer, pose, ring(at, ahead, side, up, 0, a, radius + width * half), none);
            }
        }
    }

    /** A flat glowing piece, half as large as these two sides are long. */
    static void tile(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, Vec3 across, Vec3 along, int color, float strength) {
        tile(poseStack, Overwater.of(buffers).getBuffer(SOLID), middle, across, along, color, strength);
    }

    /** The same, but it only adds to what is behind it. */
    static void shine(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, Vec3 across, Vec3 along, int color, float strength) {
        tile(poseStack, Overwater.of(buffers).getBuffer(BRIGHT), middle, across, along, color, strength);
    }

    private static void tile(PoseStack poseStack, VertexConsumer buffer, Vec3 middle, Vec3 across, Vec3 along, int color, float strength) {
        PoseStack.Pose pose = poseStack.last();
        int tint = fadeAlpha(color, strength);
        vertex(buffer, pose, middle.subtract(across).subtract(along), tint);
        vertex(buffer, pose, middle.add(across).subtract(along), tint);
        vertex(buffer, pose, middle.add(across).add(along), tint);
        vertex(buffer, pose, middle.subtract(across).add(along), tint);
    }

    /** The size of a pixel of the usual textures. */
    static final float PIXEL = 1 / 16F;

    /** What glows without adding to what is behind it, for those that draw their own shapes with it. */
    static VertexConsumer solid(MultiBufferSource buffers) {
        return Overwater.of(buffers).getBuffer(SOLID);
    }

    /** The same with what only adds to it. */
    static VertexConsumer bright(MultiBufferSource buffers) {
        return Overwater.of(buffers).getBuffer(BRIGHT);
    }

    /** A little cube around this point. */
    private static void cube(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float half, int color) {
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int corner = 0; corner < 4; corner++) {
                    float a = corner == 1 || corner == 2 ? half : -half, b = corner > 1 ? half : -half, c = side * half;
                    buffer.addVertex(pose, x + (axis == 0 ? c : a), y + (axis == 1 ? c : axis == 0 ? a : b), z + (axis == 2 ? c : b)).setColor(color);
                }
            }
        }
    }

    /** A level ring of glowing pixels. */
    static void pixelRing(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, float radius, float thickness, int color, int core, float strength) {
        if (strength <= 0.02F) return;
        LongSet cells = new LongOpenHashSet();
        int steps = Math.max(12, (int) (radius * 110));
        for (int i = 0; i < steps; i++) {
            float around = Mth.TWO_PI * i / steps;
            cells.add(BlockPos.asLong(Math.round(Mth.cos(around) * radius / PIXEL), 0, Math.round(Mth.sin(around) * radius / PIXEL)));
        }
        PoseStack.Pose pose = poseStack.last();
        for (int layer = 0; layer < 2; layer++) {
            VertexConsumer buffer = Overwater.of(buffers).getBuffer(layer == 0 ? BRIGHT : SOLID);
            int tint = layer == 0 ? fadeAlpha(color, 0.3F * strength) : fadeAlpha(mix(color, core, 0.35F), strength);
            for (long cell : cells) {
                cube(buffer, pose, (float) middle.x + BlockPos.getX(cell) * PIXEL, (float) middle.y, (float) middle.z + BlockPos.getZ(cell) * PIXEL, PIXEL * thickness * (layer == 0 ? 1.1F : 0.5F), tint);
            }
        }
    }

    /** The same around any axis. */
    static void pixelRing(PoseStack poseStack, MultiBufferSource buffers, Vec3 middle, Vec3 axis, float radius, float thickness, int color, int core, float strength) {
        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) axis.x, (float) axis.y, (float) axis.z));
        pixelRing(poseStack, buffers, Vec3.ZERO, radius, thickness, color, core, strength);
        poseStack.popPose();
    }

    /** Glowing pixels along where something has been, newest place first and all of them in the world. They stay where they are, and get smaller towards the end. */
    static void pixelTrail(PoseStack poseStack, MultiBufferSource buffers, Vec3 origin, Iterable<Vec3> places, int count, int color, int core, float strength) {
        // The grid is that of the blocks.
        Vec3 base = new Vec3(Math.floor(origin.x), Math.floor(origin.y), Math.floor(origin.z));
        Long2FloatLinkedOpenHashMap cells = new Long2FloatLinkedOpenHashMap();
        Vec3 last = null;
        int number = 0;
        for (Vec3 place : places) {
            Vec3 at = place.subtract(base);
            if (last != null) {
                int steps = Math.max(1, (int) Math.ceil(at.distanceTo(last) / PIXEL));
                for (int i = 0; i < steps; i++) {
                    Vec3 point = last.lerp(at, i / (double) steps);
                    cells.putIfAbsent(BlockPos.asLong(Mth.floor(point.x / PIXEL), Mth.floor(point.y / PIXEL), Mth.floor(point.z / PIXEL)), 1 - (number - 1 + i / (float) steps) / count);
                }
            }
            last = at;
            number++;
        }
        PoseStack.Pose pose = poseStack.last();
        Vec3 shift = base.subtract(origin);
        for (int layer = 0; layer < 2; layer++) {
            VertexConsumer buffer = Overwater.of(buffers).getBuffer(layer == 0 ? BRIGHT : SOLID);
            for (Long2FloatMap.Entry cell : cells.long2FloatEntrySet()) {
                float left = cell.getFloatValue();
                if (left <= 0) continue;
                cube(buffer, pose, (float) shift.x + (BlockPos.getX(cell.getLongKey()) + 0.5F) * PIXEL, (float) shift.y + (BlockPos.getY(cell.getLongKey()) + 0.5F) * PIXEL, (float) shift.z + (BlockPos.getZ(cell.getLongKey()) + 0.5F) * PIXEL,
                        PIXEL * (0.35F + 0.65F * left) * (layer == 0 ? 1.1F : 0.5F), layer == 0 ? fadeAlpha(color, 0.35F * strength * left) : fadeAlpha(mix(color, core, left), strength * Math.min(1, left * 1.6F)));
            }
        }
    }

    /** A star with four points, made of pixels, that faces the camera. */
    static void star(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, int length, int color, int core, float strength) {
        if (strength <= 0.02F || length < 1) return;
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        face(poseStack);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(SOLID);
        for (int arm = 0; arm < 4; arm++) {
            int dx = arm == 0 ? 1 : arm == 1 ? -1 : 0, dy = arm == 2 ? 1 : arm == 3 ? -1 : 0;
            for (int i = arm == 0 ? 0 : 1; i <= length; i++) {
                float share = i / (length + 1F), x = dx * i * PIXEL, y = dy * i * PIXEL, half = PIXEL / 2;
                int tint = fadeAlpha(mix(core, color, share), strength * (1 - share * 0.7F));
                buffer.addVertex(pose, x - half, y - half, 0).setColor(tint);
                buffer.addVertex(pose, x + half, y - half, 0).setColor(tint);
                buffer.addVertex(pose, x + half, y + half, 0).setColor(tint);
                buffer.addVertex(pose, x - half, y + half, 0).setColor(tint);
            }
        }
        poseStack.popPose();
        glow(poseStack, buffers, at, length * PIXEL * 1.6F, color, strength * 0.5F);
    }

    /** A little picture that glows and faces the camera. In its rows, # stands for a pixel of the core, + for one of the other color, and everything else for nothing. */
    static void picture(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, String[] rows, float size, int color, int core, float strength) {
        if (strength <= 0.02F) return;
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        face(poseStack);
        poseStack.scale(size * PIXEL, size * PIXEL, size * PIXEL);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(SOLID);
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                char kind = rows[row].charAt(column);
                if (kind != '#' && kind != '+') continue;
                float x = column - rows[row].length() / 2F, y = rows.length / 2F - row;
                int tint = fadeAlpha(kind == '#' ? core : color, strength);
                buffer.addVertex(pose, x, y - 1, 0).setColor(tint);
                buffer.addVertex(pose, x + 1, y - 1, 0).setColor(tint);
                buffer.addVertex(pose, x + 1, y, 0).setColor(tint);
                buffer.addVertex(pose, x, y, 0).setColor(tint);
            }
        }
        poseStack.popPose();
    }

    static int fadeAlpha(int color, float alpha) {
        return FastColor.ARGB32.color((int) (255 * Mth.clamp(alpha, 0, 1)), color);
    }

    private static void tube(PoseStack poseStack, VertexConsumer buffer, Vec3 from, Vec3 ahead, Vec3 side, Vec3 up, float length, float wider, float radius, int color, float age) {
        // The mouth, where it widens, and then the rest of it.
        float[] stops = {0, Math.min(0.5F, length * 0.3F), length}, sizes = {0.35F, Mth.lerp(stops[1] / length, 1, wider), wider};
        PoseStack.Pose pose = poseStack.last();
        for (int part = 0; part < 2; part++) {
            for (int i = 0; i < SIDES; i++) {
                float a = Mth.TWO_PI * i / SIDES + age * 0.2F, b = a + Mth.TWO_PI / SIDES;
                vertex(buffer, pose, ring(from, ahead, side, up, stops[part], a, radius * sizes[part]), color);
                vertex(buffer, pose, ring(from, ahead, side, up, stops[part], b, radius * sizes[part]), color);
                vertex(buffer, pose, ring(from, ahead, side, up, stops[part + 1], b, radius * sizes[part + 1]), color);
                vertex(buffer, pose, ring(from, ahead, side, up, stops[part + 1], a, radius * sizes[part + 1]), color);
            }
        }
    }

    private static void helix(PoseStack poseStack, VertexConsumer buffer, Vec3 from, Vec3 ahead, Vec3 side, Vec3 up, float length, float wider, float radius, int color, float age, float phase) {
        PoseStack.Pose pose = poseStack.last();
        float step = 0.22F, width = 0.05F;
        for (int i = 0; i * step < length; i++) {
            float d = i * step, end = Math.min(d + step, length);
            float a = d * 2.4F - age * 1.1F + phase, b = end * 2.4F - age * 1.1F + phase;
            float ra = radius * Math.min(1, 0.3F + d) * Mth.lerp(d / length, 1, wider), rb = radius * Math.min(1, 0.3F + end) * Mth.lerp(end / length, 1, wider);
            vertex(buffer, pose, ring(from, ahead, side, up, d, a, ra), color);
            vertex(buffer, pose, ring(from, ahead, side, up, d + width * 2, a + 0.12F, ra), color);
            vertex(buffer, pose, ring(from, ahead, side, up, end + width * 2, b + 0.12F, rb), color);
            vertex(buffer, pose, ring(from, ahead, side, up, end, b, rb), color);
        }
    }

    private static Vec3 ring(Vec3 from, Vec3 ahead, Vec3 side, Vec3 up, float along, float angle, float radius) {
        return from.add(ahead.scale(along)).add(side.scale(Mth.cos(angle) * radius)).add(up.scale(Mth.sin(angle) * radius));
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, int color) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
    }

    /** What the eye still sees of a rod that whirls around: a sector of a ring that fades out behind it, or in front of it if the span is negative. Angles count like atan2(z, x). */
    static void trail(PoseStack poseStack, MultiBufferSource buffers, float height, float inner, float outer, float angle, float span, int color, float strength) {
        if (strength <= 0.01F || Math.abs(span) <= 0.01F) return;
        VertexConsumer buffer = Overwater.of(buffers).getBuffer(BRIGHT);
        PoseStack.Pose pose = poseStack.last();
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            float a = angle - span * i / steps, b = angle - span * (i + 1) / steps, sa = 1 - i / (float) steps, sb = 1 - (i + 1) / (float) steps;
            int near = fadeAlpha(color, strength * sa * sa), far = fadeAlpha(color, strength * sb * sb);
            vertex(buffer, pose, new Vec3(Mth.cos(a) * inner, height, Mth.sin(a) * inner), near & 0xFFFFFF | (near >>> 26) << 24);
            vertex(buffer, pose, new Vec3(Mth.cos(a) * outer, height, Mth.sin(a) * outer), near);
            vertex(buffer, pose, new Vec3(Mth.cos(b) * outer, height, Mth.sin(b) * outer), far);
            vertex(buffer, pose, new Vec3(Mth.cos(b) * inner, height, Mth.sin(b) * inner), far & 0xFFFFFF | (far >>> 26) << 24);
        }
    }
}

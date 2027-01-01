package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import io.github.ashrielv.thebrine.compat.SubLevels;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Light does not show up in the depth of the picture. The game paints water and clouds after everything that moves, so it paints them over all light, even if they are far behind that, as on the open sea.
 * That is why light waits here until they are there. But whatever is behind a surface of water or behind stained glass has to be there before those, or nobody would see it through them. So for each piece, this looks at what is between it and the eye.
 */
public final class Overwater implements MultiBufferSource {
    private static final Overwater INSTANCE = new Overwater();

    /** For how many ticks it remembers what is in the way, and a few more, so that not all of it is forgotten at once. How far the eye gets before it has to look again, in blocks. */
    private static final int KEEPS = 8, MORE = 5;
    private static final double MOVES = 2;
    private static final int MOST = 8192;

    private final Batches waiting = new Batches();
    private final Map<RenderType, Sieve> sieves = new HashMap<>();
    /** Whether there is going to be a later in this picture. */
    private boolean open;

    @Nullable
    private Camera camera;
    /** Whether there is nothing in the way to each of the blocks that somebody has asked for lately, and until when that is good: the tick times two, and one more if it is clear. */
    private final Long2LongOpenHashMap clear = new Long2LongOpenHashMap();
    private Vec3 eye = Vec3.ZERO;
    private boolean under;
    private final Reference2BooleanOpenHashMap<BlockState> glassy = new Reference2BooleanOpenHashMap<>();
    private long now;

    private Overwater() {
    }

    /** Hands over where to draw something that glows. In a menu, or if it is not for the picture of the world, that is where it would go anyway. */
    static MultiBufferSource of(MultiBufferSource buffers) {
        return INSTANCE.open && buffers == Minecraft.getInstance().renderBuffers().bufferSource() ? INSTANCE : buffers;
    }

    /** Other resources, other models. */
    static void forget() {
        INSTANCE.glassy.clear();
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) INSTANCE.begin(event.getCamera());
        // With the best graphics, the game puts its picture together out of several at the very end.
        else if (event.getStage() == (Minecraft.useShaderTransparency() ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_WEATHER)) INSTANCE.paint();
    }

    private void begin(Camera camera) {
        // The last picture has never been completed.
        this.waiting.forget();
        this.sieves.values().forEach(sieve -> sieve.corner = 0);
        this.camera = camera;
        this.open = Minecraft.getInstance().level != null;
        if (this.open && this.now != Minecraft.getInstance().level.getGameTime()) {
            Level level = Minecraft.getInstance().level;
            Vec3 eye = camera.getPosition();
            boolean under = isUnder(level, BlockPos.containing(eye), eye);
            // Time may also have been turned back, and this may be another world.
            if (under != this.under || eye.distanceToSqr(this.eye) > MOVES * MOVES || Math.abs(level.getGameTime() - this.now) > KEEPS || this.clear.size() > MOST) {
                this.clear.clear();
                this.eye = eye;
                this.under = under;
            }
            this.now = level.getGameTime();
        }
    }

    // What waits

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        // Those get lost at the very end with the best graphics.
        boolean lost = Minecraft.useShaderTransparency() && (type == Sheets.translucentItemSheet() || type == Sheets.translucentCullBlockSheet());
        return lost || type.mode() != VertexFormat.Mode.QUADS ? game().getBuffer(type) : this.sieves.computeIfAbsent(type, Sieve::new);
    }

    private static MultiBufferSource game() {
        return Minecraft.getInstance().renderBuffers().bufferSource();
    }

    private void paint() {
        this.open = false;
        this.waiting.paint();
    }

    /** Whether it only ever makes things brighter. Then it does not matter which of two comes first. */
    private static boolean adds(RenderType type) {
        return type == Light.BRIGHT || type.toString().startsWith("RenderType[eyes:");
    }

    /** Collects the four corners of a piece before it decides where that goes. */
    private final class Sieve implements VertexConsumer {
        private static final int COLOR = 1, UV = 2, OVERLAY = 4, LIGHT = 8, NORMAL = 16;

        private final RenderType type;
        private final boolean adds;
        /** What makes up a corner of this kind. */
        private final int all;
        private final float[] places = new float[12], uvs = new float[8], normals = new float[12];
        private final int[] colors = new int[4], overlays = new int[8], lights = new int[8];
        private int corner, there;

        Sieve(RenderType type) {
            this.type = type;
            this.adds = adds(type);
            VertexFormat format = type.format();
            this.all = (format.contains(VertexFormatElement.COLOR) ? COLOR : 0) | (format.contains(VertexFormatElement.UV0) ? UV : 0) | (format.contains(VertexFormatElement.UV1) ? OVERLAY : 0) | (format.contains(VertexFormatElement.UV2) ? LIGHT : 0)
                    | (format.contains(VertexFormatElement.NORMAL) ? NORMAL : 0);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.there = 0;
            this.places[this.corner * 3] = x;
            this.places[this.corner * 3 + 1] = y;
            this.places[this.corner * 3 + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            this.colors[this.corner] = alpha << 24 | red << 16 | green << 8 | blue;
            return this.has(COLOR);
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.uvs[this.corner * 2] = u;
            this.uvs[this.corner * 2 + 1] = v;
            return this.has(UV);
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.overlays[this.corner * 2] = u;
            this.overlays[this.corner * 2 + 1] = v;
            return this.has(OVERLAY);
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.lights[this.corner * 2] = u;
            this.lights[this.corner * 2 + 1] = v;
            return this.has(LIGHT);
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            this.normals[this.corner * 3] = x;
            this.normals[this.corner * 3 + 1] = y;
            this.normals[this.corner * 3 + 2] = z;
            return this.has(NORMAL);
        }

        private VertexConsumer has(int part) {
            if ((part & this.all) == 0 || (this.there & part) != 0) return this;
            this.there |= part;
            if (this.there == this.all && ++this.corner == 4) {
                this.corner = 0;
                this.pass();
            }
            return this;
        }

        private void pass() {
            float x = 0, y = 0, z = 0;
            for (int i = 0; i < 4; i++) {
                x += this.places[i * 3] / 4;
                y += this.places[i * 3 + 1] / 4;
                z += this.places[i * 3 + 2] / 4;
            }
            VertexConsumer to = isClear(x, y, z) ? waiting.get(this.type, this.adds) : game().getBuffer(this.type);
            for (int i = 0; i < 4; i++) {
                to.addVertex(this.places[i * 3], this.places[i * 3 + 1], this.places[i * 3 + 2]).setColor(this.colors[i]).setUv(this.uvs[i * 2], this.uvs[i * 2 + 1]).setUv1(this.overlays[i * 2], this.overlays[i * 2 + 1])
                        .setUv2(this.lights[i * 2], this.lights[i * 2 + 1]).setNormal(this.normals[i * 3], this.normals[i * 3 + 1], this.normals[i * 3 + 2]);
            }
        }
    }

    // What is in the way

    /** Seen from the place where the game draws this. */
    private boolean isClear(float x, float y, float z) {
        Vector3f at = this.camera.rotation().transform(RenderSystem.getModelViewMatrix().transformPosition(new Vector3f(x, y, z)));
        if (!at.isFinite()) return false;
        Vec3 eye = this.camera.getPosition(), there = eye.add(at.x, at.y, at.z);
        long block = BlockPos.asLong((int) Math.floor(there.x), (int) Math.floor(there.y), (int) Math.floor(there.z));
        long known = this.clear.get(block);
        if (known >> 1 > this.now) return (known & 1) != 0;
        boolean clear = this.isClear(Minecraft.getInstance().level, eye, there);
        this.clear.put(block, this.now + KEEPS + Math.floorMod(Long.hashCode(block * 31), MORE) << 1 | (clear ? 1 : 0));
        return clear;
    }

    private boolean isClear(@Nullable Level level, Vec3 eye, Vec3 there) {
        if (level == null) return true;
        boolean first = true;
        for (Vec3[] way : SubLevels.ways(level, eye, there)) {
            Vec3 from = way[0], to = way[1];
            // Only the surface of water is in the way. Whoever is in there sees everything else in there.
            boolean under = first && isUnder(level, BlockPos.containing(from), from);
            first = false;
            boolean blocked = BlockGetter.traverseBlocks(from, to, level, (blocks, pos) -> {
                BlockState state = blocks.getBlockState(pos);
                if (state.isAir()) return under ? Boolean.TRUE : null;
                FluidState fluid = state.getFluidState();
                boolean wet = isSeeThrough(fluid) && fluid.getShape(blocks, pos).clip(from, to, pos) != null || under && pos.equals(BlockPos.containing(from));
                if (wet != under) return Boolean.TRUE;
                return this.isGlassy(state) && state.getShape(blocks, pos).clip(from, to, pos) != null ? Boolean.TRUE : null;
            }, blocks -> Boolean.FALSE);
            if (blocked) return false;
        }
        return true;
    }

    private static boolean isUnder(Level level, BlockPos pos, Vec3 at) {
        FluidState fluid = level.getFluidState(pos);
        return isSeeThrough(fluid) && at.y < pos.getY() + fluid.getHeight(level, pos);
    }

    private static boolean isSeeThrough(FluidState fluid) {
        return !fluid.isEmpty() && ItemBlockRenderTypes.getRenderLayer(fluid) == RenderType.translucent();
    }

    private boolean isGlassy(BlockState state) {
        return this.glassy.computeIfAbsent(state, (BlockState one) -> Minecraft.getInstance().getBlockRenderer().getBlockModel(one).getRenderTypes(one, RandomSource.create(42), ModelData.EMPTY).contains(RenderType.translucent()));
    }
}

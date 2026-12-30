package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import io.github.ashrielv.thebrine.compat.SubLevels;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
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
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Light does not show up in the depth of the picture. The game paints water and clouds after everything that moves, so it paints them over all light, even if they are far behind that, as on the open sea.
 * That is why light waits here until they are there. But whatever is behind a surface of water or behind stained glass has to be there before those, or nobody would see it through them. So for each piece, this looks at what is between it and the eye.
 */
public final class Overwater implements MultiBufferSource {
    private static final Overwater INSTANCE = new Overwater();

    /** Everything of one kind that comes one after the other, with the way in which the game has turned it. */
    private record Batch(RenderType type, Matrix4f view, MeshData mesh) {
    }

    private final ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 18), order = new ByteBufferBuilder(1 << 16);
    private final List<Batch> waiting = new ArrayList<>();
    private final Map<RenderType, Sieve> sieves = new HashMap<>();
    @Nullable
    private BufferBuilder builder;
    @Nullable
    private RenderType type;
    private Matrix4f view = new Matrix4f();
    /** Whether there is going to be a later in this picture. */
    private boolean open;

    @Nullable
    private Camera camera;
    /** Whether there is nothing in the way to each of the blocks that somebody has asked for in this tick. */
    private final Long2BooleanOpenHashMap clear = new Long2BooleanOpenHashMap();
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
        this.finish();
        // The last picture has never been completed.
        this.waiting.forEach(batch -> batch.mesh.close());
        this.waiting.clear();
        this.sieves.values().forEach(sieve -> sieve.corner = 0);
        this.camera = camera;
        this.open = Minecraft.getInstance().level != null;
        if (this.open && this.now != Minecraft.getInstance().level.getGameTime()) {
            this.now = Minecraft.getInstance().level.getGameTime();
            this.clear.clear();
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

    private VertexConsumer waiting(RenderType type) {
        Matrix4f view = RenderSystem.getModelViewMatrix();
        if (this.builder == null || this.type != type || !this.view.equals(view)) {
            this.finish();
            this.type = type;
            this.view = new Matrix4f(view);
            this.builder = new BufferBuilder(this.bytes, type.mode(), type.format());
        }
        return this.builder;
    }

    private void finish() {
        if (this.builder == null) return;
        MeshData mesh = this.builder.build();
        if (mesh != null) this.waiting.add(new Batch(this.type, this.view, mesh));
        this.builder = null;
    }

    private void paint() {
        this.open = false;
        this.finish();
        if (this.waiting.isEmpty()) return;
        Matrix4fStack view = RenderSystem.getModelViewStack();
        for (Batch batch : this.waiting) {
            view.pushMatrix();
            view.set(batch.view);
            RenderSystem.applyModelViewMatrix();
            if (batch.type.sortOnUpload()) batch.mesh.sortQuads(this.order, RenderSystem.getVertexSorting());
            batch.type.draw(batch.mesh);
            view.popMatrix();
        }
        RenderSystem.applyModelViewMatrix();
        this.waiting.clear();
    }

    /** Collects the four corners of a piece before it decides where that goes. */
    private final class Sieve implements VertexConsumer {
        private static final int COLOR = 1, UV = 2, OVERLAY = 4, LIGHT = 8, NORMAL = 16;

        private final RenderType type;
        /** What makes up a corner of this kind. */
        private final int all;
        private final float[] places = new float[12], uvs = new float[8], normals = new float[12];
        private final int[] colors = new int[4], overlays = new int[8], lights = new int[8];
        private int corner, there;

        Sieve(RenderType type) {
            this.type = type;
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
            VertexConsumer to = isClear(x, y, z) ? waiting(this.type) : game().getBuffer(this.type);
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
        if (this.clear.containsKey(block)) return this.clear.get(block);
        boolean clear = this.isClear(Minecraft.getInstance().level, eye, there);
        this.clear.put(block, clear);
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

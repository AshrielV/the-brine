package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects what is going to be painted later. The game paints anew each time that the kind of picture changes, which takes longer than all the corners in it,
 * and a hall full of prisms changes that all the time. Here, pieces of the same kind end up together, as long as nobody can see in which order they have been painted.
 */
final class Batches {
    /** Everything of one kind, with the way in which the game has turned it. */
    private record Batch(RenderType type, Matrix4f view, MeshData mesh, boolean sorted) {
    }

    private final Map<RenderType, ByteBufferBuilder> bytes = new HashMap<>();
    private final ByteBufferBuilder order = new ByteBufferBuilder(1 << 16);
    private final Map<RenderType, BufferBuilder> open = new LinkedHashMap<>();
    private final List<Batch> waiting = new ArrayList<>();
    private Matrix4f view = new Matrix4f();
    /** Whether what is open now does not care about any order. */
    private boolean mixes;
    @Nullable
    private RenderType last;
    @Nullable
    private BufferBuilder builder;

    /** @param mixes whether it looks the same before and after all others for which this is true as well */
    VertexConsumer get(RenderType type, boolean mixes) {
        Matrix4f view = RenderSystem.getModelViewMatrix();
        boolean same = this.view.equals(view);
        if (same && this.last == type) return this.builder;
        if (!same || !mixes || !this.mixes) this.finish();
        if (!same) this.view = new Matrix4f(view);
        this.mixes = mixes;
        this.last = type;
        this.builder = this.open.computeIfAbsent(type, one -> new BufferBuilder(this.bytes.computeIfAbsent(one, any -> new ByteBufferBuilder(1 << 15)), one.mode(), one.format()));
        return this.builder;
    }

    private void finish() {
        this.open.forEach((type, builder) -> {
            MeshData mesh = builder.build();
            // Where order means nothing, nobody has to sort anything.
            if (mesh != null) this.waiting.add(new Batch(type, this.view, mesh, type.sortOnUpload() && !this.mixes));
        });
        this.open.clear();
        this.last = null;
        this.builder = null;
    }

    /** A picture that has never been completed. */
    void forget() {
        this.finish();
        this.waiting.forEach(batch -> batch.mesh.close());
        this.waiting.clear();
    }

    void paint() {
        this.finish();
        if (this.waiting.isEmpty()) return;
        Matrix4fStack view = RenderSystem.getModelViewStack();
        for (Batch batch : this.waiting) {
            view.pushMatrix();
            view.set(batch.view);
            RenderSystem.applyModelViewMatrix();
            if (batch.sorted) batch.mesh.sortQuads(this.order, RenderSystem.getVertexSorting());
            batch.type.draw(batch.mesh);
            view.popMatrix();
        }
        RenderSystem.applyModelViewMatrix();
        this.waiting.clear();
    }
}

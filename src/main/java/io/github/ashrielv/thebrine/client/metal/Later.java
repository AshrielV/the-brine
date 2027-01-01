package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Light does not show up in the depth of the picture, so whatever the game paints after it covers it, even from behind. This is where light waits until all of that is there. For water and clouds there is also {@link Overwater}. */
final class Later {
    /** Somebody who waits, with the way in which the game has turned everything when it got to them. */
    private record Waiting(PoseStack poseStack, Matrix4f view, BiConsumer<PoseStack, MultiBufferSource> painter) {
    }

    private final List<Waiting> waiting = new ArrayList<>(), last = new ArrayList<>();
    /** What is solid can be painted in any order, and it is there before the light. */
    private final Batches solid = new Batches();
    /** Whether there is going to be a later in this picture. */
    private boolean open;

    void open(boolean open) {
        this.open = open;
        this.waiting.clear();
        this.last.clear();
        this.solid.forget();
    }

    boolean isOpen() {
        return this.open;
    }

    /** Where to draw something solid, all of it at once with the others of its kind. */
    MultiBufferSource solid(MultiBufferSource buffers) {
        return this.open && buffers == Minecraft.getInstance().renderBuffers().bufferSource() ? type -> this.solid.get(type, true) : buffers;
    }

    /** Paints it right away if nobody would do it later, such as in a menu. */
    void add(PoseStack poseStack, MultiBufferSource buffers, BiConsumer<PoseStack, MultiBufferSource> painter) {
        this.add(this.waiting, poseStack, buffers, painter);
    }

    /** The same for what covers the light behind it, after all of that. */
    void addLast(PoseStack poseStack, MultiBufferSource buffers, BiConsumer<PoseStack, MultiBufferSource> painter) {
        this.add(this.last, poseStack, buffers, painter);
    }

    private void add(List<Waiting> waiting, PoseStack poseStack, MultiBufferSource buffers, BiConsumer<PoseStack, MultiBufferSource> painter) {
        if (!this.open) {
            painter.accept(poseStack, buffers);
            return;
        }
        PoseStack copy = new PoseStack();
        copy.last().pose().set(poseStack.last().pose());
        copy.last().normal().set(poseStack.last().normal());
        waiting.add(new Waiting(copy, new Matrix4f(RenderSystem.getModelViewMatrix()), painter));
    }

    void paint() {
        this.open = false;
        this.solid.paint();
        this.waiting.addAll(this.last);
        this.last.clear();
        if (this.waiting.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Matrix4fStack view = RenderSystem.getModelViewStack();
        // What is still in there belongs to somebody else.
        buffers.endBatch();
        for (Waiting one : this.waiting) {
            view.pushMatrix();
            view.set(one.view);
            RenderSystem.applyModelViewMatrix();
            one.painter.accept(one.poseStack, Overwater.of(buffers));
            buffers.endBatch();
            view.popMatrix();
        }
        RenderSystem.applyModelViewMatrix();
        this.waiting.clear();
    }
}

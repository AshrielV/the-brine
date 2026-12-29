package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.Bastion;
import io.github.ashrielv.thebrine.metal.Cube;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws the field of force around a pylon: large panes of light on a grid of pixels, with edges that warble. Where it is joined with others there is one hull around all of them. */
public final class FieldPanes {
    /** Pixels in a cell, and in the hull between two bands of light. */
    private static final int CELL = 16, BANDS = 44;
    /** Ticks until a wall is where it belongs, and in which it fades away or its shards fly. */
    private static final float SPRING = 8, FADE = 10, FLY = 11;
    /** Two walls in the same place as the side of a block would flicker. */
    private static final float INSET = 0.02F;
    private static final Map<Bastion, FieldPanes> KNOWN = new WeakHashMap<>();

    /** A part of a wall, in pixels. */
    private record Patch(int left, int bottom, int right, int top) {
    }

    /** An edge of the hull. What belongs to it is on that side of it: 1 is up or right. */
    private record Line(boolean upright, int at, int from, int to, int inwards) {
    }

    private record Face(List<Patch> patches, List<Line> lines) {
        static Face whole(int size) {
            return new Face(List.of(new Patch(0, 0, size, size)), List.of(new Line(false, 0, 0, size, 1), new Line(false, size, 0, size, -1), new Line(true, 0, 0, size, 1), new Line(true, size, 0, size, -1)));
        }
    }

    /** Those that wait for the rest of the world, with the way in which the game has turned everything when it got to them. */
    private record Waiting(Bastion bastion, float age, float partialTick, PoseStack poseStack, Matrix4f view) {
    }

    private static final List<Waiting> WAITING = new ArrayList<>();
    /** Whether the game is in the middle of drawing the world. */
    private static boolean open;

    private int layout = -1;
    private final Face[] faces = new Face[6];

    private FieldPanes() {
    }

    /**
     * Water and clouds would paint over whatever is in front of them, so the panes come after those. Only for somebody who is in the water themselves it is
     * the other way around.
     */
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            open = event.getCamera().getFluidInCamera() == FogType.NONE;
            WAITING.clear();
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        open = false;
        if (WAITING.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Matrix4fStack view = RenderSystem.getModelViewStack();
        for (Waiting one : WAITING) {
            view.pushMatrix();
            view.set(one.view);
            RenderSystem.applyModelViewMatrix();
            paint(one.bastion, one.age, one.partialTick, one.poseStack, buffers);
            buffers.endBatch();
            view.popMatrix();
        }
        RenderSystem.applyModelViewMatrix();
        WAITING.clear();
    }

    /** The origin is the corner of the block, and nothing is turned. */
    static void draw(Bastion bastion, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!open) {
            paint(bastion, age, partialTick, poseStack, buffers);
            return;
        }
        PoseStack copy = new PoseStack();
        copy.last().pose().set(poseStack.last().pose());
        copy.last().normal().set(poseStack.last().normal());
        WAITING.add(new Waiting(bastion, age, partialTick, copy, new Matrix4f(RenderSystem.getModelViewMatrix())));
    }

    private static void paint(Bastion bastion, float age, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        FieldPanes panes = null;
        VertexConsumer buffer = null;
        float half = bastion.half(partialTick) - INSET;
        for (Direction side : Direction.values()) {
            boolean stands = bastion.stands(side);
            float ended = bastion.ended(side, partialTick);
            if (!stands && ended >= (bastion.isBroken(side) ? Bastion.LEFTOVER : FADE)) continue;
            if (panes == null) {
                panes = KNOWN.computeIfAbsent(bastion, one -> new FieldPanes());
                if (panes.layout != bastion.layout()) panes.arrange(bastion);
                buffer = Light.solid(buffers);
                poseStack.pushPose();
                poseStack.translate(0.5F, 0.5F, 0.5F);
            }
            // While it is not full it is a cube without any gaps, of any size.
            Face face = bastion.isFull() && bastion.joined() > 1 ? panes.faces[side.ordinal()] : Face.whole(Math.max(CELL, Math.round(half * 2 * CELL)));
            float since = bastion.age(side, partialTick), grown = stands ? Ease.over(since, 0, SPRING) : 1;
            Pane pane = new Pane(buffer, poseStack.last(), side, half, Math.max(grown, 0.02F), bastion.isFull() && bastion.joined() > 1 ? Cube.CELLS * CELL : Math.max(CELL, Math.round(half * 2 * CELL)), face);
            if (stands || !bastion.isBroken(side)) pane.draw(bastion, age, partialTick, stands ? Math.max(bastion.flash(side, partialTick), 1 - Ease.part(since, 0, SPRING * 1.6F)) : 0, stands ? bastion.damage(side) : 0, stands ? 1 : 1 - ended / FADE);
            else pane.shatter(ended, bastion.spot(side));
        }
        if (panes != null) poseStack.popPose();
    }

    /** Finds out what is left of its walls, if it is joined with others. */
    private void arrange(Bastion bastion) {
        this.layout = bastion.layout();
        if (bastion.joined() == 1) return;
        Cube cube = bastion.cube();
        for (Direction side : Direction.values()) {
            List<Patch> patches = new ArrayList<>();
            boolean[] done = new boolean[Cube.CELLS * Cube.CELLS];
            for (int y = 0; y < Cube.CELLS; y++) for (int x = 0; x < Cube.CELLS; x++) {
                if (done[y * Cube.CELLS + x] || !cube.isThere(side, x, y)) continue;
                int right = x, top = y;
                while (right < Cube.CELLS && !done[y * Cube.CELLS + right] && cube.isThere(side, right, y)) right++;
                while (top < Cube.CELLS && isRow(cube, side, done, x, right, top)) top++;
                for (int j = y; j < top; j++) for (int i = x; i < right; i++) done[j * Cube.CELLS + i] = true;
                patches.add(new Patch(x * CELL, y * CELL, right * CELL, top * CELL));
            }
            List<Line> lines = new ArrayList<>();
            for (int at = 0; at <= Cube.CELLS; at++) for (boolean upright : new boolean[]{false, true}) {
                int from = 0, before = 0;
                for (int i = 0; i <= Cube.CELLS; i++) {
                    int now = i == Cube.CELLS ? 0 : edge(cube, side, upright, at, i);
                    if (now == before) continue;
                    if (before != 0) lines.add(new Line(upright, at * CELL, from * CELL, i * CELL, before));
                    from = i;
                    before = now;
                }
            }
            this.faces[side.ordinal()] = new Face(patches, lines);
        }
    }

    private static boolean isRow(Cube cube, Direction side, boolean[] done, int from, int to, int y) {
        for (int x = from; x < to; x++) if (done[y * Cube.CELLS + x] || !cube.isThere(side, x, y)) return false;
        return true;
    }

    /** On which side of this edge there is a wall, or 0 if there is one on both of them or on none. It may also belong to another cube. */
    private static int edge(Cube cube, Direction side, boolean upright, int at, int i) {
        int x = upright ? at : i, y = upright ? i : at, beforeX = upright ? at - 1 : i, beforeY = upright ? i : at - 1;
        boolean here = cube.isThere(side, x, y), before = cube.isThere(side, beforeX, beforeY);
        if (here == before || cube.isSurface(side, here ? beforeX : x, here ? beforeY : y)) return 0;
        return here ? 1 : -1;
    }

    /** One of its sides. */
    private static final class Pane {
        private final VertexConsumer buffer;
        private final PoseStack.Pose pose;
        private final Vector3f right, up, out, corner;
        private final Direction side;
        private final Face face;
        private final float pixel, half;
        private final int size, seed;
        private final int flame = Light.mix(Metal.CONSTANTAN.flame, Metal.CONSTANTAN.flame, 0), core = Light.mix(Metal.CONSTANTAN.core, Metal.CONSTANTAN.core, 0);

        /**
         * @param grown how much of the way from the middle it has made
         * @param size  how many pixels it has in a row
         */
        Pane(VertexConsumer buffer, PoseStack.Pose pose, Direction side, float half, float grown, int size, Face face) {
            this.buffer = buffer;
            this.pose = pose;
            this.side = side;
            this.face = face;
            this.size = size;
            this.half = half;
            this.seed = side.ordinal() * 7;
            this.right = Direction.fromAxisAndDirection(Cube.across(side), Direction.AxisDirection.POSITIVE).step();
            this.up = Direction.fromAxisAndDirection(Cube.along(side), Direction.AxisDirection.POSITIVE).step();
            this.out = side.step();
            float wide = half * grown;
            this.pixel = wide * 2 / size;
            this.corner = new Vector3f(this.out).sub(this.right).sub(this.up).mul(wide);
        }

        private void vertex(float x, float y, Vector3f off, int color) {
            x *= this.pixel;
            y *= this.pixel;
            this.buffer.addVertex(this.pose, this.corner.x + off.x + this.right.x * x + this.up.x * y, this.corner.y + off.y + this.right.y * x + this.up.y * y, this.corner.z + off.z + this.right.z * x + this.up.z * y).setColor(color);
        }

        private static final Vector3f HERE = new Vector3f();

        private void rect(float left, float bottom, float right, float top, int color) {
            this.rect(left, bottom, right, top, HERE, color);
        }

        private void rect(float left, float bottom, float right, float top, Vector3f off, int color) {
            if (right <= left || top <= bottom || color >>> 24 == 0) return;
            this.vertex(left, bottom, off, color);
            this.vertex(right, bottom, off, color);
            this.vertex(right, top, off, color);
            this.vertex(left, top, off, color);
        }

        /** Only where there is some of it. */
        private void clipped(float left, float bottom, float right, float top, int color) {
            for (Patch patch : this.face.patches) this.rect(Math.max(left, patch.left), Math.max(bottom, patch.bottom), Math.min(right, patch.right), Math.min(top, patch.top), color);
        }

        private static float dice(int number) {
            return Mth.frac(Mth.sin(number * 12.9898F) * 43758.547F);
        }

        void draw(Bastion bastion, float age, float partialTick, float flash, float damage, float presence) {
            int fill = Light.fadeAlpha(Light.mix(this.flame, this.core, flash * 0.5F), (0.07F + flash * 0.22F) * presence);
            int bright = Light.fadeAlpha(this.core, (0.11F + flash * 0.1F) * presence), pale = Light.fadeAlpha(this.core, 0.055F * presence);
            for (Patch patch : this.face.patches) {
                this.rect(patch.left, patch.bottom, patch.right, patch.top, fill);
                // Bands of light run up through all of them.
                int start = Mth.floor(age * 0.7F) + this.seed * 5;
                for (int y = patch.bottom + Mth.positiveModulo(start - patch.bottom, BANDS) - BANDS; y < patch.top; y += BANDS) {
                    this.rect(patch.left, Math.max(y, patch.bottom), patch.right, Math.min(y + 2, patch.top), bright);
                    this.rect(patch.left, Math.max(y + 2, patch.bottom), patch.right, Math.min(y + 5, patch.top), pale);
                    this.rect(patch.left, Math.max(y + 9, patch.bottom), patch.right, Math.min(y + 10, patch.top), pale);
                }
            }
            this.glimmer(age, damage, presence);
            for (Bastion.Ripple ripple : bastion.ripples(this.side)) this.ripple(ripple.at, ripple.age(partialTick) / Bastion.RIPPLE, presence);
            float strength = 1.3F + damage * 1.8F + flash * 2.2F;
            int edge = Light.fadeAlpha(Light.mix(this.flame, this.core, 0.45F + flash * 0.55F), 0.9F * presence), inner = Light.fadeAlpha(this.flame, (0.3F + flash * 0.4F) * presence);
            int number = this.seed;
            for (Line line : this.face.lines) this.line(line, ++number, age, strength, edge, inner);
        }

        /** Single squares light up here and there, more and more of them the closer it is to its end. */
        private void glimmer(float age, float damage, float presence) {
            float bar = 0.985F - damage * 0.55F;
            for (Patch patch : this.face.patches) {
                for (int y = patch.bottom; y + CELL <= patch.top; y += CELL) for (int x = patch.left; x + CELL <= patch.right; x += CELL) {
                    float dice = dice(y / CELL * 31 + x / CELL + this.seed * 57), light = Mth.sin(age * (0.05F + 0.09F * Mth.frac(dice * 7.3F) + damage * 0.1F) + dice * Mth.TWO_PI);
                    if (light <= bar) continue;
                    float share = (light - bar) / (1 - bar);
                    this.rect(x + 1, y + 1, x + CELL - 1, y + CELL - 1, Light.fadeAlpha(this.core, (0.05F + 0.13F * share + damage * 0.06F) * presence));
                }
            }
        }

        /** Square rings run outwards from where something has hit it. */
        private void ripple(Vec3 at, float share, float presence) {
            if (share >= 1) return;
            float x = Math.round((at.get(Cube.across(this.side)) + this.half) * CELL), y = Math.round((at.get(Cube.along(this.side)) + this.half) * CELL);
            float hot = Math.round(7 * (1 - share));
            this.clipped(x - hot, y - hot, x + hot, y + hot, Light.fadeAlpha(this.core, (1 - share) * 0.8F * presence));
            for (int ring = 0; ring < 3; ring++) {
                float t = (share - ring * 0.14F) / (1 - ring * 0.14F);
                if (t <= 0) continue;
                float far = Math.round(4 + Ease.out(t, 0, 1.2F) * (52 - ring * 14)), wide = Math.max(1, Math.round((3 - ring) * (1 - t * 0.6F)));
                int color = Light.fadeAlpha(Light.mix(this.core, this.flame, t), (1 - t) * (0.75F - ring * 0.18F) * presence);
                this.clipped(x - far, y - far, x + far, y - far + wide, color);
                this.clipped(x - far, y + far - wide, x + far, y + far, color);
                this.clipped(x - far, y - far + wide, x - far + wide, y + far - wide, color);
                this.clipped(x + far - wide, y - far + wide, x + far, y + far - wide, color);
            }
        }

        /** An edge is held at both ends and swings in between. */
        private void line(Line line, int number, float age, float strength, int edge, int inner) {
            int length = line.to - line.from, start = 0, before = 0;
            for (int i = 0; i <= length; i++) {
                int off = before;
                if (i < length) {
                    float phase = number * 1.7F, swing = Mth.sin(i * 0.31F + age * 0.45F + phase) * 0.6F + Mth.sin(i * 0.17F - age * 0.31F + phase * 2) * 0.6F;
                    off = Math.round(swing * strength * Math.min(1, Mth.sin((i + 0.5F) / length * Mth.PI) * 4));
                }
                if (i > 0 && (i == length || off != before)) {
                    this.stroke(line, start, i, before, 0, 2, edge);
                    this.stroke(line, start, i, before, 2, 3, inner);
                    start = i;
                }
                before = off;
            }
        }

        private void stroke(Line line, int from, int to, int off, int near, int far, int color) {
            float one = line.at + off + near * line.inwards, two = line.at + off + far * line.inwards, low = Math.min(one, two), high = Math.max(one, two);
            if (line.upright) this.rect(low, line.from + from, high, line.from + to, color);
            else this.rect(line.from + from, low, line.from + to, high, color);
        }

        /** It bursts into squares, first where it was hit. They fly apart, fall, and get smaller. */
        void shatter(float ended, Vec3 spot) {
            float hitX = (float) (spot.get(Cube.across(this.side)) + this.half) * CELL, hitY = (float) (spot.get(Cube.along(this.side)) + this.half) * CELL;
            int number = this.seed * 400;
            for (Patch patch : this.face.patches) for (int y = patch.bottom; y < patch.top; y += CELL) for (int x = patch.left; x < patch.right; x += CELL) {
                float middleX = x + CELL / 2F, middleY = y + CELL / 2F, awayX = middleX - hitX, awayY = middleY - hitY, far = Mth.sqrt(awayX * awayX + awayY * awayY);
                float one = dice(++number), two = Mth.frac(one * 7.3F), three = Mth.frac(one * 3.1F), t = (ended - far / this.size * 7) / FLY;
                if (t <= 0) {
                    this.rect(x, y, Math.min(x + CELL, patch.right), Math.min(y + CELL, patch.top), Light.fadeAlpha(Light.mix(this.flame, this.core, one), 0.3F));
                    continue;
                }
                float left = 1 - t * (0.75F + one * 0.6F);
                if (left <= 0) continue;
                float fly = Ease.out(t, 0, 1.3F), away = (two - 0.35F) * 1.6F * fly;
                Vector3f off = new Vector3f(this.out).mul(away).add(0, -t * t * (0.8F + three), 0);
                middleX += (awayX / Math.max(far, 1) * 9 + (one - 0.5F) * 10) * fly;
                middleY += (awayY / Math.max(far, 1) * 9 + (three - 0.5F) * 10) * fly;
                float wide = Math.max(1, Math.round(CELL * left * (0.35F + three * 0.6F))) / 2F, high = Math.max(1, Math.round(CELL * left * (0.35F + two * 0.6F))) / 2F;
                this.rect(middleX - wide, middleY - high, middleX + wide, middleY + high, off, Light.fadeAlpha(Light.mix(this.flame, this.core, one), 0.75F * left));
            }
        }
    }
}

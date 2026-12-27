package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.ForceField;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Draws walls of force: thin panes of light with edges that warble, all of it on a grid of pixels. */
public class ForceFieldRenderer extends EntityRenderer<ForceField> {
    private static final ResourceLocation NONE = TheBrine.id("textures/particle/glow.png");
    /** Ticks until it is as large as it gets. */
    private static final float SPRING = 5;
    private static final int SHARDS = 5;
    private static final int BLUE = 0x4F6BFF, BLUE_CORE = 0xCFDBFF;

    public ForceFieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** A shield is around the one inside of it, wherever that is drawn. */
    @Override
    public Vec3 getRenderOffset(ForceField field, float partialTick) {
        return field.middle(partialTick).subtract(field.getPosition(partialTick));
    }

    @Override
    public void render(ForceField field, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = field.tickCount + partialTick, ended = field.ended(partialTick) / ForceField.LEFTOVER, grown = Ease.over(age, 0, SPRING);
        if (ended >= 1) return;
        Vector3f half = field.half(partialTick);
        float flash = Math.max(field.flash(partialTick), 1 - Ease.part(age, 0, SPRING * 1.6F)), damage = field.damage();
        boolean broken = field.state() == ForceField.State.BROKEN;
        VertexConsumer buffer = Light.solid(buffers);
        poseStack.pushPose();
        poseStack.mulPose(field.turn(partialTick));
        PoseStack.Pose pose = poseStack.last();
        // Whatever a nickel one has had its hands on looks like that afterwards.
        float blue = field.blue(partialTick);
        int color = Light.mix(Metal.CONSTANTAN.flame, BLUE, blue), core = Light.mix(Metal.CONSTANTAN.core, BLUE_CORE, blue);
        for (Direction side : Direction.values()) {
            if (!field.isBubble() && side != field.side()) continue;
            Pane pane = new Pane(buffer, pose, side, half, field.isBubble() ? half(half, side.getAxis()) * grown : 0, grown, field.getId() * 31 + side.ordinal() * 7, color, core);
            if (broken) pane.shatter(ended);
            else pane.draw(age, flash, damage, 1 - ended, field.isBubble());
        }
        poseStack.popPose();
        super.render(field, yaw, partialTick, poseStack, buffers, light);
    }

    private static float half(Vector3f half, Direction.Axis axis) {
        return axis == Direction.Axis.X ? half.x : axis == Direction.Axis.Y ? half.y : half.z;
    }

    @Override
    public ResourceLocation getTextureLocation(ForceField field) {
        return NONE;
    }

    /** One of its sides. Across it there are {@code width} times {@code height} pixels. */
    private static final class Pane {
        private final VertexConsumer buffer;
        private final PoseStack.Pose pose;
        private final Vector3f right, up, out, corner;
        private final int width, height, seed, color, core;
        private final float pixelX, pixelY;

        /** @param away how far it is from the middle of the whole thing */
        Pane(VertexConsumer buffer, PoseStack.Pose pose, Direction side, Vector3f half, float away, float size, int seed, int color, int core) {
            this.buffer = buffer;
            this.pose = pose;
            this.seed = seed;
            this.color = color;
            this.core = core;
            Direction.Axis axis = side.getAxis();
            this.right = axis == Direction.Axis.X ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0);
            this.up = axis == Direction.Axis.Y ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0);
            this.out = side.step();
            float halfX = (axis == Direction.Axis.X ? half.z : half.x) * size, halfY = (axis == Direction.Axis.Y ? half.z : half.y) * size;
            this.width = Math.max(4, Math.round(halfX * 2 / Light.PIXEL));
            this.height = Math.max(4, Math.round(halfY * 2 / Light.PIXEL));
            this.pixelX = halfX * 2 / this.width;
            this.pixelY = halfY * 2 / this.height;
            this.corner = new Vector3f(this.out).mul(away).sub(new Vector3f(this.right).mul(halfX)).sub(new Vector3f(this.up).mul(halfY));
        }

        private void vertex(float x, float y, int color) {
            x *= this.pixelX;
            y *= this.pixelY;
            this.buffer.addVertex(this.pose, this.corner.x + this.right.x * x + this.up.x * y, this.corner.y + this.right.y * x + this.up.y * y, this.corner.z + this.right.z * x + this.up.z * y).setColor(color);
        }

        private void rect(float x0, float y0, float x1, float y1, int color) {
            if (x1 <= x0 || y1 <= y0) return;
            this.vertex(x0, y0, color);
            this.vertex(x1, y0, color);
            this.vertex(x1, y1, color);
            this.vertex(x0, y1, color);
        }

        /** How many pixels an edge is off at this point. It is held at the corners and swings in between. */
        private int warble(int edge, int at, int length, float age, float strength) {
            float share = (at + 0.5F) / length, phase = this.seed + edge * 1.7F, swing = Mth.sin(at * 0.42F + age * 0.45F + phase) * 0.6F + Mth.sin(at * 0.23F - age * 0.31F + phase * 2) * 0.6F;
            return Math.round(swing * strength * Math.min(1, Mth.sin(share * Mth.PI) * 1.8F));
        }

        void draw(float age, float flash, float damage, float presence, boolean faint) {
            float strength = Math.min((faint ? 0.8F : 1.4F) + damage * (faint ? 0.9F : 1.3F) + flash * 1.6F, Math.min(this.width, this.height) / 6F);
            int color = this.color, core = this.core, width = this.width, height = this.height, margin = Mth.ceil(strength * 1.2F);
            float fill = (faint ? 0.1F : 0.2F) + flash * 0.4F;
            int edge = Light.fadeAlpha(Light.mix(color, core, 0.45F + flash * 0.55F), presence * (faint ? 0.75F : 0.95F)), inner = Light.fadeAlpha(color, presence * (0.3F + flash * 0.4F));
            int[] left = new int[height], right = new int[height], bottom = new int[width], top = new int[width];
            for (int y = 0; y < height; y++) {
                left[y] = this.warble(0, y, height, age, strength);
                right[y] = width + this.warble(1, y, height, age, strength);
            }
            for (int x = 0; x < width; x++) {
                bottom[x] = this.warble(2, x, width, age, strength);
                top[x] = height + this.warble(3, x, width, age, strength);
            }
            // Bands of light run up through the pane.
            for (int y = margin; y < height - margin; y++) this.rect(left[y], y, right[y], y + 1, this.shade(color, core, fill, y, age, presence));
            int low = this.shade(color, core, fill, 0, age, presence), high = this.shade(color, core, fill, height - margin, age, presence);
            for (int x = 0; x < width; x++) {
                this.rect(x, bottom[x], x + 1, margin, low);
                this.rect(x, height - margin, x + 1, top[x], high);
            }
            for (int y = 0; y < height; y++) {
                int before = Math.max(y - 1, 0);
                // Where it jumps to the side the line stays closed.
                this.rect(Math.min(left[y], left[before] + (left[before] < left[y] ? 1 : 0)), y, Math.max(left[y], left[before] - 1) + 1, y + 1, edge);
                this.rect(Math.min(right[y], right[before] + (right[before] < right[y] ? 1 : 0)) - 1, y, Math.max(right[y], right[before] - 1), y + 1, edge);
                this.rect(left[y] + 1, y, left[y] + 2, y + 1, inner);
                this.rect(right[y] - 2, y, right[y] - 1, y + 1, inner);
            }
            for (int x = 1; x < width - 1; x++) {
                int before = x - 1;
                this.rect(x, Math.min(bottom[x], bottom[before] + (bottom[before] < bottom[x] ? 1 : 0)), x + 1, Math.max(bottom[x], bottom[before] - 1) + 1, edge);
                this.rect(x, Math.min(top[x], top[before] + (top[before] < top[x] ? 1 : 0)) - 1, x + 1, Math.max(top[x], top[before] - 1), edge);
                this.rect(x, bottom[x] + 1, x + 1, bottom[x] + 2, inner);
                this.rect(x, top[x] - 2, x + 1, top[x] - 1, inner);
            }
        }

        private int shade(int color, int core, float fill, int y, float age, float presence) {
            int band = Mth.positiveModulo(y - (int) (age * 0.9F) + this.seed, 22);
            float light = band < 2 ? 0.13F : band < 4 ? 0.07F : band == 7 ? 0.05F : 0;
            return Light.fadeAlpha(Light.mix(color, core, light * 3), (fill + light) * presence);
        }

        /** It bursts into squares that fly apart, fall and get smaller. */
        void shatter(float share) {
            int across = Math.max(1, this.width / SHARDS), high = Math.max(1, this.height / SHARDS);
            float sizeX = this.width / (float) across, sizeY = this.height / (float) high;
            Vector3f from = new Vector3f(this.corner);
            for (int i = 0; i < across * high; i++) {
                float dice = Mth.sin((i + 1) * 12.9898F + this.seed) * 43758.547F, one = Mth.frac(dice), two = Mth.frac(dice * 7.3F), three = Mth.frac(dice * 3.1F);
                float x = (i % across + 0.5F) * sizeX, y = (i / across + 0.5F) * sizeY, fly = Ease.out(share, 0, 1.3F), left = 1 - share * (0.7F + one * 0.6F);
                if (left <= 0) continue;
                float away = (two - 0.3F) * 1.1F * fly;
                this.corner.set(from).add(this.out.x * away, this.out.y * away - share * share * (0.5F + three * 0.6F), this.out.z * away);
                x += (x / this.width - 0.5F) * 14 * fly + (one - 0.5F) * 5 * fly;
                y += (y / this.height - 0.5F) * 14 * fly;
                float halfX = Math.max(1, Math.round(sizeX * left * (0.35F + three * 0.65F))) / 2F, halfY = Math.max(1, Math.round(sizeY * left * (0.35F + three * 0.65F))) / 2F;
                this.rect(x - halfX, y - halfY, x + halfX, y + halfY, Light.fadeAlpha(Light.mix(this.color, this.core, one), 0.75F * left));
            }
            this.corner.set(from);
        }
    }
}

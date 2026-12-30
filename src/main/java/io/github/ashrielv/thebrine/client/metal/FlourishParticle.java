package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.Flourish;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws a {@link Flourish}. */
public class FlourishParticle extends Particle {
    /** How many cubes there are from the middle of the white ball to its edge. */
    private static final int CELLS = 9;
    /** Ticks until that ball is as large as it gets, and for which the beam stays. */
    private static final float GROWN = 4, BEAM = 13;
    private final Flourish flourish;
    private final Vec3 way;
    private final long seed;
    private final AABB bounds;

    private FlourishParticle(ClientLevel level, double x, double y, double z, Flourish flourish) {
        super(level, x, y, z);
        this.flourish = flourish;
        this.way = new Vec3(flourish.way());
        this.seed = this.random.nextLong() >> 8;
        this.lifetime = flourish.ticks();
        this.bounds = new AABB(x, y, z, x + this.way.x, y + this.way.y, z + this.way.z).inflate(flourish.size() + 1);
        this.hasPhysics = false;
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) this.remove();
    }

    @Override
    public void render(VertexConsumer unused, Camera camera, float partialTick) {
        float age = this.age + partialTick;
        if (age >= this.lifetime) return;
        Vec3 from = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        PoseStack poseStack = new PoseStack();
        poseStack.translate(from.x, from.y, from.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        switch (this.flourish.metal()) {
            case ELECTRUM -> this.lightning(poseStack, buffers, age);
            case MITHRIL -> this.trail(poseStack, buffers, age);
            default -> this.shot(poseStack, buffers, age);
        }
        buffers.endBatch();
    }

    // Uranium

    private void shot(PoseStack poseStack, MultiBufferSource buffers, float age) {
        Metal metal = this.flourish.metal();
        float left = 1 - Ease.part(age, 2, BEAM), size = this.flourish.size();
        if (left > 0) Light.beam(poseStack, buffers, Vec3.ZERO, this.way, 0.16F + 0.2F * Math.min(size / 10, 1), metal.flame, metal.core, Ease.smooth(left), age);
        float grown = Ease.out(age, 0, GROWN), gone = Ease.part(age, this.lifetime * 0.4F, this.lifetime);
        if (gone >= 1) return;
        poseStack.pushPose();
        poseStack.translate(this.way.x, this.way.y, this.way.z);
        ball(poseStack, Light.solid(buffers), size * grown * (1 + gone * 0.08F), (1 - gone) * (1 - gone));
        Light.glow(poseStack, buffers, Vec3.ZERO, size * 3.2F * grown, 0xFFFFFF, (1 - gone) * 0.7F);
        poseStack.popPose();
    }

    /** Made of cubes, of which only the sides are there that one can see. */
    private static void ball(PoseStack poseStack, VertexConsumer buffer, float radius, float strength) {
        if (radius < 0.05F || strength <= 0.01F) return;
        PoseStack.Pose pose = poseStack.last();
        float cell = radius / CELLS;
        for (int x = -CELLS; x <= CELLS; x++) for (int y = -CELLS; y <= CELLS; y++) for (int z = -CELLS; z <= CELLS; z++) {
            if (!holds(x, y, z)) continue;
            for (Direction side : Direction.values()) {
                if (holds(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) continue;
                // As bright as the game makes the sides of its blocks, but far less so: it is light, after all.
                int shade = side == Direction.UP ? 255 : side == Direction.DOWN ? 232 : side.getAxis() == Direction.Axis.Z ? 249 : 241;
                int color = Light.fadeAlpha(shade << 16 | shade << 8 | shade, strength);
                Vec3 middle = new Vec3(x + side.getStepX() * 0.5, y + side.getStepY() * 0.5, z + side.getStepZ() * 0.5);
                Vec3 across = side.getAxis() == Direction.Axis.X ? new Vec3(0, 0.5, 0) : new Vec3(0.5, 0, 0), along = side.getAxis() == Direction.Axis.Z ? new Vec3(0, 0.5, 0) : new Vec3(0, 0, 0.5);
                for (int corner = 0; corner < 4; corner++) {
                    Vec3 at = middle.add(across.scale(corner == 1 || corner == 2 ? 1 : -1)).add(along.scale(corner > 1 ? 1 : -1)).scale(cell);
                    buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
                }
            }
        }
    }

    private static boolean holds(int x, int y, int z) {
        return x * x + y * y + z * z < (CELLS - 0.4F) * (CELLS - 0.4F);
    }

    // Electrum

    /** As thick as a mast, with thinner ones around it. It strikes three times. */
    private void lightning(PoseStack poseStack, MultiBufferSource buffers, float age) {
        float end = Ease.part(age, 0, 2), start = Ease.part(age, this.lifetime * 0.55F, this.lifetime), size = this.flourish.size();
        if (start >= 1) return;
        long shape = this.seed + (int) (age / 3);
        float width = 0.16F * size, strength = 1 - start * 0.5F;
        Lightning.draw(poseStack, buffers, Vec3.ZERO, this.way, shape, width, strength, start, end, Vec3.ZERO);
        Vec3 ahead = this.way.normalize(), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        for (int i = 0; i < 4; i++) {
            float around = Mth.HALF_PI * i + age * 0.2F;
            Vec3 off = side.scale(Mth.cos(around) * size * 0.8).add(up.scale(Mth.sin(around) * size * 0.8));
            Lightning.draw(poseStack, buffers, off, this.way.add(off), shape * 31 + i, width * 0.35F, strength, start, end, Vec3.ZERO);
        }
        for (Vec3 at : new Vec3[]{Vec3.ZERO, this.way.scale(end)}) {
            Light.glow(poseStack, buffers, at, size * 5 * (1 - start), Metal.ELECTRUM.flame, 0.9F);
            Light.glow(poseStack, buffers, at, size * 2.5F * (1 - start), Metal.ELECTRUM.core, 0.9F);
        }
    }

    // Mithril

    /** Rows of glowing pixels, as many as there is room for behind it. They break up from where it came from. */
    private void trail(PoseStack poseStack, MultiBufferSource buffers, float age) {
        float length = Light.length(this.way), size = this.flourish.size();
        if (length < 0.1F) return;
        Vec3 ahead = this.way.normalize(), side = Math.abs(ahead.y) > 0.99 ? new Vec3(1, 0, 0) : ahead.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(ahead);
        int strands = Mth.clamp((int) (3 + size * 1.5F), 4, 16);
        for (int strand = 0; strand < strands; strand++) {
            RandomSource random = RandomSource.create(this.seed + strand * 7919L);
            // Spread evenly, like the seeds of a sunflower.
            double around = strand * 2.39996, out = Math.sqrt((strand + 0.5) / strands) * size * 0.4;
            Vec3 off = side.scale(Math.cos(around) * out).add(up.scale(Math.sin(around) * out));
            float thick = Light.PIXEL * (1.5F + random.nextInt(3)), late = random.nextFloat() * 0.25F;
            for (float at = random.nextFloat(); at < length; at += 1) {
                float place = at / length, left = 1 - Ease.part(age / this.lifetime, place * 0.55F + late * 0.6F + random.nextFloat() * 0.12F, place * 0.55F + 0.45F);
                if (left <= 0 || age < place * 1.5F) continue;
                left = Mth.ceil(left * 4) / 4F;
                Vec3 a = off.add(ahead.scale(at)), b = off.add(ahead.scale(Math.min(at + 0.55F + 0.45F * left, length)));
                Light.bar(poseStack, buffers, a, b, thick * left * 2.2F, Metal.MITHRIL.flame, 0.3F * left, true);
                Light.bar(poseStack, buffers, a, b, thick * left, Light.mix(Metal.MITHRIL.flame, Metal.MITHRIL.core, left), Math.min(1, left * 1.3F), false);
            }
        }
        float flash = 1 - Ease.part(age, 0, 9);
        if (flash > 0) for (Vec3 at : new Vec3[]{Vec3.ZERO, this.way}) Light.glow(poseStack, buffers, at, size * 2 * flash, Metal.MITHRIL.core, flash);
    }

    @Override
    public AABB getRenderBoundingBox(float partialTick) {
        return this.bounds;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.CUSTOM;
    }

    public static final class Provider implements ParticleProvider<Flourish> {
        @Override
        public Particle createParticle(Flourish flourish, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new FlourishParticle(level, x, y, z, flourish);
        }
    }
}

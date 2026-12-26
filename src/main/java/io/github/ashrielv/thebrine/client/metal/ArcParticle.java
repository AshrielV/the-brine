package io.github.ashrielv.thebrine.client.metal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ashrielv.thebrine.metal.Arc;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws an {@link Arc}. */
public class ArcParticle extends Particle {
    private final Arc arc;
    private final Vec3 way;
    private final long seed;
    private final AABB bounds;

    private ArcParticle(ClientLevel level, double x, double y, double z, Arc arc) {
        super(level, x, y, z);
        this.arc = arc;
        this.way = new Vec3(arc.way());
        this.seed = this.random.nextLong() >> 8;
        this.lifetime = arc.grow() + arc.stay() + arc.drain();
        this.bounds = new AABB(x, y, z, x + this.way.x, y + this.way.y, z + this.way.z).inflate(1);
        this.hasPhysics = false;
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) this.remove();
    }

    @Override
    public void render(VertexConsumer unused, Camera camera, float partialTick) {
        float age = this.age + partialTick, end = Ease.part(age, 0, this.arc.grow()), start = Ease.part(age, this.arc.grow() + this.arc.stay(), this.lifetime);
        if (start >= 1) return;
        Vec3 from = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        PoseStack poseStack = new PoseStack();
        poseStack.translate(from.x, from.y, from.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        // It strikes twice, like the real ones.
        long shape = this.seed + (age < this.arc.grow() + 1 ? 0 : (int) (age - this.arc.grow()) / 3);
        Lightning.draw(poseStack, buffers, Vec3.ZERO, this.way, shape, Lightning.WIDTH * 1.35F, 1 - start * 0.5F, start, end, Vec3.ZERO);
        Light.glow(poseStack, buffers, this.way.scale(end), 0.9F * (1 - start), Metal.ELECTRUM.flame, 0.9F);
        if (start <= 0) Light.glow(poseStack, buffers, Vec3.ZERO, 0.8F, Metal.ELECTRUM.flame, 0.8F);
        buffers.endBatch();
    }

    @Override
    public AABB getRenderBoundingBox(float partialTick) {
        return this.bounds;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.CUSTOM;
    }

    public static final class Provider implements ParticleProvider<Arc> {
        @Override
        public Particle createParticle(Arc arc, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new ArcParticle(level, x, y, z, arc);
        }
    }
}

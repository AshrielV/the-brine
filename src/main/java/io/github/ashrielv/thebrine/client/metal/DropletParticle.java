package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Droplet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/** A few pixels of a fluid, in its own colors. They fly like those of a broken block. */
public class DropletParticle extends TextureSheetParticle {
    /** How much of the picture it shows, and how much of that there is: a quarter of it is four pixels. */
    private static final float SHARE = 0.25F;
    private final float u, v;
    private final int glow;

    private DropletParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, Liquid.Look look) {
        super(level, x, y, z);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.setSprite(look.sprite());
        int color = look.color();
        // Not all of them get the same light, so that they stand out from each other.
        float shade = 0.82F + this.random.nextFloat() * 0.18F;
        this.setColor((color >> 16 & 255) / 255F * shade, (color >> 8 & 255) / 255F * shade, (color & 255) / 255F * shade);
        this.glow = LightTexture.block(look.light());
        this.u = this.random.nextInt(13) / 16F;
        this.v = this.random.nextInt(13) / 16F;
        this.gravity = 0.9F;
        this.friction = 0.96F;
        this.quadSize = 0.04F + this.random.nextInt(3) * 0.02F;
        this.lifetime = 10 + this.random.nextInt(14);
        this.setSize(0.08F, 0.08F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.TERRAIN_SHEET;
    }

    @Override
    protected float getU0() {
        return this.sprite.getU(this.u);
    }

    @Override
    protected float getU1() {
        return this.sprite.getU(this.u + SHARE);
    }

    @Override
    protected float getV0() {
        return this.sprite.getV(this.v);
    }

    @Override
    protected float getV1() {
        return this.sprite.getV(this.v + SHARE);
    }

    @Override
    protected int getLightColor(float partialTick) {
        int light = super.getLightColor(partialTick);
        return LightTexture.pack(Math.max(LightTexture.block(light), this.glow), LightTexture.sky(light));
    }

    public static final class Provider implements ParticleProvider<Droplet> {
        @Override
        @Nullable
        public Particle createParticle(Droplet droplet, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new DropletParticle(level, x, y, z, xd, yd, zd, Liquid.look(level, BlockPos.containing(x, y, z), droplet.fluid(), false, 0));
        }
    }
}

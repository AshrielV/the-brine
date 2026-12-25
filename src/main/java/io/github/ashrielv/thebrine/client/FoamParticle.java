/*
 * Ported from WaterFoamParticle of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: rearranged.
 */
package io.github.ashrielv.thebrine.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** White spray that takes on the color of the water as it falls. */
class FoamParticle extends TextureSheetParticle {
    private final int water;

    private FoamParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
        super(level, x, y, z, xd, yd, zd);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.setSize(0.35F, 0.35F);
        this.quadSize = 0.3F + this.random.nextFloat() * 0.3F;
        this.lifetime = 4 + this.random.nextInt(5);
        this.gravity = 2.5F;
        this.friction = 0.9F;
        this.water = BiomeColors.getAverageWaterColor(level, BlockPos.containing(x, y, z));
    }

    @Override
    public void tick() {
        if (this.age > this.lifetime / 2) this.setAlpha(1 - (this.age - this.lifetime / 2F) / this.lifetime);
        this.setColor(Mth.lerp(0.25F, this.rCol, (this.water >> 16 & 255) / 255F), Mth.lerp(0.25F, this.gCol, (this.water >> 8 & 255) / 255F),
                Mth.lerp(0.25F, this.bCol, (this.water & 255) / 255F));
        super.tick();
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.quadSize * Mth.clamp((this.age + partialTick) / this.lifetime * 4, 0, 1);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            FoamParticle particle = new FoamParticle(level, x, y, z, xd, yd, zd);
            particle.pickSprite(this.sprites);
            return particle;
        }
    }
}

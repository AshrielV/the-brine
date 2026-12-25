package io.github.ashrielv.thebrine.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Swells up, drifts off and pops. Drawn with the bubbles of Kiwi's Elementals. */
class BubbleParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private BubbleParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = xd * 0.4 + (this.random.nextDouble() - 0.5) * 0.03;
        this.yd = yd * 0.4;
        this.zd = zd * 0.4 + (this.random.nextDouble() - 0.5) * 0.03;
        this.friction = 0.9F;
        this.gravity = -0.02F;
        this.quadSize *= 0.8F + this.random.nextFloat() * 0.6F;
        this.lifetime = 14 + this.random.nextInt(14);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new BubbleParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}

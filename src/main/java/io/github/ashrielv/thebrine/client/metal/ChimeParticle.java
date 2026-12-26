package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Chime;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The clang of a bronze blaze: rings that fly to whoever it is meant for. */
public class ChimeParticle extends TextureSheetParticle {
    private static final int FRAMES = 6;
    private final SpriteSet sprites;
    private final int target;
    private final Vec3 from;
    private Vec3 to;

    private ChimeParticle(ClientLevel level, double x, double y, double z, Chime chime, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.target = chime.target();
        this.from = this.to = new Vec3(x, y, z);
        this.lifetime = Math.max(2, chime.ticks());
        this.hasPhysics = false;
        this.quadSize = 0.42F;
        this.pickFrame();
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        Entity entity = this.level.getEntity(this.target);
        if (entity != null) this.to = entity.getEyePosition();
        if (this.age++ >= this.lifetime || entity == null && this.age > 3) {
            this.remove();
            return;
        }
        float share = (float) this.age / this.lifetime;
        // In a low curve, so that two of them that go the same way do not look like one.
        Vec3 at = this.from.lerp(this.to, share).add(0, Math.sin(Math.PI * share) * 0.7, 0);
        this.setPos(at.x, at.y, at.z);
        this.pickFrame();
        this.level.addParticle(Glint.glow(Metal.BRONZE, 0.7F), this.xo, this.yo, this.zo, 0, 0, 0);
    }

    private void pickFrame() {
        this.setSprite(this.sprites.get(this.age % FRAMES, FRAMES - 1));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<Chime> {
        @Override
        public Particle createParticle(Chime chime, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new ChimeParticle(level, x, y, z, chime, this.sprites);
        }
    }
}

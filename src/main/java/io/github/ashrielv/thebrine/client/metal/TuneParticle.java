package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Tune;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** A note of brass that drifts away and swings from side to side, or flies to whoever it is meant for. */
public class TuneParticle extends TextureSheetParticle {
    private static final float SIZE = 0.2F;
    private final int target;
    private final Vec3 from;
    private final float phase;
    private final Metal trail;
    private Vec3 to;

    private TuneParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, Tune tune, SpriteSet sprites) {
        super(level, x, y, z);
        this.target = tune.target();
        this.from = this.to = new Vec3(x, y, z);
        this.lifetime = this.target >= 0 ? Math.max(2, tune.ticks()) : 18 + this.random.nextInt(10);
        this.hasPhysics = false;
        this.friction = 0.93F;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.quadSize = 0;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.pickSprite(sprites);
        this.trail = tune.copper() ? Metal.COPPER : Metal.BRASS;
        if (tune.copper()) this.setColor(1, 0.68F, 0.6F);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        this.roll = Mth.sin(this.age * 0.45F + this.phase) * 0.28F;
        if (this.target < 0) {
            super.tick();
            return;
        }
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        Entity entity = this.level.getEntity(this.target);
        if (entity != null) this.to = entity.position().add(0, entity.getBbHeight() + 0.45, 0);
        if (this.age++ >= this.lifetime || entity == null && this.age > 3) {
            this.remove();
            return;
        }
        float share = (float) this.age / this.lifetime;
        Vec3 at = this.from.lerp(this.to, share).add(0, Math.sin(Math.PI * share) * 0.9, 0);
        this.setPos(at.x, at.y, at.z);
        this.level.addParticle(Glint.glow(this.trail, 0.5F), this.xo, this.yo, this.zo, 0, 0, 0);
    }

    /** Pops up at once, and shrinks away at the end. */
    @Override
    public float getQuadSize(float partialTick) {
        float t = this.age + partialTick;
        return SIZE * Math.min(Ease.over(t, 0, 4), this.target >= 0 ? 1 : 1 - Ease.smooth(t, this.lifetime - 5, this.lifetime));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<Tune> {
        @Override
        public Particle createParticle(Tune tune, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new TuneParticle(level, x, y, z, xd, yd, zd, tune, this.sprites);
        }
    }
}

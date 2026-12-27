package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

/** Flames and lights in the colors of a metal: hot at first, then the color of the metal, and at last they go out. */
public class GlintParticle extends TextureSheetParticle {
    public enum Kind {
        FLAME, GLOW, BREATH, SPARK, DRIFT
    }

    /** Fire on its way from the mouth to where it dies, apart from the color of the metal, which comes before the soot. */
    private static final int YELLOW = 0xFFC64A, ORANGE = 0xFF8A2A, SOOT = 0x2A2220;
    private final SpriteSet sprites;
    private final Kind kind;
    private final int color, core;
    private final float size;

    private GlintParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, Glint glint, Kind kind, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.sprites = sprites;
        this.kind = kind;
        this.color = glint.color();
        this.core = glint.core();
        this.size = glint.size() * (0.8F + this.random.nextFloat() * 0.4F);
        this.lifetime = switch (kind) {
            case FLAME -> 12 + this.random.nextInt(12);
            case SPARK -> 9 + this.random.nextInt(16);
            case DRIFT -> 18 + this.random.nextInt(22);
            case GLOW -> 8 + this.random.nextInt(8);
            case BREATH -> 9 + this.random.nextInt(5);
        };
        this.friction = kind == Kind.BREATH ? 0.95F : kind == Kind.SPARK ? 0.96F : 0.9F;
        this.hasPhysics = kind == Kind.BREATH || kind == Kind.SPARK;
        if (kind == Kind.SPARK) this.gravity = 0.55F;
        this.setSize(0.1F, 0.1F);
        if (kind == Kind.BREATH) this.roll = this.oRoll = (this.random.nextFloat() - 0.5F) * 1.4F;
        this.paint();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.kind == Kind.SPARK) {
            // It bounces once, if at all.
            if (this.onGround && this.age < 6) {
                this.yd = 0.12;
                this.onGround = false;
            }
        } else if (this.kind == Kind.DRIFT) {
            // The warm air takes it along, never quite straight.
            this.yd = this.yd * 0.9 + 0.0045;
            this.xd += (this.random.nextFloat() - 0.5F) * 0.008F;
            this.zd += (this.random.nextFloat() - 0.5F) * 0.008F;
        } else if (this.kind != Kind.GLOW) this.yd += 0.002;
        if (this.isAlive()) this.paint();
    }

    private void paint() {
        float age = this.age / (float) this.lifetime;
        if (this.kind == Kind.GLOW || this.kind == Kind.SPARK || this.kind == Kind.DRIFT) this.pickSprite(this.sprites);
        else this.setSpriteFromAge(this.sprites);
        int now = this.kind == Kind.BREATH ? this.burn(age) : Light.mix(this.core, this.color, age * 2.2F);
        this.setColor((now >> 16 & 255) / 255F, (now >> 8 & 255) / 255F, (now & 255) / 255F);
        this.alpha = this.kind == Kind.GLOW ? 1 - age * age : this.kind == Kind.BREATH ? 0.92F - Math.max(0, age - 0.55F) * 1.6F : 1;
    }

    private int burn(float age) {
        // Only that of iron looks like any other fire.
        boolean iron = this.color == Metal.IRON.flame;
        int hot = iron ? YELLOW : Light.mix(this.core, this.color, 0.4F), warm = iron ? ORANGE : this.color;
        if (age < 0.2F) return Light.mix(this.core, hot, age * 5);
        if (age < 0.42F) return Light.mix(hot, warm, (age - 0.2F) * 4.5F);
        if (age < 0.7F) return Light.mix(warm, this.color, (age - 0.42F) * 3.6F);
        return Light.mix(this.color, SOOT, (age - 0.7F) * 2.6F);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float age = Math.min((this.age + partialTick) / this.lifetime, 1);
        return this.size * switch (this.kind) {
            case FLAME -> 0.13F * (1 - age * age * 0.5F);
            case DRIFT -> 0.0625F;
            case SPARK -> age < 0.6F ? 0.0625F : 0.045F;
            case GLOW -> 0.2F * (1 - age * 0.7F);
            case BREATH -> 0.1F + 0.62F * (float) Math.pow(age, 0.8);
        };
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<Glint> {
        @Override
        public Particle createParticle(Glint glint, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new GlintParticle(level, x, y, z, xd, yd, zd, glint, this.kind, this.sprites);
        }
    }
}

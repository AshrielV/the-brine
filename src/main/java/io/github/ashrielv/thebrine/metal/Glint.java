package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.FriendlyByteBuf;
import io.github.ashrielv.thebrine.data.CodecParticle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;

/** A particle in two colors: it starts out as hot as {@code core} and fades to {@code color}. */
public record Glint(ParticleType<Glint> type, int color, int core, float size) implements ParticleOptions {
    /** A lick of fire in the color of a metal. */
    public static Glint flame(Metal metal, float size) {
        return new Glint(Content.METAL_FLAME.get(), metal.flame, metal.core, size);
    }

    /** A tiny hot splinter that falls down. */
    public static Glint spark(Metal metal, float size) {
        return new Glint(Content.METAL_SPARK.get(), metal.flame, metal.core, size);
    }

    /** A soft point of light. */
    public static Glint glow(Metal metal, float size) {
        return glow(metal.flame, metal.core, size);
    }

    public static Glint glow(int color, int core, float size) {
        return new Glint(Content.GLOW.get(), color, core, size);
    }

    @Override
    public ParticleType<?> getType() {
        return this.type;
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeInt(this.color).writeInt(this.core).writeFloat(this.size);
    }

    @Override
    public String writeToString() {
        return CodecParticle.write(this);
    }

    public static final class Type extends CodecParticle<Glint> {
        public Type() {
            super(false, type -> RecordCodecBuilder.create(fields -> fields.group(
                Codec.INT.fieldOf("color").forGetter(Glint::color),
                Codec.INT.fieldOf("core").forGetter(Glint::core),
                Codec.FLOAT.optionalFieldOf("size", 1F).forGetter(Glint::size)
        ).apply(fields, (color, core, size) -> new Glint(type, color, core, size))),
                    (type, buffer) -> new Glint(type, buffer.readInt(), buffer.readInt(), buffer.readFloat()));
        }
    }
}

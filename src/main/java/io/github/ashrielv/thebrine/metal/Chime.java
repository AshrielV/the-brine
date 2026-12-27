package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.FriendlyByteBuf;
import io.github.ashrielv.thebrine.data.CodecParticle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;

/**
 * The sound of a bronze blaze on its way to somebody, as a particle.
 *
 * @param target the number of the entity that it flies to
 * @param ticks  how long it takes to get there
 */
public record Chime(int target, int ticks) implements ParticleOptions {
    @Override
    public ParticleType<?> getType() {
        return Content.CHIME.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.target).writeVarInt(this.ticks);
    }

    @Override
    public String writeToString() {
        return CodecParticle.write(this);
    }

    public static final class Type extends CodecParticle<Chime> {
        public Type() {
            super(true, type -> RecordCodecBuilder.create(fields -> fields.group(
                Codec.INT.optionalFieldOf("target", -1).forGetter(Chime::target),
                Codec.INT.optionalFieldOf("ticks", 15).forGetter(Chime::ticks)
        ).apply(fields, Chime::new)),
                    (type, buffer) -> new Chime(buffer.readVarInt(), buffer.readVarInt()));
        }
    }
}

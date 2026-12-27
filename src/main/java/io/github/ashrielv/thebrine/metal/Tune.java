package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.CodecParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

/**
 * A note of the brass ones, as a particle.
 *
 * @param target the number of the entity that it flies to, or -1 if it only drifts away
 * @param ticks  how long it takes to get there
 */
public record Tune(int target, int ticks) implements ParticleOptions {
    /** One that is meant for nobody. */
    public static final Tune FREE = new Tune(-1, 0);

    @Override
    public ParticleType<?> getType() {
        return Content.TUNE.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.target).writeVarInt(this.ticks);
    }

    @Override
    public String writeToString() {
        return CodecParticle.write(this);
    }

    public static final class Type extends CodecParticle<Tune> {
        public Type() {
            super(true, type -> RecordCodecBuilder.create(fields -> fields.group(
                Codec.INT.optionalFieldOf("target", -1).forGetter(Tune::target),
                Codec.INT.optionalFieldOf("ticks", 0).forGetter(Tune::ticks)
        ).apply(fields, Tune::new)),
                    (type, buffer) -> new Tune(buffer.readVarInt(), buffer.readVarInt()));
        }
    }
}

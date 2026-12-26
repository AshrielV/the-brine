package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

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

    public static final class Type extends ParticleType<Chime> {
        private final MapCodec<Chime> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                Codec.INT.optionalFieldOf("target", -1).forGetter(Chime::target),
                Codec.INT.optionalFieldOf("ticks", 15).forGetter(Chime::ticks)
        ).apply(fields, Chime::new));
        private final StreamCodec<RegistryFriendlyByteBuf, Chime> streamCodec = StreamCodec.composite(ByteBufCodecs.VAR_INT, Chime::target, ByteBufCodecs.VAR_INT, Chime::ticks, Chime::new);

        public Type() {
            super(true);
        }

        @Override
        public MapCodec<Chime> codec() {
            return this.codec;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, Chime> streamCodec() {
            return this.streamCodec;
        }
    }
}

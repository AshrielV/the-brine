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
 * A note of the brass ones, as a particle.
 *
 * @param target the number of the entity that it flies to, or -1 if it only drifts away
 * @param ticks  how long it takes to get there
 * @param copper whether it is one of those of copper that has played it
 */
public record Tune(int target, int ticks, boolean copper) implements ParticleOptions {
    /** One that is meant for nobody. */
    public static final Tune FREE = new Tune(-1, 0, false), COPPER = new Tune(-1, 0, true);

    @Override
    public ParticleType<?> getType() {
        return Content.TUNE.get();
    }

    public static final class Type extends ParticleType<Tune> {
        private final MapCodec<Tune> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                Codec.INT.optionalFieldOf("target", -1).forGetter(Tune::target),
                Codec.INT.optionalFieldOf("ticks", 0).forGetter(Tune::ticks),
                Codec.BOOL.optionalFieldOf("copper", false).forGetter(Tune::copper)
        ).apply(fields, Tune::new));
        private final StreamCodec<RegistryFriendlyByteBuf, Tune> streamCodec = StreamCodec.composite(ByteBufCodecs.VAR_INT, Tune::target, ByteBufCodecs.VAR_INT, Tune::ticks, ByteBufCodecs.BOOL, Tune::copper, Tune::new);

        public Type() {
            super(true);
        }

        @Override
        public MapCodec<Tune> codec() {
            return this.codec;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, Tune> streamCodec() {
            return this.streamCodec;
        }
    }
}

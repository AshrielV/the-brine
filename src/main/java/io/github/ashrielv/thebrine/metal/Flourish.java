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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Something large that comes out of a prism, and is over in a moment, as a particle: the shot of uranium with the white ball at its end, the lightning that takes a
 * whole ship along, or what mithril leaves behind in the air. One can see it from afar.
 *
 * @param way  where it ends, seen from where it starts
 * @param size how large that ball is, or how thick the others are, in blocks
 */
public record Flourish(Metal metal, Vector3f way, float size, int ticks) implements ParticleOptions {
    private static final double SEEN_FROM = 256;

    /** Shows it to everyone who is not too far from both of its ends. */
    static void show(ServerLevel level, Metal metal, Vec3 from, Vec3 to, float size, int ticks) {
        Flourish flourish = new Flourish(metal, to.subtract(from).toVector3f(), size, ticks);
        for (ServerPlayer player : level.players()) {
            if (Math.min(player.distanceToSqr(from), player.distanceToSqr(to)) < SEEN_FROM * SEEN_FROM) level.sendParticles(player, flourish, true, from.x, from.y, from.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public ParticleType<?> getType() {
        return Content.FLOURISH.get();
    }

    public static final class Type extends ParticleType<Flourish> {
        private final MapCodec<Flourish> codec = RecordCodecBuilder.mapCodec(fields -> fields.group(
                Metal.CODEC.fieldOf("metal").forGetter(Flourish::metal),
                ExtraCodecs.VECTOR3F.fieldOf("way").forGetter(Flourish::way),
                Codec.FLOAT.optionalFieldOf("size", 1F).forGetter(Flourish::size),
                Codec.INT.optionalFieldOf("ticks", 20).forGetter(Flourish::ticks)
        ).apply(fields, Flourish::new));
        private final StreamCodec<RegistryFriendlyByteBuf, Flourish> streamCodec = StreamCodec.composite(
                ByteBufCodecs.fromCodec(Metal.CODEC), Flourish::metal, ByteBufCodecs.VECTOR3F, Flourish::way, ByteBufCodecs.FLOAT, Flourish::size, ByteBufCodecs.VAR_INT, Flourish::ticks, Flourish::new);

        public Type() {
            super(true);
        }

        @Override
        public MapCodec<Flourish> codec() {
            return this.codec;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, Flourish> streamCodec() {
            return this.streamCodec;
        }
    }
}

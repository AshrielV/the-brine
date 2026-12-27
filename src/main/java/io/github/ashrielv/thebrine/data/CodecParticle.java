package io.github.ashrielv.thebrine.data;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.function.BiFunction;
import java.util.function.Function;

/** A particle that can be told a few things. In commands they stand behind its name, like the data of an entity. */
public class CodecParticle<T extends ParticleOptions> extends ParticleType<T> {
    private final Codec<T> codec;

    /** @param far whether it is seen whatever the settings say about particles */
    protected CodecParticle(boolean far, Function<ParticleType<T>, Codec<T>> codec, BiFunction<ParticleType<T>, FriendlyByteBuf, T> reader) {
        super(far, new Reader<>(reader));
        this.codec = codec.apply(this);
    }

    @Override
    public Codec<T> codec() {
        return this.codec;
    }

    @SuppressWarnings("unchecked")
    public static <T extends ParticleOptions> String write(T particle) {
        Codec<T> codec = ((ParticleType<T>) particle.getType()).codec();
        return BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType()) + " " + codec.encodeStart(NbtOps.INSTANCE, particle).result().map(Object::toString).orElse("");
    }

    @SuppressWarnings("deprecation")
    private record Reader<T extends ParticleOptions>(BiFunction<ParticleType<T>, FriendlyByteBuf, T> reader) implements ParticleOptions.Deserializer<T> {
        @Override
        public T fromCommand(ParticleType<T> type, StringReader line) throws CommandSyntaxException {
            line.skipWhitespace();
            CompoundTag tag = line.canRead() && line.peek() == '{' ? new TagParser(line).readStruct() : new CompoundTag();
            var result = type.codec().parse(NbtOps.INSTANCE, tag);
            if (result.result().isEmpty()) throw new SimpleCommandExceptionType(Component.literal(result.error().orElseThrow().message())).createWithContext(line);
            return result.result().get();
        }

        @Override
        public T fromNetwork(ParticleType<T> type, FriendlyByteBuf buffer) {
            return this.reader.apply(type, buffer);
        }
    }
}

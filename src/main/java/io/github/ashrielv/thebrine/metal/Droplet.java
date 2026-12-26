package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.material.Fluid;

/** A particle that looks like a bit of this fluid. Unlike those of blocks it also works with fluids that only exist in buckets. */
public record Droplet(Fluid fluid) implements ParticleOptions {
    @Override
    public ParticleType<?> getType() {
        return Content.DROPLET.get();
    }

    public static final class Type extends ParticleType<Droplet> {
        private final MapCodec<Droplet> codec = BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").xmap(Droplet::new, Droplet::fluid);
        private final StreamCodec<RegistryFriendlyByteBuf, Droplet> streamCodec = ByteBufCodecs.registry(Registries.FLUID).map(Droplet::new, Droplet::fluid);

        public Type() {
            super(false);
        }

        @Override
        public MapCodec<Droplet> codec() {
            return this.codec;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, Droplet> streamCodec() {
            return this.streamCodec;
        }
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.CodecParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.material.Fluid;

/** A particle that looks like a bit of this fluid. Unlike those of blocks it also works with fluids that only exist in buckets. */
public record Droplet(Fluid fluid) implements ParticleOptions {
    @Override
    public ParticleType<?> getType() {
        return Content.DROPLET.get();
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buffer) {
        buffer.writeId(BuiltInRegistries.FLUID, this.fluid);
    }

    @Override
    public String writeToString() {
        return CodecParticle.write(this);
    }

    public static final class Type extends CodecParticle<Droplet> {
        public Type() {
            super(false, type -> BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").xmap(Droplet::new, Droplet::fluid).codec(),
                    (type, buffer) -> new Droplet(buffer.readById(BuiltInRegistries.FLUID)));
        }
    }
}

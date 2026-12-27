package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * On whoever gets hosed down. While it lasts they count as standing in that fluid, and the game, the fluid and other mods do to them
 * whatever they do to someone who really stands in it: see EntityMixin, LivingEntityMixin and WetnessMixin, which are the places
 * where the game asks what someone is in. So this knows nothing about any single fluid. Clients know about it too, as players move themselves.
 *
 * @param until the game time at which it has run off
 */
public record Drench(Fluid fluid, long until) {
    public static final Codec<Drench> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Drench::fluid), Codec.LONG.fieldOf("until").forGetter(Drench::until)).apply(fields, Drench::new));
    /** Ticks until it has run off, and how many of those may be left before it is sent anew. */
    private static final int LASTS = 6, RENEW = 3;

    /** To be called in every tick in which the stream hits them. */
    static void soak(LivingEntity victim, Fluid fluid) {
        long now = victim.level().getGameTime();
        Drench old = Content.DRENCHED.peek(victim);
        if (old == null || old.fluid != fluid || old.until - now < RENEW) Content.DRENCHED.set(victim, new Drench(fluid, now + LASTS));
    }

    /** What this one is drenched with, or null. */
    @Nullable
    public static FluidState on(Entity entity) {
        Drench drench = Content.DRENCHED.peek(entity);
        if (drench == null) return null;
        if (entity.level().getGameTime() <= drench.until) return drench.fluid.defaultFluidState();
        if (!entity.level().isClientSide) Content.DRENCHED.remove(entity);
        return null;
    }
}

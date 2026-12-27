package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * On a Flicker that an invar blaze is just making of a forgeling. It rises out of what is molten into the bars that hang in the air there,
 * which then turn into its own.
 *
 * @param since when that began
 * @param height where its feet are when it is up
 */
public record Forged(long since, double height) {
    public static final Codec<Forged> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.LONG.fieldOf("since").forGetter(Forged::since), Codec.DOUBLE.fieldOf("height").forGetter(Forged::height)).apply(fields, Forged::new));
    public static final StreamCodec<ByteBuf, Forged> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Forged::since, ByteBufCodecs.DOUBLE, Forged::height, Forged::new);
    /** Ticks until it is up, until it moves on its own, and until all of it has cooled. */
    public static final int RISE = 34, FREE = 66, COOL = 120;
    /** How far below that it starts. */
    static final double DEPTH = 1.6;

    /** Ticks since it began, or -1 if there is nothing of that. */
    public static float ticks(Entity entity, float partialTick) {
        Forged forged = entity.getExistingDataOrNull(Content.FORGED);
        return forged == null ? -1 : Math.max(0, entity.level().getGameTime() - forged.since + partialTick);
    }

    /** How fast its rods circle: not at all at first. */
    public static float pace(Entity entity) {
        float ticks = ticks(entity, 0);
        return ticks < 0 ? 1 : Mth.clamp((ticks - RISE) / (COOL - RISE), 0, 1);
    }

    /** How hot it still is, from 1 to 0. */
    public static float heat(Entity entity, float partialTick) {
        float ticks = ticks(entity, partialTick);
        return ticks < 0 ? 0 : 1 - Mth.clamp((ticks - RISE) / (COOL - RISE), 0, 1);
    }

    /** How far its bars are above where they belong. */
    public static double lift(Entity entity, float partialTick) {
        float ticks = ticks(entity, partialTick);
        return ticks < 0 || ticks > FREE ? 0 : Math.max(0, entity.getExistingDataOrNull(Content.FORGED).height - entity.getPosition(partialTick).y);
    }

    static void begin(ServerLevel level, Flicker flicker, double height) {
        flicker.setData(Content.FORGED, new Forged(level.getGameTime(), height));
        flicker.setNoAi(true);
        flicker.setPos(flicker.getX(), height - DEPTH, flicker.getZ());
    }

    public static void listen(IEventBus bus) {
        bus.addListener((EntityTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof Flicker flicker) || !(flicker.level() instanceof ServerLevel level)) return;
            Forged forged = flicker.getExistingDataOrNull(Content.FORGED);
            if (forged == null) return;
            long ticks = level.getGameTime() - forged.since;
            if (ticks > COOL) {
                flicker.setNoAi(false);
                flicker.removeData(Content.FORGED);
            } else if (ticks >= FREE) {
                if (flicker.isNoAi()) flicker.setNoAi(false);
            } else {
                // Fast at first, and then it settles.
                double left = Math.pow(1 - Mth.clamp(ticks / (double) RISE, 0, 1), 2);
                flicker.setPos(flicker.getX(), forged.height - DEPTH * left, flicker.getZ());
                if (ticks < RISE && ticks % 3 == 0) level.sendParticles(Glint.flame(flicker.metal() == null ? Metal.IRON : flicker.metal(), 0.7F), flicker.getX(), forged.height, flicker.getZ(), 4, 0.25, 0.05, 0.25, 0.04);
                if (ticks == RISE) {
                    flicker.playSound(Content.INVAR_FORGED.get(), 1.2F, 1);
                    level.sendParticles(Glint.spark(flicker.metal() == null ? Metal.IRON : flicker.metal(), 1), flicker.getX(), flicker.getY(0.5), flicker.getZ(), 24, 0.25, 0.3, 0.25, 0.2);
                }
            }
        });
    }
}

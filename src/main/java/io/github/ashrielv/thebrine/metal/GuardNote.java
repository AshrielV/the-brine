package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ashrielv.thebrine.Content;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A note of the harp of a brass blaze that floats above somebody. It takes the next hit for them, and that is the end of it, unless some of
 * copper have played along: then there is one more for each of them.
 *
 * @param since when they got it
 * @param until when it fades away if nobody hits them
 * @param hits  how many hits it takes
 */
public record GuardNote(long since, long until, int hits) {
    // Before there were several of them, this was only a time.
    public static final Codec<GuardNote> CODEC = Codec.withAlternative(RecordCodecBuilder.create(fields -> fields.group(
            Codec.LONG.fieldOf("since").forGetter(GuardNote::since),
            Codec.LONG.fieldOf("until").forGetter(GuardNote::until),
            Codec.INT.optionalFieldOf("hits", 1).forGetter(GuardNote::hits)
    ).apply(fields, GuardNote::new)), Codec.LONG.xmap(until -> new GuardNote(until - GuardNote.LASTS, until, 1), GuardNote::until));
    public static final StreamCodec<ByteBuf, GuardNote> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, GuardNote::since, ByteBufCodecs.VAR_LONG, GuardNote::until, ByteBufCodecs.VAR_INT, GuardNote::hits, GuardNote::new);
    /** A minute. */
    public static final int LASTS = 1200;

    public static GuardNote of(Entity entity) {
        return entity.getExistingDataOrNull(Content.GUARD_NOTE);
    }

    static void give(ServerLevel level, LivingEntity friend, int hits) {
        GuardNote old = of(friend);
        if (old != null && old.hits > hits) return;
        long now = level.getGameTime();
        friend.setData(Content.GUARD_NOTE, new GuardNote(old == null ? now : old.since, now + Harmony.time(friend, LASTS), hits));
        level.playSound(null, friend, Content.BRASS_KEEP.get(), friend.getSoundSource(), 0.6F, 0.95F + level.random.nextFloat() * 0.1F);
    }

    /** Whether this is a blow, a shot or a blast. Nobody would call it a hit when something burns or falls. */
    private static boolean isHit(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == victim) return false;
        // Nothing would happen to them right after another one anyway.
        if (victim.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) return false;
        return source.getEntity() != null || source.getDirectEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    private static void snap(ServerLevel level, LivingEntity victim) {
        GuardNote note = of(victim);
        if (note.hits > 1) victim.setData(Content.GUARD_NOTE, new GuardNote(note.since, note.until, note.hits - 1));
        else victim.removeData(Content.GUARD_NOTE);
        level.playSound(null, victim, Content.BRASS_SNAP.get(), victim.getSoundSource(), 1.2F, 0.95F + level.random.nextFloat() * 0.1F);
        double y = victim.getY() + victim.getBbHeight() + 0.5;
        level.sendParticles(Glint.glow(Metal.BRASS, 1.3F), victim.getX(), y, victim.getZ(), 10, 0.12, 0.12, 0.12, 0.09);
        level.sendParticles(Glint.glow(0xFFFFFF, 0xFFFFFF, 1.2F), victim.getX(), y, victim.getZ(), 5, 0.1, 0.1, 0.1, 0.06);
    }

    public static void listen(IEventBus bus) {
        // Last, so that it is not used up by what somebody else keeps away from them.
        bus.addListener(EventPriority.LOWEST, (LivingIncomingDamageEvent event) -> {
            LivingEntity victim = event.getEntity();
            if (!(victim.level() instanceof ServerLevel level) || of(victim) == null || !isHit(victim, event.getSource(), event.getAmount())) return;
            event.setCanceled(true);
            snap(level, victim);
        });
        bus.addListener((EntityTickEvent.Post event) -> {
            Entity entity = event.getEntity();
            if (entity.tickCount % 10 != 0 || entity.level().isClientSide) return;
            GuardNote note = of(entity);
            if (note != null && entity.level().getGameTime() >= note.until) entity.removeData(Content.GUARD_NOTE);
        });
        Harmony.listen(bus);
    }
}

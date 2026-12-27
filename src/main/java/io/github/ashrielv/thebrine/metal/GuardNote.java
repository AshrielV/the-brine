package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Blows;
import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.living.LivingEvent;

/**
 * A note of the harp of a brass blaze that floats above somebody. It takes the next hit for them, and that is the end of it.
 *
 * @param until when it fades away if nobody hits them
 */
public record GuardNote(long until) {
    public static final Codec<GuardNote> CODEC = Codec.LONG.xmap(GuardNote::new, GuardNote::until);
    /** A minute. */
    public static final int LASTS = 1200;

    public static GuardNote of(Entity entity) {
        return Content.GUARD_NOTE.peek(entity);
    }

    static void give(ServerLevel level, LivingEntity friend) {
        Content.GUARD_NOTE.set(friend, new GuardNote(level.getGameTime() + LASTS));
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
        Content.GUARD_NOTE.remove(victim);
        level.playSound(null, victim, Content.BRASS_SNAP.get(), victim.getSoundSource(), 1.2F, 0.95F + level.random.nextFloat() * 0.1F);
        double y = victim.getY() + victim.getBbHeight() + 0.5;
        level.sendParticles(Glint.glow(Metal.BRASS, 1.3F), victim.getX(), y, victim.getZ(), 10, 0.12, 0.12, 0.12, 0.09);
        level.sendParticles(Glint.glow(0xFFFFFF, 0xFFFFFF, 1.2F), victim.getX(), y, victim.getZ(), 5, 0.1, 0.1, 0.1, 0.06);
    }

    public static void listen(IEventBus bus) {
        // Last, so that it is not used up by what somebody else keeps away from them.
        Blows.before(bus, EventPriority.LOWEST, (event, amount) -> {
            LivingEntity victim = event.getEntity();
            if (!(victim.level() instanceof ServerLevel level) || of(victim) == null || !isHit(victim, event.getSource(), amount)) return;
            event.setCanceled(true);
            snap(level, victim);
        });
        bus.addListener((LivingEvent.LivingTickEvent event) -> {
            Entity entity = event.getEntity();
            if (entity.tickCount % 10 != 0 || entity.level().isClientSide) return;
            GuardNote note = of(entity);
            if (note != null && entity.level().getGameTime() >= note.until) Content.GUARD_NOTE.remove(entity);
        });
        Harmony.listen(bus);
    }
}

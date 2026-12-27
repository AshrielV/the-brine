package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.Codec;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * On a skeleton, or what a skeleton of a blaze is, that a rod of a bronze blaze has called out of the ground.
 *
 * @param since when it began to rise
 */
public record Raised(long since) {
    public static final Codec<Raised> CODEC = Codec.LONG.xmap(Raised::new, Raised::since);
    /** Ticks until all of it is above the ground. */
    public static final int RISE = 28;

    public static boolean is(Entity entity) {
        return Content.RAISED.has(entity);
    }

    /** How far out of the ground this one is, from 0 to 1. */
    public static float height(Entity entity, float partialTick) {
        Raised raised = Content.RAISED.peek(entity);
        return raised == null ? 1 : Mth.clamp((entity.level().getGameTime() - raised.since + partialTick) / RISE, 0, 1);
    }

    static void begin(ServerLevel level, Mob mob) {
        Content.RAISED.set(mob, new Raised(level.getGameTime()));
        mob.setNoAi(true);
    }

    /** Falls to pieces, as nothing holds it together any more. */
    static void crumble(Mob mob) {
        if (mob.isRemoved()) return;
        if (mob.level() instanceof ServerLevel level && mob.isAlive()) {
            level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 12, 0.2, 0.5, 0.2, 0.03);
            level.sendParticles(Glint.flame(Metal.BRONZE, 0.8F), mob.getX(), mob.getY(0.5), mob.getZ(), 10, 0.2, 0.5, 0.2, 0.05);
            mob.playSound(Content.BONE_CRUMBLE.get(), 1, 0.9F + mob.getRandom().nextFloat() * 0.2F);
        }
        mob.discard();
    }

    public static void listen(IEventBus bus) {
        // They are gone without a trace when their time is over.
        bus.addListener((LivingDropsEvent event) -> {
            if (is(event.getEntity())) event.setCanceled(true);
        });
        bus.addListener((LivingExperienceDropEvent event) -> {
            if (is(event.getEntity())) event.setCanceled(true);
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.loadedFromDisk() && is(event.getEntity())) event.setCanceled(true);
        });
        bus.addListener((LivingEvent.LivingTickEvent event) -> {
            if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
            Raised raised = Content.RAISED.peek(mob);
            if (raised == null) return;
            long ticks = level.getGameTime() - raised.since;
            if (ticks > RISE) return;
            if (ticks == RISE) {
                mob.setNoAi(false);
                return;
            }
            if (ticks % 3 != 0) return;
            BlockPos below = BlockPos.containing(mob.getX(), mob.getY() - 0.2, mob.getZ());
            BlockState ground = level.getBlockState(below);
            if (ground.isAir()) return;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), mob.getX(), mob.getY() + 0.05, mob.getZ(), 9, 0.28, 0.02, 0.28, 0.1);
            if (ticks % 6 == 0) level.playSound(null, mob, ground.getSoundType(level, below, mob).getBreakSound(), mob.getSoundSource(), 0.7F, 0.7F + level.random.nextFloat() * 0.2F);
        });
    }
}

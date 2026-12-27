package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Taming;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Away from the heat of the Nether a wild blaze burns down to a Flicker, just as a piglin turns into a zombie there. */
public final class BlazeCooling {
    /** As long as piglins take. */
    private static final int TICKS = 300;

    private BlazeCooling() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener((LivingEvent.LivingTickEvent event) -> {
            if (event.getEntity() instanceof Blaze blaze && blaze.level() instanceof ServerLevel level && blaze.isAlive()) tick(level, blaze);
        });
    }

    private static void tick(ServerLevel level, Blaze blaze) {
        Cold.tick(blaze);
        if (!isCooling(blaze)) {
            Content.COOLING.remove(blaze);
            return;
        }
        int ticks = Content.COOLING.get(blaze) + 1;
        Content.COOLING.set(blaze, ticks);
        if (ticks > TICKS) Taming.shrink(level, blaze);
    }

    /** One that was raised with lava stays as it is. Those of a metal never came from the Nether. */
    private static boolean isCooling(Blaze blaze) {
        return !blaze.level().dimensionType().ultraWarm() && !blaze.isNoAi() && Bond.of(blaze) == null && !(blaze instanceof MetalBlaze);
    }

    /** Known on both sides. */
    public static boolean isShivering(LivingEntity entity) {
        if (entity instanceof Flicker flicker) return flicker.isDoused() || Cold.isFreezing(flicker);
        return entity instanceof Blaze blaze && (Cold.isFreezing(blaze) || isCooling(blaze));
    }
}

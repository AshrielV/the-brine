package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Blows;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/** Who leaves whom alone: the metal ones their friends, and the undead the silver Flickers. */
public final class Truce {
    private Truce() {
    }

    public static void listen(IEventBus bus) {
        // What they borrow from other mods hits everybody, so this sorts it out.
        Blows.before(bus, EventPriority.NORMAL, (event, amount) -> {
            Entity attacker = event.getSource().getEntity();
            // Except for what does not know any friends.
            if (event.getSource().is(Content.STRAIN) || event.getSource().is(Content.RADIATION) || event.getSource().is(Content.MELTDOWN)) return;
            if (attacker instanceof MetalMob && attacker != event.getEntity() && Combat.spares(attacker, event.getEntity())) event.setCanceled(true);
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClientSide || !(event.getEntity() instanceof PathfinderMob mob)) return;
            EntityType<?> type = mob.getType();
            if (mob.getMobType() == MobType.UNDEAD && !type.is(Tags.EntityTypes.BOSSES)) mob.goalSelector.addGoal(1, new ShunSilverGoal(mob));
        });
    }
}

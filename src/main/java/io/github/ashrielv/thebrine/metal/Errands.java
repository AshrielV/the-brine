package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Tame ones of tin send their rods for everything that lies around, and have them bring it to their owner. */
final class Errands {
    /** How far a rod goes for something, how far up or down that may lie, and how close to its owner it may stay where it is. */
    private static final double FAR = 16, HIGH = 6, AT_HAND = 1.5;
    /** How far away from its owner a mob still does this. */
    private static final double SERVICE = 24;
    private static final int INTERVAL = 10;

    private Errands() {
    }

    /** Sends one more, now and then. Half of the rods always stay at home. */
    static <T extends Mob & TinMob> void tick(ServerLevel level, T mob) {
        if (mob.tickCount % INTERVAL != 0) return;
        Rods rods = mob.rods();
        Player owner = Bond.owner(mob);
        if (owner == null || !owner.isAlive() || owner.isSpectator() || mob.distanceToSqr(owner) > SERVICE * SERVICE || !mob.moves().idle()) return;
        int rod = rods.next(-1);
        if (rod < 0 || rods.left() <= rods.count() / 2) return;
        Set<ItemEntity> taken = new HashSet<>();
        int[] runners = new int[1];
        rods.forEach(level, loose -> {
            if (loose.prey() != null) taken.add(loose.prey());
            if (loose.prey() != null || !loose.load().isEmpty()) runners[0]++;
        });
        if (runners[0] >= rods.count() / 3) return;
        level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(FAR, HIGH, FAR), item -> !taken.contains(item) && isWanted(item, owner))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).ifPresent(item -> {
                    Vec3 way = item.position().subtract(mob.position()).multiply(1, 0, 1), hop = way.normalize().scale(Math.min(0.24, way.length() * 0.05));
                    rods.launch(level, rod, mob.position().add(way.normalize().scale(0.45)).add(0, 0.9, 0), new Vec3(hop.x, 0.24, hop.z), 0, 1).fetch(item);
                    mob.playSound(Content.TIN_REJOIN.get(), 0.5F, 1.5F);
                });
    }

    /** Everything, no matter where it comes from, except for what is at their feet already and what they have no room for. */
    private static boolean isWanted(ItemEntity item, Player owner) {
        return item.isAlive() && !item.hasPickUpDelay() && item.distanceToSqr(owner) > AT_HAND * AT_HAND
                // What mods set on things that are not to be moved, like those on a conveyor belt.
                && !item.getPersistentData().getBoolean("PreventRemoteMovement")
                && (owner.getInventory().getFreeSlot() >= 0 || owner.getInventory().getSlotWithRemainingSpace(item.getItem()) >= 0);
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Whom a blaze in a pylon does good. Never the enemies of its owner. */
final class Friends {
    enum Circle {
        EVERYONE, OWN, OWNER
    }

    /** For how long a blow makes a fight, and makes somebody an enemy. */
    private static final int FIGHT = 100, GRUDGE = 1200;

    /** Who has fought with its owner or their pets lately, and until when that counts. */
    private final Map<UUID, Long> foes = new HashMap<>();
    private Circle circle = Circle.EVERYONE;

    void set(Circle circle) {
        this.circle = circle;
    }

    /** Whether this is its owner or a pet of theirs. */
    static boolean isOwn(Blaze self, LivingEntity one) {
        UUID owner = Bond.of(self).owner();
        return one.getUUID().equals(owner) || owner.equals(Bond.master(one));
    }

    /** Everyone are all players and villagers, golems and the like, and the pets of anybody, but not the animals that just happen to be there. */
    boolean include(Blaze self, LivingEntity one) {
        if (one == self || !one.isAlive() || one.isSpectator() || !(one instanceof Player || one instanceof Mob)) return false;
        if (this.circle == Circle.OWNER) return one.getUUID().equals(Bond.of(self).owner());
        if (isOwn(self, one)) return true;
        boolean stray = (one instanceof Animal || one instanceof WaterAnimal || one instanceof AmbientCreature) && Bond.master(one) == null;
        return this.circle == Circle.EVERYONE && !stray && !this.isFoe(self, one);
    }

    private boolean isFoe(Blaze self, LivingEntity one) {
        UUID master = Bond.master(one);
        if (Turret.isHostile(one) || this.foes.containsKey(one.getUUID()) || master != null && this.foes.containsKey(master) || Bond.opposes(self, one)) return true;
        return one instanceof Mob mob && mob.getTarget() != null && isOwn(self, mob.getTarget());
    }

    /** Remembers with whom its owner and their pets fight. */
    void learn(ServerLevel level, Blaze self, Vec3 at, double range) {
        long now = level.getGameTime();
        this.foes.values().removeIf(until -> until <= now || until > now + GRUDGE);
        List<LivingEntity> own = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range), one -> isOwn(self, one));
        LivingEntity owner = Bond.owner(self);
        if (owner != null && !own.contains(owner)) own.add(owner);
        for (LivingEntity one : own) {
            LivingEntity foe = foe(one);
            if (foe != null && !isOwn(self, foe)) this.foes.put(foe.getUUID(), now + GRUDGE);
        }
    }

    /** With whom this one fights, or null. */
    @Nullable
    static LivingEntity foe(LivingEntity one) {
        LivingEntity foe = one instanceof Mob mob ? mob.getTarget() : null;
        if (foe == null && one.tickCount - one.getLastHurtByMobTimestamp() < FIGHT) foe = one.getLastHurtByMob();
        if (foe == null && one.tickCount - one.getLastHurtMobTimestamp() < FIGHT) foe = one.getLastHurtMob();
        return foe != null && foe.isAlive() ? foe : null;
    }
}

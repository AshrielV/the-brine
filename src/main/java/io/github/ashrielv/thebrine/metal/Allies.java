package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/** Whom the golden ones help, and how. */
final class Allies {
    private Allies() {
    }

    /** The owner and their pets, or for a wild one all the other monsters. Those that are after itself are no friends. */
    static boolean isFriend(Mob mob, LivingEntity other) {
        if (other == mob || !other.isAlive() || other.isSpectator() || other == mob.getTarget() || other instanceof Mob foe && foe.getTarget() == mob) return false;
        return Bond.of(mob) != null ? Bond.befriends(mob, other) : other instanceof Enemy;
    }

    static boolean isUndead(LivingEntity entity) {
        return entity.getType().is(EntityTypeTags.INVERTED_HEALING_AND_HARM);
    }

    /** The friend in sight that can use some help the most, or null if they all have what they need. */
    @Nullable
    static LivingEntity neediest(Mob mob, double range, @Nullable LivingEntity enemy) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range), other -> isFriend(mob, other) && need(other, enemy) > 0 && mob.hasLineOfSight(other))
                .stream().max(Comparator.comparingDouble(other -> need(other, enemy) - mob.distanceTo(other) * 0.01)).orElse(null);
    }

    /** The friend to stay with: the owner if they are around, otherwise whoever is hurt the most. One that follows its owner stays with nobody else. */
    @Nullable
    static LivingEntity companion(Mob mob, double range) {
        Bond bond = Bond.of(mob);
        Player owner = Bond.owner(mob);
        if (owner != null && isFriend(mob, owner)) {
            if (mob.distanceTo(owner) < range) return owner;
            if (bond.order() == Bond.Order.FOLLOW) return null;
        }
        boolean wild = bond == null;
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range), other -> isFriend(mob, other)
                        // Two that look after each other would never do anything else.
                        && !(other instanceof GoldBlaze) && !(other instanceof GoldFlicker)
                        && (!wild || other instanceof Mob fighter && fighter.getTarget() != null) && mob.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(other -> other.getHealth() / other.getMaxHealth() + mob.distanceTo(other) * 0.02)).orElse(null);
    }

    private static double need(LivingEntity friend, @Nullable LivingEntity enemy) {
        if (friend instanceof NickelMob) return 0;
        double hurt = 1 - friend.getHealth() / friend.getMaxHealth();
        if (hurt > 0.3 && !friend.hasEffect(MobEffects.REGENERATION)) return 1 + hurt;
        boolean fights = friend instanceof Player || friend instanceof Mob mob && mob.getTarget() != null;
        if (!fights || enemy == null) return 0;
        // Not those who already glow with something, and golden ones have no use for strength.
        int blessings = (friend.hasEffect(MobEffects.DAMAGE_BOOST) ? 1 : 0) + (friend.hasEffect(MobEffects.DAMAGE_RESISTANCE) ? 1 : 0);
        return friend instanceof GoldFlicker ? 0 : 0.6 - blessings * 0.3;
    }

    /** What would do this one the most good. */
    static Mote.Gift gift(LivingEntity friend, @Nullable LivingEntity enemy) {
        if (friend.getHealth() < friend.getMaxHealth() * 0.7F) {
            // Undead ones do not regenerate, but harm does them good.
            if (isUndead(friend)) return Mote.Gift.HARM;
            if (!friend.hasEffect(MobEffects.REGENERATION)) return Mote.Gift.REGENERATION;
        }
        boolean strong = friend.hasEffect(MobEffects.DAMAGE_BOOST), tough = friend.hasEffect(MobEffects.DAMAGE_RESISTANCE);
        if (strong != tough) return strong ? Mote.Gift.RESISTANCE : Mote.Gift.STRENGTH;
        // In the middle of it: something against the blows. On the way there: something for its own.
        boolean struck = friend.tickCount - friend.getLastHurtByMobTimestamp() < 60 && friend.getLastHurtByMob() != null;
        return struck ? Mote.Gift.RESISTANCE : Mote.Gift.STRENGTH;
    }
}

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
import java.util.function.Predicate;

/** Who belongs together, and whom the golden ones help, and how. */
final class Allies {
    /** Ticks for a golden one to get one health back by itself. */
    static final int REGENERATION = 40;
    /** How badly somebody has to be hurt to get help, in the middle of a fight and at any other time. */
    private static final double WOUNDED = 0.3, SCRATCHED = 0.02;

    private Allies() {
    }

    /** The owner and their pets, or for a wild one all the other monsters. Those that are after itself are no friends. */
    static boolean isFriend(Mob mob, LivingEntity other) {
        if (other == mob || !other.isAlive() || other.isSpectator() || other == mob.getTarget() || other instanceof Mob foe && foe.getTarget() == mob) return false;
        return Bond.of(mob) != null ? Bond.befriends(mob, other) : other instanceof Enemy;
    }

    /** Whether these two are on the same side: pets of the same player, or both of them wild and not after each other. */
    static boolean areAllies(Mob mob, @Nullable Mob other) {
        if (other == null || other == mob || other == mob.getTarget() || other.getTarget() == mob) return false;
        return Bond.of(mob) == null ? Bond.of(other) == null : Bond.befriends(mob, other);
    }

    static boolean isUndead(LivingEntity entity) {
        return entity.getType().is(EntityTypeTags.INVERTED_HEALING_AND_HARM);
    }

    /** The friend in sight that can use some help the most, or null if they all have what they need. If its owner is hurt, they come first. */
    @Nullable
    static LivingEntity neediest(Mob mob, double range, @Nullable LivingEntity enemy) {
        return neediest(mob, range, enemy, other -> isFriend(mob, other));
    }

    /** @param friend whom it helps at all */
    @Nullable
    static LivingEntity neediest(Mob mob, double range, @Nullable LivingEntity enemy, Predicate<LivingEntity> friend) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range), other -> friend.test(other) && need(other, enemy) > 0 && mob.hasLineOfSight(other))
                .stream().max(Comparator.comparingDouble(other -> need(other, enemy) + (isHurt(other, enemy) && other == Bond.owner(mob) ? 1 : 0) - mob.distanceTo(other) * 0.01)).orElse(null);
    }

    /**
     * The friend to stay with. For a tame one that is its owner, unless they have all they need and somebody else around them is hurt.
     * Otherwise it is whoever is hurt the most.
     */
    @Nullable
    static LivingEntity companion(Mob mob, double range) {
        Bond bond = Bond.of(mob);
        Player owner = Bond.owner(mob);
        boolean wild = bond == null, here = owner != null && isFriend(mob, owner) && mob.distanceTo(owner) < range;
        if (here && isInNeed(owner)) return owner;
        if (owner != null && !here && bond.order() == Bond.Order.FOLLOW) return null;
        LivingEntity hurt = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range), other -> isFriend(mob, other)
                        // Two that look after each other would never do anything else.
                        && !(other instanceof GoldBlaze) && !(other instanceof GoldFlicker)
                        && (wild ? other instanceof Mob fighter && fighter.getTarget() != null : !here || other.getHealth() < other.getMaxHealth() && owner.distanceTo(other) < range) && mob.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(other -> other.getHealth() / other.getMaxHealth() + mob.distanceTo(other) * 0.02)).orElse(null);
        return hurt == null && here ? owner : hurt;
    }

    private static boolean isInNeed(Player player) {
        return player.getHealth() < player.getMaxHealth() || player.getFoodData().needsFood() || player.isOnFire();
    }

    private static boolean isHurt(LivingEntity friend, @Nullable LivingEntity enemy) {
        return 1 - friend.getHealth() / friend.getMaxHealth() > (enemy == null ? SCRATCHED : WOUNDED);
    }

    private static double need(LivingEntity friend, @Nullable LivingEntity enemy) {
        if (friend instanceof NickelMob) return 0;
        if (isHurt(friend, enemy) && !friend.hasEffect(MobEffects.REGENERATION)) return 2 - friend.getHealth() / friend.getMaxHealth();
        boolean fights = friend instanceof Player || friend instanceof Mob mob && mob.getTarget() != null;
        if (!fights || enemy == null) return 0;
        // Not those who already glow with something, and golden ones have no use for strength.
        int blessings = (friend.hasEffect(MobEffects.DAMAGE_BOOST) ? 1 : 0) + (friend.hasEffect(MobEffects.DAMAGE_RESISTANCE) ? 1 : 0);
        return friend instanceof GoldFlicker ? 0 : 0.6 - blessings * 0.3;
    }

    /** What would do this one the most good. */
    static Mote.Gift gift(LivingEntity friend, @Nullable LivingEntity enemy) {
        if (isHurt(friend, enemy)) {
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

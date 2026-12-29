package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A copper rod that shoots out, bonks somebody and knocks them far away. It hardly hurts. */
final class Kick {
    private Kick() {
    }

    /** How much room there is between the middle of the mob and the outside of its target. */
    static double gap(Mob mob, LivingEntity target) {
        return Combat.center(mob).distanceTo(Combat.center(target)) - target.getBbWidth() / 2;
    }

    /** Tells clients in advance how far the rod will have to go. */
    static float guess(Mob mob, @Nullable LivingEntity target, double reach) {
        return (float) (target == null ? reach : Mth.clamp(gap(mob, target), 1, reach));
    }

    /**
     * Kicks towards someone and hits whoever is in the way.
     *
     * @param pitch how high the bonk sounds
     * @return how far the rod got
     */
    static double strike(ServerLevel level, Mob mob, Vec3 aim, double reach, double strength, float pitch) {
        Vec3 from = Combat.center(mob);
        HitResult hit = Combat.ray(mob, from, aim, reach);
        double far = hit.getLocation().distanceTo(from);
        if (!(hit instanceof EntityHitResult entity) || !(entity.getEntity() instanceof LivingEntity victim)) return Math.max(far, 1);
        boolean hurt = victim.hurt(mob.damageSources().mobAttack(mob), (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
        // A shield takes the worst of it. Someone who has only just been hit by another does not get hurt again so soon, but still flies.
        boolean immune = victim.isInvulnerable() || victim instanceof Player player && player.getAbilities().invulnerable;
        double force = hurt ? strength : immune ? 0 : victim.isBlocking() ? strength * 0.4 : strength * 0.7;
        if (force > 0) {
            victim.knockback(force, -aim.x, -aim.z);
            victim.hurtMarked = true;
        }
        Vec3 at = from.add(aim.scale(Math.max(Combat.realCenter(victim).distanceTo(from) - victim.getBbWidth() / 2, 0.5)));
        level.playSound(null, at.x, at.y, at.z, Content.COPPER_BONK.get(), mob.getSoundSource(), 1, pitch * (0.94F + mob.getRandom().nextFloat() * 0.12F));
        level.sendParticles(Glint.glow(Metal.COPPER, 1.1F), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(Glint.flame(Metal.COPPER, 0.5F), at.x, at.y, at.z, 7, 0.1, 0.1, 0.1, 0.09);
        level.sendParticles(mob.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.CRIT, at.x, at.y, at.z, 9, 0.1, 0.1, 0.1, 0.35);
        return at.distanceTo(from);
    }
}

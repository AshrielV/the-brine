package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Whatever effect a zinc Flicker is under works on the one it sits on as well, for as long as it stays there. The lowest one does this for
 * all that sit on top of each other.
 */
final class SharedEffects {
    /**
     * @param lent what they have got from it
     * @param own  what they had before that, or null
     * @param time when that was, on the clock of the one that sits on them
     */
    private record Loan(MobEffectInstance lent, @Nullable MobEffectInstance own, int time) {
    }

    private final ZincFlicker flicker;
    private final Map<Holder<MobEffect>, Loan> loans = new HashMap<>();
    @Nullable
    private LivingEntity ward;

    SharedEffects(ZincFlicker flicker) {
        this.flicker = flicker;
    }

    private static int left(MobEffectInstance effect) {
        return effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration();
    }

    private static boolean isBetter(MobEffectInstance one, @Nullable MobEffectInstance other) {
        return other == null || one.getAmplifier() > other.getAmplifier() || one.getAmplifier() == other.getAmplifier() && left(one) > left(other) + 1;
    }

    /** What it would be for this one. The undead get better from what makes others ill, see {@link Harmony#cure}. */
    private static Holder<MobEffect> translate(Holder<MobEffect> effect, LivingEntity ward) {
        return effect.is(MobEffects.REGENERATION) ? Harmony.cure(ward) : effect;
    }

    /** Has to run in every tick on the server while it sits on somebody. */
    void tick(LivingEntity ward) {
        if (this.ward != ward) this.end();
        this.ward = ward;
        // Nothing sticks to those.
        if (ward instanceof NickelMob) return;
        Map<Holder<MobEffect>, MobEffectInstance> wanted = new HashMap<>();
        for (Entity rider = ward.getFirstPassenger(); rider instanceof ZincFlicker other; rider = other.getFirstPassenger()) {
            for (MobEffectInstance effect : other.getActiveEffects()) wanted.merge(translate(effect.getEffect(), ward), effect, (one, two) -> isBetter(two, one) ? two : one);
        }
        for (Holder<MobEffect> effect : List.copyOf(this.loans.keySet())) {
            Loan loan = this.loans.get(effect);
            MobEffectInstance now = wanted.get(effect);
            // It is over for the Flicker itself, or it has got a different one.
            if (now == null || now.getAmplifier() != loan.lent.getAmplifier() || Math.abs(left(now) - this.left(loan)) > 1) this.take(effect);
            else if (!this.isStill(loan, ward.getEffect(effect))) this.loans.remove(effect);
        }
        wanted.forEach((effect, instance) -> {
            if (this.loans.containsKey(effect)) return;
            MobEffectInstance own = ward.getEffect(effect), lent = new MobEffectInstance(effect, instance.getDuration(), instance.getAmplifier(), instance.isAmbient(), instance.isVisible(), instance.showIcon());
            if (!isBetter(instance, own)) {
                // From before the world was saved.
                if (own.getAmplifier() == instance.getAmplifier() && Math.abs(left(own) - left(instance)) <= 1) this.loans.put(effect, new Loan(lent, null, this.flicker.tickCount));
                return;
            }
            own = own == null ? null : new MobEffectInstance(own);
            if (Harmony.force(ward, lent, this.flicker)) this.loans.put(effect, new Loan(lent = new MobEffectInstance(lent), own, this.flicker.tickCount));
        });
    }

    /** How long this would last by now. */
    private int left(Loan loan) {
        return loan.lent.isInfiniteDuration() ? Integer.MAX_VALUE : loan.lent.getDuration() - (this.flicker.tickCount - loan.time);
    }

    /** Whether what they have is what they got from it, and not something that came later. */
    private boolean isStill(Loan loan, @Nullable MobEffectInstance now) {
        return now != null && now.getAmplifier() == loan.lent.getAmplifier() && Math.abs(left(now) - this.left(loan)) <= 2;
    }

    private void take(Holder<MobEffect> effect) {
        Loan loan = this.loans.remove(effect);
        if (this.ward == null || !this.ward.isAlive() || !this.isStill(loan, this.ward.getEffect(effect))) return;
        this.ward.removeEffect(effect);
        if (loan.own == null) return;
        int since = this.flicker.tickCount - loan.time;
        MobEffectInstance own = loan.own;
        if (own.isInfiniteDuration()) Harmony.force(this.ward, own, null);
        else if (own.getDuration() > since) Harmony.force(this.ward, new MobEffectInstance(effect, own.getDuration() - since, own.getAmplifier(), own.isAmbient(), own.isVisible(), own.showIcon()), null);
    }

    /** It is on its own again, and so are they. */
    void end() {
        for (Holder<MobEffect> effect : List.copyOf(this.loans.keySet())) this.take(effect);
        this.ward = null;
    }
}

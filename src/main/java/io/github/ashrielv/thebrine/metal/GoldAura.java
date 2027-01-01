package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.Entity;
import io.github.ashrielv.thebrine.compat.Climate;

/** Friends who stand in it get golden hearts, one half at a time, or all of them at once if it is fueled. */
public final class GoldAura extends Aura {
    /** In half hearts, as levels of absorption that hold as many: 4 for each. */
    private static final int LEVEL = 2, FUELED_LEVEL = 5;
    /** Ticks between two half hearts, how long they last, and how much of that has to be gone before it starts over. */
    private static final int PACE = 20, LASTING = 2400, WORN = 100;

    public GoldAura(Pylon pylon) {
        super(pylon);
    }

    /** @param everyone whether it also helps those who are neither its owner nor a pet of theirs */
    public void setEveryone(boolean everyone) {
        this.setCircle(everyone ? Friends.Circle.EVERYONE : Friends.Circle.OWN);
    }

    @Override
    protected void begin(ServerLevel level, Vec3 middle) {
        play(level, middle, Content.GOLD_GATHER.get(), 1, 0.8F);
    }

    @Override
    protected void touch(ServerLevel level, LivingEntity one, boolean fueled, boolean isNew) {
        gild(level, one, fueled, fueled || this.ticks % PACE == 0, this.self());
    }

    /**
     * The game fills them up at once whenever somebody gets that effect.
     *
     * @param due whether it is time for more of them
     */
    public static void gild(ServerLevel level, LivingEntity one, boolean fueled, boolean due, @Nullable Entity giver) {
        int amplifier = fueled ? FUELED_LEVEL : LEVEL, most = 4 * (amplifier + 1);
        // Legendary Survival Overhaul takes that effect away from players, and gives them a shield heart each time.
        float shield = Climate.shield(one), before = shield >= 0 ? shield : one.getAbsorptionAmount();
        boolean more = before < most && due;
        if (shield >= 0) {
            if (!more) return;
            Climate.setShield(one, fueled ? most : Math.min(before + 1, most));
            float after = Climate.shield(one);
            if (after > before) shine(level, one, fueled, after / most);
            return;
        }
        MobEffectInstance now = one.getEffect(MobEffects.ABSORPTION);
        if (!more && (before < 1 || now == null || now.getAmplifier() > amplifier || now.getDuration() > LASTING - WORN)) return;
        one.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, LASTING, amplifier), giver);
        float after = !more ? before : fueled ? most : Math.min(before + 1, most);
        one.setAbsorptionAmount(after);
        if (more) shine(level, one, fueled, after / most);
    }

    /** @param full how many of all that there can be they have by now */
    private static void shine(ServerLevel level, LivingEntity one, boolean fueled, float full) {
        level.sendParticles(Glint.glow(Metal.GOLD, 0.6F), one.getX(), one.getY(0.6), one.getZ(), fueled ? 24 : 4, one.getBbWidth() / 2, one.getBbHeight() / 4, one.getBbWidth() / 2, 0.02);
        if (fueled) play(level, Combat.center(one), Content.GOLD_BLESS.get(), 1, 1);
        else play(level, Combat.center(one), Content.GOLD_TETHER.get(), 0.5F, 0.9F + full * 0.6F);
    }

    @Override
    protected ParticleOptions mote(RandomSource random) {
        return Glint.glow(Metal.GOLD, 0.4F + random.nextFloat() * 0.3F);
    }
}

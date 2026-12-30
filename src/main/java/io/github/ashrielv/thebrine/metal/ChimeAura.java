package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** It hums a tune to itself, and whatever effects somebody has who steps into it last longer. If it is fueled, a part of that is only lent, see {@link Encore}. */
public final class ChimeAura extends Aura {
    /** How long all effects last then, and what of that is gone without the fire. */
    public static final int LASTING = 3600, FUELED_LASTING = 7200, LENT = 3600;
    /** For somebody who stays in there it starts over after this many ticks. */
    private static final int WORN = 100;
    /** The tones of a scale that never sounds wrong. */
    private static final float[] TONES = {0.5F, 0.561F, 0.63F, 0.749F, 0.841F, 1, 1.122F, 1.26F, 1.498F, 1.682F};
    private int tone = 4;

    public ChimeAura(Pylon pylon) {
        super(pylon);
    }

    /** @param only whether it does nothing for anybody but its owner */
    public void setOwner(boolean only) {
        this.setCircle(only ? Friends.Circle.OWNER : Friends.Circle.EVERYONE);
    }

    @Override
    protected void begin(ServerLevel level, Vec3 middle) {
        play(level, middle, Content.BRASS_CHIME.get(), 0.8F, 0.8F);
    }

    @Override
    protected void touch(ServerLevel level, LivingEntity one, boolean fueled, boolean isNew) {
        int ticks = fueled ? FUELED_LASTING : LASTING, least = isNew ? ticks : ticks - WORN;
        boolean any = false;
        for (MobEffectInstance effect : List.copyOf(one.getActiveEffects())) {
            if (effect.isInfiniteDuration() || effect.getDuration() >= least) continue;
            if (!one.addEffect(new MobEffectInstance(effect.getEffect(), ticks, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()), this.self())) continue;
            if (fueled) Encore.lend(one, effect.getEffect(), GlobalPos.of(level.dimension(), this.pos().immutable()));
            any = true;
        }
        if (!any || !isNew) return;
        level.sendParticles(Glint.glow(Metal.BRASS, 0.6F), one.getX(), one.getY(0.6), one.getZ(), 16, one.getBbWidth() / 2, one.getBbHeight() / 3, one.getBbWidth() / 2, 0.02);
        play(level, Combat.center(one), Content.BRASS_CHIME.get(), 1, 1.2F);
    }

    @Override
    protected ParticleOptions mote(RandomSource random) {
        return random.nextInt(6) == 0 ? ParticleTypes.NOTE : Glint.glow(Metal.BRASS, 0.4F + random.nextFloat() * 0.3F);
    }

    /** It wanders up and down the scale, and takes its time. */
    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        Level level = this.pylonLevel();
        if (this.ticks < 0 || level == null || this.ticks % 9 != 0 || level.random.nextInt(4) == 0) return;
        this.tone = Math.clamp(this.tone + level.random.nextInt(5) - 2, 0, TONES.length - 1);
        Vec3 at = this.nozzle(level);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, fueled ? 0.32F : 0.22F, TONES[this.tone], false);
    }
}

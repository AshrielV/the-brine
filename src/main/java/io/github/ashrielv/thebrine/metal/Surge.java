package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * What a gift from somebody golden does to one of electrum: electricity runs from rod to rod, its lightning hurts twice as much, and whoever
 * hits it with something of metal gets a stroke through that.
 */
public final class Surge {
    /** Ticks for which a mote does that, and how long it lasts after a tether is gone. */
    static final int BLESSED = 160, TIED = 10;
    private static final float DAMAGE = 4, BOOST = 2;

    private final Mob mob;
    private final EntityDataAccessor<Boolean> data;
    private int left;
    /** On clients. */
    private final Fade shown = new Fade(0.12F, 0);

    <T extends Mob & ElectrumMob> Surge(T mob, EntityDataAccessor<Boolean> data) {
        this.mob = mob;
        this.data = data;
    }

    /** A golden one has just done somebody some good. */
    static void give(Entity friend, int ticks) {
        if (friend instanceof ElectrumMob electrum) electrum.surge().begin(ticks);
    }

    private void begin(int ticks) {
        if (this.mob instanceof MetalFlicker flicker && flicker.isDoused()) return;
        if (!this.isOn()) this.mob.playSound(Content.ELECTRUM_CHARGE.get(), 0.7F, 1.5F);
        this.left = Math.max(this.left, ticks);
        this.mob.getEntityData().set(this.data, true);
    }

    public boolean isOn() {
        return this.mob.getEntityData().get(this.data);
    }

    /** How much harder its lightning hits. */
    float boost() {
        return this.isOn() ? BOOST : 1;
    }

    /** Has to run in every tick, on both sides. */
    void tick() {
        if (this.mob.level().isClientSide) {
            this.shown.tick(this.isOn() ? 1 : 0);
            return;
        }
        if (!this.isOn()) return;
        if (--this.left <= 0 || this.mob instanceof MetalFlicker flicker && flicker.isDoused()) {
            this.left = 0;
            this.mob.getEntityData().set(this.data, false);
        }
    }

    /** Somebody has hit it. */
    void strikeBack(DamageSource source) {
        if (!this.isOn() || !(this.mob.level() instanceof ServerLevel level) || !(source.getDirectEntity() instanceof LivingEntity wielder) || wielder != source.getEntity()) return;
        if (wielder == this.mob || !wielder.getMainHandItem().is(Content.MAGNETIC_ITEMS) || Bond.befriends(this.mob, wielder)) return;
        Vec3 from = Combat.center(this.mob), to = wielder.position().add(0, wielder.getBbHeight() * 0.62, 0);
        ((ElectrumMob) this.mob).discharge(level, from, to, 1, 4, 5);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 14, 0.15, 0.2, 0.15, 0.3);
        level.playSound(null, to.x, to.y, to.z, Content.ELECTRUM_ZAP.get(), this.mob.getSoundSource(), 1.2F, 1.15F + this.mob.getRandom().nextFloat() * 0.1F);
        wielder.hurt(this.mob.damageSources().source(Content.SHOCK, this.mob), DAMAGE);
    }

    /** From 0 to 1, how much of that one can see. */
    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }
}

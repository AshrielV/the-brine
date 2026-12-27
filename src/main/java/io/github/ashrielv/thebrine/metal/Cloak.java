package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What one of electrum shares with the silver one that stays with it: as long as nobody sees that one, nobody sees the other either. */
public final class Cloak {
    /** Ticks until it has faded and does not have to be drawn at all. */
    private static final int FADED = 10;

    private final Mob mob;
    private final EntityDataAccessor<Boolean> data;
    @Nullable
    private Tandem silver;
    private int veiled;
    private boolean invisible;
    /** On clients. */
    private final Fade shown = new Fade(0.1F, 1);

    <T extends Mob & ElectrumMob> Cloak(T mob, EntityDataAccessor<Boolean> data) {
        this.mob = mob;
        this.data = data;
    }

    /** Whether there is no silver one with it yet. */
    boolean isFree() {
        return this.silver == null || !this.silver.isWith(this.mob);
    }

    void join(Tandem silver) {
        this.silver = silver;
    }

    /** The silver one, if there is a tether between them. */
    @Nullable
    private Tandem tied() {
        return this.isFree() || !this.silver.isTied() ? null : this.silver;
    }

    /** Whether there is a tether to a silver one right now. */
    boolean isTied() {
        return this.tied() != null;
    }

    public boolean isVeiled() {
        return this.mob.getEntityData().get(this.data);
    }

    private void set(boolean veiled) {
        if (veiled != this.isVeiled()) this.mob.getEntityData().set(this.data, veiled);
    }

    /** Has to run in every tick, on both sides. */
    void tick() {
        if (this.mob.level().isClientSide) {
            this.shown.tick(this.isVeiled() && this.mob.isAlive() ? 0 : 1);
            return;
        }
        Tandem silver = this.mob.isAlive() ? this.tied() : null;
        this.set(silver != null && silver.isVeiled());
        this.veiled = this.isVeiled() ? this.veiled + 1 : 0;
        boolean hide = this.veiled > FADED;
        if (hide) this.mob.setInvisible(true);
        else if (this.invisible) this.mob.setInvisible(this.mob.hasEffect(MobEffects.INVISIBILITY));
        this.invisible = hide;
    }

    /** It is about to be somewhere else. That startles some silver ones out of sight, and it along with them. */
    void beginJump() {
        Tandem silver = this.tied();
        if (silver != null) this.startle(silver);
    }

    private void startle(Tandem silver) {
        silver.startle();
        this.set(silver.isVeiled());
    }

    /** It is somewhere else now, and so is the silver one. Call this before it goes. */
    void jump(Vec3 to) {
        Tandem silver = this.tied();
        if (silver == null) return;
        // They may only have met after it began to leave.
        this.startle(silver);
        silver.jump(to);
    }

    float shown(float partialTick) {
        return this.shown.get(partialTick);
    }
}

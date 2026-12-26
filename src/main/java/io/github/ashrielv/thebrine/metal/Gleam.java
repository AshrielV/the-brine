package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.world.entity.LivingEntity;

/** What shows that a nickel one has shrugged off an effect: a shine that slides over all of it, and a bright ping. */
public final class Gleam {
    /** How long the shine takes to get from one side to the other. */
    public static final int TICKS = 15;
    /** Told to clients when it begins. */
    static final byte EVENT = 101;
    /** Ticks until it does that again, and until then if it stands in a cloud that never stops trying. */
    private static final int AGAIN = 16, LASTING = 70, PAUSE = 12;
    private final LivingEntity mob;
    private int shown = -LASTING, tried = -LASTING;
    /** On clients. */
    private int since = -LASTING;

    Gleam(LivingEntity mob) {
        this.mob = mob;
    }

    /** Something has just tried to have an effect on it. */
    void show() {
        if (this.mob.level().isClientSide || !this.mob.isAlive()) return;
        int now = this.mob.tickCount;
        boolean lasting = now != this.tried && now - this.tried < PAUSE;
        this.tried = now;
        if (now - this.shown < (lasting ? LASTING : AGAIN)) return;
        this.shown = now;
        this.mob.level().broadcastEntityEvent(this.mob, EVENT);
        this.mob.playSound(Content.NICKEL_PING.get(), 1.2F, 0.97F + this.mob.getRandom().nextFloat() * 0.06F);
    }

    void begin() {
        this.since = this.mob.tickCount;
    }

    /** How far the shine has got, from 0 to 1, or -1 if there is none. Only clients know. */
    public float progress(float partialTick) {
        float ticks = this.mob.tickCount - this.since + partialTick;
        return ticks < 0 || ticks >= TICKS ? -1 : ticks / TICKS;
    }
}

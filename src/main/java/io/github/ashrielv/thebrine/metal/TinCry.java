package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A shriek that leaves the nozzle as a cone, which makes everybody in there weak, and slow as well if it is fueled. Walls do not stop it. It starts over every few seconds as long as there is a signal. */
public final class TinCry extends PrismPower {
    public static final double RANGE = 64, FUELED_RANGE = 128;
    /** How much wider the cone gets with each block. */
    public static final double SPREAD = 0.3;
    /** For how many ticks one can hear it, and when it starts over. */
    public static final int LENGTH = 28;
    private static final int PERIOD = 160, LASTING = 200, STEP = 7;

    private boolean everyone, strong;
    private int rest;

    public TinCry(Pylon pylon) {
        super(pylon);
    }

    /** In blocks. */
    public double range() {
        return (this.strong ? FUELED_RANGE : RANGE) * this.swell();
    }

    /** How many levels more than usual its effects have: another one each time that there are twice as many of them. */
    private int more() {
        return Math.min(Mth.log2(this.might()), 3);
    }

    /** @param everyone whether it is not only for monsters */
    public void setEveryone(boolean everyone) {
        this.everyone = everyone;
    }

    @Override
    public int left() {
        return Math.max(this.soon(this.rest), this.ticks < 0 ? 0 : LENGTH - this.ticks);
    }

    /** It always screams to the end, no matter how many of them there are. */
    @Override
    public int whole() {
        return Math.max(this.soon(PERIOD), LENGTH);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0);
        TinBlaze self = this.self(level, TinBlaze.class, mouth);
        if (self == null) return false;
        this.rest = Math.max(this.rest - this.pace(), 0);
        if (this.ticks < 0 && this.isSignaled() && this.rest <= 0) {
            this.ticks = 0;
            this.rest = PERIOD;
            this.strong = fueled;
            this.spread();
            play(level, mouth, Content.TIN_SHRIEK.get(), fueled ? 6 : 4, fueled ? 0.85F : 1);
        }
        if (this.ticks < 0) return true;
        if (this.ticks % STEP == 0) this.weaken(level, self, mouth);
        if (++this.ticks < LENGTH) return true;
        this.ticks = -1;
        this.spread();
        return true;
    }

    private void weaken(ServerLevel level, TinBlaze self, Vec3 mouth) {
        Vec3 aim = this.aim(level);
        // It needs a moment to get to the end.
        double range = this.range() * Math.min((this.ticks + STEP) / (LENGTH - 2.0 * STEP), 1), wide = range * SPREAD + 1;
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth.add(aim.scale(range))).inflate(wide))) {
            if (!this.isAfter(self, one)) continue;
            Vec3 way = Combat.center(one).subtract(mouth);
            double along = way.dot(aim), off = way.subtract(aim.scale(along)).length();
            if (along < -1 || along > range || off > Math.max(along, 0) * SPREAD + 0.7 + one.getBbWidth() / 2) continue;
            one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, LASTING, (this.strong ? 1 : 0) + this.more()), self);
            if (this.strong) one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LASTING, 1 + this.more()), self);
        }
    }

    private boolean isAfter(TinBlaze self, LivingEntity one) {
        if (one == self || !one.isAlive() || one.isSpectator() || Bond.protects(self, one)) return false;
        return this.everyone ? !(one instanceof Player player && player.isCreative()) : Turret.isHostile(one);
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.rest = 0;
        return super.pause(level, free);
    }

    // Looks

    /** Whether it reaches twice as far. */
    public boolean isStrong() {
        return this.strong;
    }

    /** Clients keep on counting until nothing of it is left. */
    private float shown = -1;

    public float shown(float partialTick) {
        return this.shown < 0 ? -1 : this.shown + partialTick;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeBoolean(this.strong);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        int before = this.ticks;
        this.readTicks(buffer);
        this.strong = buffer.readBoolean();
        if (this.ticks >= 0 && before < 0) this.shown = this.ticks;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks++;
        if (this.shown >= 0 && ++this.shown > LENGTH + 12) this.shown = -1;
    }

    @Override
    public AABB extent() {
        if (this.shown < 0) return super.extent();
        double range = this.range(), wide = range * SPREAD + 1;
        return this.mount().box(new AABB(0.5 - wide, 0, 0.5 - wide, 0.5 + wide, 3 + range, 0.5 + wide));
    }

    /** From 0 to 1, how much it is shaken by that. */
    public float shake(float partialTick) {
        float t = this.shown(partialTick);
        return t < 0 ? 0 : Math.min(t / 3, 1) * (1 - Mth.clamp((t - LENGTH + 6) / 10, 0, 1));
    }
}

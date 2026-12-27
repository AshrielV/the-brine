package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** The guard of mithril: whatever somebody strikes or shoots at it with is beaten aside, from any side. Only a weapon that breaks shields gets through, and breaks it for a while. */
public final class MithrilGuard {
    /** Ticks until a broken guard is up again. That is how long the sound of it lasts. */
    public static final int BROKEN = 100;
    private static final int LONG_AGO = 1000, BEARINGS = 256;

    private final Mob mob;
    /** Whether it is broken, where the last blow came from, and how many there have been, so that clients notice the next one. */
    private final EntityDataAccessor<Integer> key;
    private final Fade slack = new Fade(0.2F, 0);
    private int seen, left;
    /** Ticks since it was broken or came back, and since the last blow. */
    private int since = LONG_AGO, struck = LONG_AGO;
    @Nullable
    private Projectile last;

    MithrilGuard(Mob mob, EntityDataAccessor<Integer> key) {
        this.mob = mob;
        this.key = key;
    }

    private int state() {
        return this.mob.getEntityData().get(this.key);
    }

    private void set(int state) {
        this.mob.getEntityData().set(this.key, state);
        this.check();
    }

    /** Something may have changed. */
    void check() {
        int now = this.state();
        if (now == this.seen) return;
        // What happened before this player came here is not news.
        if (!this.mob.level().isClientSide || this.mob.tickCount > 0) {
            if ((now & 1) != (this.seen & 1)) this.since = 0;
            if (now >> 1 != this.seen >> 1) this.struck = 0;
        }
        this.seen = now;
    }

    void tick() {
        this.since++;
        this.struck++;
        this.slack.tick(this.isBroken() ? 1 : 0);
        if (this.mob.level() instanceof ServerLevel level && this.isBroken() && --this.left <= 0) this.mend(level);
    }

    public boolean isBroken() {
        return (this.state() & 1) != 0;
    }

    // Blows

    /** Whether this is something that one can beat aside. Magic, fire and blasts are not, and neither are the thorns on what somebody wears. */
    static boolean covers(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.THORNS)) return false;
        return direct instanceof Projectile || !source.is(Content.SCORCH);
    }

    static boolean isBrokenBy(DamageSource source) {
        return source.getDirectEntity() instanceof LivingEntity attacker && attacker.canDisableShield();
    }

    /** It beats aside what comes from there. */
    void beat(ServerLevel level, Vec3 from) {
        Vec3 way = from.subtract(this.mob.position());
        double around = Mth.atan2(way.z, way.x);
        int bearing = Mth.floor(around / Mth.TWO_PI * BEARINGS) & BEARINGS - 1, count = (this.state() >> 9) + 1 & 0xFFFF;
        this.set(this.state() & 1 | bearing << 1 | count << 9);
        Vec3 at = this.contact(from.y);
        this.mob.playSound(Content.MITHRIL_PARRY.get(), 1.2F, 0.96F + this.mob.getRandom().nextFloat() * 0.08F);
        level.sendParticles(Glint.spark(Metal.MITHRIL, 1), at.x, at.y, at.z, 9, 0.05, 0.05, 0.05, 0.22);
        level.sendParticles(Glint.glow(Metal.MITHRIL, 0.8F), at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.05);
    }

    /** Where the blow met the rod. */
    private Vec3 contact(double height) {
        float around = this.bearing(), reach = this.mob.getBbWidth() / 2 + 0.25F;
        return new Vec3(this.mob.getX() + Mth.cos(around) * reach, Mth.clamp(height, this.mob.getY(0.45), this.mob.getY(0.85)), this.mob.getZ() + Mth.sin(around) * reach);
    }

    /** For {@link Entity#deflection}: sends back what hits it, or returns null if that is not for the guard to stop. */
    @Nullable
    ProjectileDeflection deflect(Projectile shot) {
        if (!((MithrilMob) this.mob).isGuarding() || !Combat.isThreat(this.mob, shot)) return null;
        if (this.mob.level() instanceof ServerLevel level && shot != this.last) {
            this.last = shot;
            this.beat(level, shot.position().subtract(shot.getDeltaMovement()));
        }
        return ProjectileDeflection.REVERSE;
    }

    /** Somebody has got through. */
    void shatter(ServerLevel level) {
        if (this.isBroken()) return;
        this.left = BROKEN;
        this.set(this.state() | 1);
        // Bound to the mob, so that it ends with that.
        level.playSound(null, this.mob, Content.MITHRIL_BROKEN.get(), this.mob.getSoundSource(), 1.8F, 1);
        Vec3 at = Combat.center(this.mob);
        level.sendParticles(Glint.spark(Metal.MITHRIL, 1.2F), at.x, at.y, at.z, 26, 0.15, 0.2, 0.15, 0.34);
        level.sendParticles(Glint.glow(Metal.MITHRIL, 1.5F), at.x, at.y, at.z, 6, 0.15, 0.2, 0.15, 0.1);
    }

    private void mend(ServerLevel level) {
        this.set(this.state() & ~1);
        this.mob.playSound(Content.MITHRIL_RESTORED.get(), 1.2F, 1);
        Vec3 at = Combat.center(this.mob);
        level.sendParticles(Glint.glow(Metal.MITHRIL, 1), at.x, at.y, at.z, 12, 0.3, 0.4, 0.3, 0.03);
    }

    // For the looks

    /** Which way the last blow came from, counted like atan2(z, x), in radians. */
    public float bearing() {
        return ((this.state() >> 1 & BEARINGS - 1) + 0.5F) / BEARINGS * Mth.TWO_PI;
    }

    /** Ticks since the last blow. */
    public float struck(float partialTick) {
        return this.struck + partialTick;
    }

    /** Ticks since it was broken, or since it came back. */
    public float since(float partialTick) {
        return this.since + partialTick;
    }

    /** How far its rods hang down, from 0 to 1. */
    public float slack(float partialTick) {
        return this.slack.get(partialTick);
    }

    float shine(float partialTick) {
        float ticks = this.since(partialTick);
        return this.isBroken() || ticks >= Gleam.TICKS ? -1 : ticks / Gleam.TICKS;
    }

    void save(CompoundTag tag) {
        if (this.isBroken()) tag.putInt("GuardBroken", this.left);
    }

    void load(CompoundTag tag) {
        this.left = tag.getInt("GuardBroken");
        this.set(this.left > 0 ? 1 : 0);
    }
}

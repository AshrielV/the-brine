package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** The green that grows on a copper one under water and slows it down, until it falls to pieces. In the air its fire slowly burns it off again. */
final class Patina {
    /** Ticks under water until it is green all over. */
    static final int FULL = 6000;
    /** How much of it each tick in the air, and each tick in something molten, takes off. */
    private static final int BURNS_OFF = 2, MELTS_OFF = 40;
    /** How much an axe takes off at once. */
    private static final int SCRAPE = FULL / 4;
    private static final double SLOWEST = -0.7;
    /** Ticks after which it stops to wait for solid ground. */
    private static final int SINKS = 200;

    private final Mob mob;
    private final Moves moves;
    /** In percent. */
    private final EntityDataAccessor<Integer> key;
    private int ticks;
    /** Whether somebody has waxed it. Then it stays just as green as it is, in water, air and fire. */
    private boolean waxed;

    Patina(Mob mob, Moves moves, EntityDataAccessor<Integer> key) {
        this.mob = mob;
        this.moves = moves;
        this.key = key;
    }

    /**
     * @param bathing whether it is in lava or molten metal
     * @param burning whether it has a fire that could burn the green off
     */
    void tick(ServerLevel level, boolean bathing, boolean burning) {
        if (this.moves.is(Move.COLLAPSE)) this.collapse(level);
        else if (this.moves.is(Move.AWAKEN)) this.awaken();
        else if (this.waxed) return;
        else if (this.mob.isUnderWater()) this.set(this.ticks + 1);
        else if (bathing) this.set(this.ticks - MELTS_OFF);
        else if (burning) this.set(this.ticks - BURNS_OFF);
        if (this.ticks < FULL || this.moves.is(Move.COLLAPSE) || this.moves.is(Move.AWAKEN)) return;
        this.mob.setTarget(null);
        this.mob.getNavigation().stop();
        this.mob.stopRiding();
        this.mob.dropLeash(true, true);
        this.moves.start(Move.COLLAPSE);
    }

    boolean isWaxed() {
        return this.waxed;
    }

    void wax(boolean waxed) {
        this.waxed = waxed;
    }

    /** Takes off the wax first, and then some of the green. */
    void scrape() {
        if (this.waxed) this.waxed = false;
        else this.set(this.ticks - SCRAPE);
    }

    void set(int ticks) {
        this.ticks = Mth.clamp(ticks, 0, FULL);
        int percent = this.ticks * 100 / FULL;
        if (percent == this.mob.getEntityData().get(this.key)) return;
        this.mob.getEntityData().set(this.key, percent);
        AttributeInstance speed = this.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.addOrUpdateTransientModifier(new AttributeModifier(TheBrine.id("oxidized"), SLOWEST * this.share(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** What to save. One that has just been scraped clean is clean. */
    int ticks() {
        return this.moves.is(Move.AWAKEN) ? 0 : this.ticks;
    }

    /** From 0 for bright copper to 1 for green all over. */
    float share() {
        return this.mob.getEntityData().get(this.key) / 100F;
    }

    /** First it goes down to the ground, turning to where the pile will face, then it loses one rod after the other. */
    private void collapse(ServerLevel level) {
        this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), Direction.fromYRot(this.mob.getYRot()).toYRot(), 6));
        Vec3 off = this.mob.blockPosition().getBottomCenter().subtract(this.mob.position());
        this.mob.setDeltaMovement(off.x * 0.2, this.mob.getDeltaMovement().y, off.z * 0.2);
        int now = this.moves.ticks();
        if (this.moves.phase() == 0) {
            if (now == 1) this.mob.playSound(Content.COPPER_GROAN.get(), 1, 1);
            if (now > 20 && this.mob.onGround() || now > SINKS) this.moves.nextPhase();
        } else if (now >= CopperMob.FALL) {
            if (now == CopperMob.FALL && !OxidizedPile.leave(level, this.mob) || now >= CopperMob.FALL + CopperMob.LINGER) this.mob.discard();
        }
        else if (now % 5 == 4 && now < 36) this.mob.playSound(Content.COPPER_CLATTER.get(), 0.8F, 0.8F + this.mob.getRandom().nextFloat() * 0.5F);
    }

    private void awaken() {
        int now = this.moves.ticks();
        this.set(FULL - FULL * now / (CopperMob.RISE - 8));
        if (now % 5 == 1 && now < 32) this.mob.playSound(Content.COPPER_CLATTER.get(), 0.6F, 0.9F + now * 0.02F);
        if (now >= CopperMob.RISE) this.moves.end();
    }

    /** It cannot do anything, not even swim. */
    void drift() {
        Vec3 movement = this.mob.getDeltaMovement();
        this.mob.setDeltaMovement(movement.x * 0.8, Math.max(movement.y - 0.03, this.mob.isInWater() ? -0.12 : -0.8), movement.z * 0.8);
    }
}

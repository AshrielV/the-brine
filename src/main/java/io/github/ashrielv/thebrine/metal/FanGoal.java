package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import javax.annotation.Nullable;

/** Iron ones attend to an invar blaze that makes forgelings, and fan its fire. That goes on until it has all that it can have. */
final class FanGoal<T extends PathfinderMob & MetalMob> extends Goal {
    /** How far it sees one, how close it gets, and how far a tamed one strays from its owner. */
    private static final double SIGHT = 14, NEAR = 1.7, FAR = 2.9, LEASH = 9;
    private static final int PATIENCE = 60;

    private final T mob;
    @Nullable
    private InvarBlaze smith;
    private int wait, bored, quiet;

    FanGoal(T mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    private boolean isAtLeisure() {
        LivingEntity target = this.mob.getTarget();
        if (target != null && target.isAlive() || this.mob.isPassenger() || this.mob.isInWaterRainOrBubble()) return false;
        return !(this.mob instanceof MetalFlicker flicker) || !flicker.isDoused() && !flicker.wantsToFlee() && !flicker.isFrightened();
    }

    private boolean stays() {
        Bond bond = Bond.of(this.mob);
        return bond != null && bond.order() == Bond.Order.STAY;
    }

    /** Whether it may help this one. */
    private boolean isOurs(InvarBlaze smith) {
        Bond bond = Bond.of(this.mob);
        if (!smith.isAlive() || smith.getTarget() == this.mob || !smith.hasRoomFor(this.mob)) return false;
        if (bond == null) return Bond.of(smith) == null;
        if (!Bond.befriends(this.mob, smith)) return false;
        return switch (bond.order()) {
            case STAY -> this.mob.distanceTo(smith) < FAR + 0.6;
            case FOLLOW -> (Object) Bond.owner(this.mob) instanceof Player owner && owner.distanceTo(smith) < LEASH;
            default -> this.mob.isWithinRestriction(smith.blockPosition());
        };
    }

    @Override
    public boolean canUse() {
        if (--this.wait > 0) return false;
        this.wait = this.adjustedTickDelay(20);
        if (!this.isAtLeisure() || !this.mob.moves().idle()) return false;
        this.smith = this.mob.level().getEntitiesOfClass(InvarBlaze.class, this.mob.getBoundingBox().inflate(SIGHT, 5, SIGHT), smith -> smith.needsFire() && this.isOurs(smith) && this.mob.hasLineOfSight(smith))
                .stream().min(Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
        return this.smith != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.smith != null && this.isAtLeisure() && this.bored < PATIENCE && this.isOurs(this.smith);
    }

    @Override
    public void start() {
        this.bored = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        InvarBlaze smith = this.smith;
        this.bored = smith.needsFire() ? 0 : this.bored + 1;
        this.mob.getLookControl().setLookAt(smith.getX(), smith.getY() + 0.7, smith.getZ(), 30, 60);
        Vec3 away = this.mob.position().subtract(smith.position());
        double distance = away.horizontalDistance();
        boolean sees = this.mob.getSensing().hasLineOfSight(smith), there = sees && distance < FAR + 0.6 && Math.abs(away.y) < 2;
        smith.attend(this.mob, there);
        if (this.stays()) this.mob.getNavigation().stop();
        else Footwork.hold(this.mob, smith, distance, sees, NEAR, FAR, 0.9, this.aside(smith, away));
        this.quiet = there && smith.isStoking() ? 0 : this.quiet + 1;
        if (this.quiet == 0 && this.mob.moves().idle()) this.mob.moves().start(Move.FAN);
        // Not for the moment between two of them.
        if (this.quiet > 10) Fan.fold(this.mob);
    }

    /** Which way it has to move so that they do not all stand in the same place. */
    private double aside(InvarBlaze smith, Vec3 away) {
        double own = Math.atan2(away.z, away.x), side = 0, closest = 1.7;
        for (PathfinderMob other : smith.helpers()) {
            if (other == this.mob) continue;
            Vec3 theirs = other.position().subtract(smith.position());
            double off = Mth.wrapDegrees((own - Math.atan2(theirs.z, theirs.x)) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            if (Math.abs(off) >= closest) continue;
            closest = Math.abs(off);
            side = off < 0 || off == 0 && this.mob.getId() < other.getId() ? -0.45 : 0.45;
        }
        return side;
    }

    @Override
    public void stop() {
        if (this.smith != null) this.smith.dismiss(this.mob);
        this.smith = null;
        this.wait = this.adjustedTickDelay(20);
        this.mob.getNavigation().stop();
        if (this.mob.moves().is(Move.FAN)) this.mob.moves().end();
    }
}

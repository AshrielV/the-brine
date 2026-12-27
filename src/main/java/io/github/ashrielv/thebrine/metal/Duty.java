package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Whom a copper one works for. Up to two of them guard a bronze blaze: they stay close to it and go for whoever threatens it. The others
 * take orders from a bronze Flicker: they go for its target and stand all around that.
 */
public final class Duty {
    /** How far it looks for a blaze, from how far away it gives that up, and how far from the blaze it fights. */
    private static final double SEARCH = 24, LOST = 44, LEASH = 9;
    /** Where it stands in front of the blaze, and how far away from that it may be while nothing happens. */
    private static final double POST = 3, APART = 5.5, CLOSE = 3.2;
    /** How far the word of a Flicker carries. */
    private static final double ORDERS = 18;
    private static final int GRUDGE = 100;

    private final PathfinderMob mob;
    private final CopperMob copper;
    /** How far away from somebody it stands to kick them. */
    private final double reach;
    @Nullable
    private BronzeBlaze ward;
    @Nullable
    private BronzeFlicker leader;
    private int place, size = 1;

    <T extends PathfinderMob & CopperMob> Duty(T mob, double reach) {
        this.mob = mob;
        this.copper = mob;
        this.reach = reach;
    }

    /** The blaze that it guards. */
    @Nullable
    public BronzeBlaze ward() {
        return this.ward;
    }

    /** The Flicker that it listens to. */
    @Nullable
    public BronzeFlicker leader() {
        return this.leader;
    }

    /** Whether it has no time to look after its owner. */
    public boolean isBusy() {
        return this.ward != null || this.leader != null;
    }

    private boolean isFree() {
        if (!this.mob.isAlive() || this.copper.isStiff() || this.copper.isTooBusyToFight() || Bond.stays(this.mob)) return false;
        return !(this.mob instanceof MetalFlicker flicker && flicker.isDoused());
    }

    /** One that follows its owner only helps those that are with them. */
    private boolean isNearOwner(Mob other) {
        Bond bond = Bond.of(this.mob);
        if (bond == null || bond.order() != Bond.Order.FOLLOW) return true;
        Player owner = Bond.owner(this.mob);
        return owner != null && owner.distanceTo(other) < ORDERS;
    }

    private boolean serves(@Nullable Mob other, double range) {
        return other != null && other.isAlive() && !other.isRemoved() && other.level() == this.mob.level() && this.mob.distanceTo(other) < range && Allies.areAllies(this.mob, other) && this.isNearOwner(other);
    }

    private static boolean isTarget(BronzeFlicker flicker) {
        return flicker.getTarget() != null && flicker.getTarget().isAlive() && !flicker.isDoused();
    }

    /** Has to run in every tick on the server. */
    void tick(ServerLevel level) {
        if ((this.mob.tickCount + this.mob.getId()) % 5 != 0) return;
        boolean free = this.isFree();
        if (this.ward != null && (!free || !this.serves(this.ward, LOST) || !this.ward.isGuardedBy(this.mob))) {
            this.ward.dismiss(this.mob);
            this.ward = null;
        }
        if (this.ward == null && free) {
            this.ward = level.getEntitiesOfClass(BronzeBlaze.class, this.mob.getBoundingBox().inflate(SEARCH), blaze -> blaze.wants(this.mob) && this.serves(blaze, SEARCH))
                    .stream().min(Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
            if (this.ward != null) this.ward.admit(this.mob);
        }
        if (this.ward != null) {
            this.leader = null;
            LivingEntity threat = this.threat(level);
            if (threat != null) this.attack(threat);
            return;
        }
        if (!free || !this.serves(this.leader, ORDERS * 1.4) || !isTarget(this.leader)) this.leader = null;
        if (this.leader == null && free) this.leader = level.getEntitiesOfClass(BronzeFlicker.class, this.mob.getBoundingBox().inflate(ORDERS), flicker -> isTarget(flicker) && this.serves(flicker, ORDERS))
                .stream().min(Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
        if (this.leader == null) return;
        this.attack(this.leader.getTarget());
        // Everybody gets a part of the circle, and one is for the Flicker.
        List<Mob> squad = level.getEntitiesOfClass(Mob.class, this.leader.getBoundingBox().inflate(ORDERS * 1.4), other -> other instanceof CopperMob one && one.duty().leader == this.leader && other.isAlive())
                .stream().sorted(Comparator.comparingInt(Mob::getId)).toList();
        this.place = Math.max(0, squad.indexOf(this.mob));
        this.size = Math.max(1, squad.size());
    }

    private void attack(LivingEntity target) {
        if (target != this.mob.getTarget() && this.mob.canAttack(target) && !Combat.spares(this.mob, target)) this.mob.setTarget(target);
    }

    /** Whoever the blaze has to be kept safe from. */
    @Nullable
    private LivingEntity threat(ServerLevel level) {
        LivingEntity attacker = this.ward.getLastHurtByMob();
        if (attacker != null && attacker.isAlive() && this.ward.tickCount - this.ward.getLastHurtByMobTimestamp() < GRUDGE && this.ward.distanceTo(attacker) < LEASH * 2 && BronzeFlicker.isEnemy(this.ward, attacker)) return attacker;
        LivingEntity near = level.getEntitiesOfClass(LivingEntity.class, this.ward.getBoundingBox().inflate(LEASH), other -> BronzeFlicker.isEnemy(this.ward, other))
                .stream().min(Comparator.comparingDouble(this.ward::distanceToSqr)).orElse(null);
        return near != null ? near : this.ward.getTarget();
    }

    // Moving

    /** Goes to where it has to be in a fight. Returns false if it may go wherever it likes. */
    boolean steer(LivingEntity target) {
        if (this.ward != null) {
            if (this.ward.distanceTo(target) < LEASH && this.ward.distanceTo(this.mob) < LEASH) return false;
            // In between the two, one a bit to the left and one a bit to the right.
            Vec3 way = target.position().subtract(this.ward.position()).multiply(1, 0, 1).normalize();
            this.go(this.ward.position().add(way.yRot(this.ward.isFirstGuard(this.mob) ? 0.6F : -0.6F).scale(POST)), 1.2);
            return true;
        }
        if (this.leader == null || target != this.leader.getTarget()) return false;
        Vec3 middle = target.position(), from = this.leader.position().subtract(middle), own = this.mob.position().subtract(middle);
        double now = Mth.atan2(own.z, own.x), wish = Mth.atan2(from.z, from.x) + Math.PI * 2 * (this.place + 1) / (this.size + 1), turn = wish - now;
        turn -= Math.PI * 2 * Math.rint(turn / (Math.PI * 2));
        // Around them and not through them.
        double at = now + Mth.clamp(turn, -0.8, 0.8), radius = this.reach + target.getBbWidth() / 2;
        this.go(middle.add(Math.cos(at) * radius, 0, Math.sin(at) * radius), 1.25);
        return true;
    }

    private void go(Vec3 to, double speed) {
        Vec3 way = to.subtract(this.mob.position()).multiply(1, 0, 1);
        double far = way.length();
        if (far < 0.3) this.mob.getNavigation().stop();
        else if (far < 8 && Combat.isClear(this.mob, Combat.center(this.mob), Combat.center(this.mob).add(way))) this.copper.glide(way.scale(1 / far), speed * Math.min(1, far));
        else if (this.mob.tickCount % 10 == 0 || this.mob.getNavigation().isDone()) this.mob.getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    /** Stays with the blaze while there is nobody to fight. */
    Goal goal() {
        return new Goal() {
            {
                this.setFlags(EnumSet.of(Flag.MOVE));
            }

            private boolean isFarther(double distance) {
                return Duty.this.ward != null && Duty.this.mob.getTarget() == null && Duty.this.mob.distanceTo(Duty.this.ward) > distance;
            }

            @Override
            public boolean canUse() {
                return this.isFarther(APART);
            }

            @Override
            public boolean canContinueToUse() {
                return this.isFarther(CLOSE);
            }

            @Override
            public void tick() {
                if (Duty.this.ward != null && (Duty.this.mob.tickCount % 5 == 0 || Duty.this.mob.getNavigation().isDone())) Duty.this.mob.getNavigation().moveTo(Duty.this.ward, 1.1);
            }

            @Override
            public void stop() {
                Duty.this.mob.getNavigation().stop();
            }
        };
    }
}

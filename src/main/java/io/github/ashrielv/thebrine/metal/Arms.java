package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Comparator;
import java.util.function.IntConsumer;

/**
 * Those rods of a nickel one that it sends far away on magnetic tethers, which are blue as long as they push and red when they pull. Somebody
 * with a shield gets them from opposite sides at once. A few good blows against them, and it takes them back, spins around once to pull itself
 * together, and starts over. A Flicker has two of them and always fights like that, a blaze has three and only does it with nothing to throw.
 */
public final class Arms {
    /** The colors of the tethers. */
    public static final int PUSH = 0x3A4BFF, PULL = 0xFF2E2E;
    /** Ticks until it lets go of the first rod, ticks until the last one follows, and how long the spin takes. */
    public static final int LAUNCH = 10, LAST = 24, SPIN = 24;
    /** The phases of what it does: it takes aim, holds the rods out there, takes them back, and spins. */
    public static final int AIM = 0, HOLD = 1, TAKE_BACK = 2, RESET = 3;
    /** How far away somebody may be for it to begin, and between which two it keeps away from them. */
    static final double RANGE = 24, NEAR = 11, FAR = 19;
    /** How far away they may be before it gives up. */
    private static final double TOO_FAR = 30;
    /** How far from somebody the rods wait for their turn, and how far apart, for the one on the right, the one on the left, and the one between them. */
    private static final double STATION = 2.5;
    private static final double[] SPREAD = {1.05, -1.05, 0};
    /** How much its rods can take before it needs a break, for each that it has. */
    private static final float LIMIT = 4.5F;
    /** Ticks between the blows of one rod, and between those of one and of the next. */
    private static final int COOL = 26, APART = 12;
    /** For how long it remembers that somebody has held up a shield, and that it does not see them. */
    private static final int WARY = 50, PATIENCE = 40;
    /** How far it reaches for the fields of force of its friends, how often it looks for one, and for how long it does not after somebody has knocked a rod off one. */
    private static final double HELP = 21;
    private static final int LOOK = 5, TIRED = 70;
    /** For how long one with only two arms has no time for others after somebody has hit it. */
    private static final int DEFENDS = 200;

    /** A rod while it is out there. */
    private static final class Arm {
        @Nullable
        private NickelRod rod;
        /** Where it waits, as an angle around the target. */
        private double angle;
        private int cool, tired;
        /** Whether it is busy with a field of force. */
        private boolean helps;

        private boolean isOut() {
            return this.rod != null && !this.rod.isRemoved();
        }
    }

    private final Mob mob;
    private final Moves moves;
    /** One bit for each that is somewhere else than in its circle. */
    private final EntityDataAccessor<Byte> data;
    private final IntConsumer rest;
    private final Runnable jolt;
    /** Which of its rods they are. */
    private final int[] rods;
    private final Arm[] arms;
    private int lost, wary, apart, defends;
    private float strain;
    private boolean shaken;
    /** On clients. */
    private final Rods.Arrival[] arrivals;
    private final NickelRod[] seen;

    <T extends Mob & NickelMob> Arms(T mob, EntityDataAccessor<Byte> data, IntConsumer rest, Runnable jolt, int... rods) {
        this.mob = mob;
        this.moves = mob.moves();
        this.data = data;
        this.rest = rest;
        this.jolt = jolt;
        this.rods = rods;
        this.arms = new Arm[rods.length];
        for (int i = 0; i < rods.length; i++) this.arms[i] = new Arm();
        this.arrivals = new Rods.Arrival[rods.length];
        this.seen = new NickelRod[rods.length];
    }

    public Mob mob() {
        return this.mob;
    }

    public int count() {
        return this.rods.length;
    }

    /** Its place in the circle. */
    public int rod(int arm) {
        return this.rods[arm];
    }

    /** Whether this arm is somewhere else than in its circle. */
    public boolean isOut(int arm) {
        return (this.mob.getEntityData().get(this.data) >> arm & 1) != 0;
    }

    private void setOut(int arm, boolean out) {
        int bits = this.mob.getEntityData().get(this.data);
        this.mob.getEntityData().set(this.data, (byte) (out ? bits | 1 << arm : bits & ~(1 << arm)));
    }

    // Fighting

    /** Has to run in every tick of a fight, also while it does something else. */
    void consider(LivingEntity target, double distance, boolean sees) {
        this.lost = sees && distance < TOO_FAR ? 0 : this.lost + 1;
        this.wary = isGuarded(target) ? WARY : this.wary - 1;
    }

    /** Whether it is busy with pulling itself together. */
    boolean isResetting() {
        return this.moves.is(Move.REACH) && this.moves.phase() == RESET;
    }

    /** Whether a blow from the front would be for nothing. */
    private static boolean isGuarded(LivingEntity target) {
        ItemStack held = target.getUseItem();
        return target.isBlocking() || target.isUsingItem() && held.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    void perform(ServerLevel level, int ticks) {
        LivingEntity target = this.mob.getTarget();
        switch (this.moves.phase()) {
            case AIM -> {
                if (target == null) this.rest.accept(5);
                else if (ticks == 1) this.mob.playSound(Content.NICKEL_CHARGE.get(), 0.7F, 1);
                else if (ticks >= LAUNCH) {
                    this.strain = 0;
                    this.shaken = false;
                    // Against a shield it takes all of them.
                    for (int i = 0, sent = 0; i < this.arms.length; i++) {
                        if (this.isOut(i) || sent > 0 && this.wary <= 0) continue;
                        this.launch(level, i, target);
                        sent++;
                    }
                    this.moves.nextPhase();
                }
            }
            case HOLD -> {
                if (target == null || this.lost > PATIENCE || this.shaken) {
                    this.takeBack();
                    return;
                }
                for (int i = 0; i < this.arms.length; i++) {
                    int turn = this.wary > 0 ? 1 : 1 + (LAST - 1) * i / (this.arms.length - 1);
                    if (!this.arms[i].isOut() && !this.isOut(i) && --this.arms[i].cool <= 0 && this.lost == 0 && ticks >= turn) this.launch(level, i, target);
                }
                this.direct(target);
            }
            case TAKE_BACK -> {
                for (int i = 0; i < this.arms.length; i++) if (!this.arms[i].helps) {
                    if (this.arms[i].isOut()) {
                        if (ticks < 80) return;
                        this.arms[i].rod.discard();
                    }
                    this.setOut(i, false);
                }
                if (!this.shaken) {
                    this.rest.accept(12);
                    return;
                }
                this.moves.nextPhase();
                this.mob.playSound(Content.NICKEL_SPIN.get(), 1, 1);
            }
            default -> {
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().multiply(0.6, 1, 0.6));
                if (ticks < SPIN) return;
                this.shaken = false;
                this.strain = 0;
                this.rest.accept(4);
            }
        }
    }

    private void launch(ServerLevel level, int arm, LivingEntity target) {
        this.launch(level, arm, Combat.center(target)).angle = this.bearing(target);
    }

    private Arm launch(ServerLevel level, int arm, Vec3 to) {
        Vec3 eyes = this.mob.getEyePosition(), way = to.subtract(eyes).normalize(), aside = new Vec3(-way.z, 0, way.x).normalize().scale(0.45);
        aside = switch (arm) {
            case 0 -> aside;
            case 1 -> aside.reverse();
            default -> new Vec3(0, -0.7, 0);
        };
        Vec3 from = eyes.add(way.scale(0.35)).add(aside);
        if (!Combat.isClear(this.mob, eyes, from)) from = eyes;
        NickelRod rod = new NickelRod(this, arm, from, way);
        Arm sent = this.arms[arm];
        sent.rod = rod;
        sent.cool = 6;
        this.setOut(arm, true);
        level.addFreshEntity(rod);
        this.mob.playSound(Content.NICKEL_REACH.get(), 1, 0.95F + this.mob.getRandom().nextFloat() * 0.1F);
        return sent;
    }

    // Helping those of constantan

    /** Somebody has hit it, so it needs its arms for itself. */
    void defend() {
        this.defends = DEFENDS;
        for (Arm arm : this.arms) if (arm.helps && arm.isOut()) arm.rod.comeHome();
    }

    /** Whether it holds on to a wall, or is about to. */
    boolean isMoving() {
        for (Arm arm : this.arms) if (arm.helps && arm.isOut() && arm.rod.field() != null && !arm.rod.field().isBubble()) return true;
        return false;
    }

    private boolean canHelp(ForceField field) {
        if (!field.stands() || field.isReserved() || !Allies.areAllies(this.mob, field.master())) return false;
        if (field.isBubble() ? field.isCharged() : !(field.master() instanceof ConstantanBlaze blaze) || !blaze.lends(field)) return false;
        return Combat.isClear(this.mob, Combat.center(this.mob), field.position());
    }

    /**
     * Has to run in every tick on the server. Takes hold of the walls with which a constantan blaze is trying to catch somebody, and brings
     * them to where they are needed. Shields it only gives a short zap, as those have their own place.
     *
     * @param most how many of its arms may do that at the same time
     */
    void help(ServerLevel level, int most) {
        for (Arm arm : this.arms) {
            arm.tired--;
            if (!arm.isOut()) arm.helps = false;
        }
        if (--this.defends > 0) return;
        if ((this.mob.tickCount + this.mob.getId()) % LOOK != 0 || !this.mob.isAlive() || this.isResetting() || this.isStunned()) return;
        for (int i = 0; i < most; i++) {
            Arm arm = this.arms[i];
            if (arm.helps || arm.tired > 0 || (arm.isOut() ? arm.rod.state() != NickelRod.State.REACHING : this.isOut(i))) continue;
            ForceField field = level.getEntitiesOfClass(ForceField.class, this.mob.getBoundingBox().inflate(HELP), this::canHelp).stream()
                    // A zap does not take long.
                    .min(Comparator.comparingDouble(one -> one.distanceTo(this.mob) - (one.isBubble() ? HELP : 0))).orElse(null);
            if (field == null) return;
            if (!arm.isOut()) this.launch(level, i, field.position());
            arm.helps = true;
            arm.rod.grip(field);
            field.reserve(arm.rod);
            // With only two of them it takes all of its strength to move a wall.
            if (!field.isBubble() && this.arms.length == 2) this.standDown();
            return;
        }
    }

    /** Whether it has no strength for that. */
    private boolean isStunned() {
        return this.mob instanceof MetalFlicker flicker && flicker.isDoused() || !this.moves.idle() && !this.moves.is(Move.REACH) && !this.moves.is(Move.HEAVE);
    }

    /** The angle around somebody at which it is itself. */
    private double bearing(LivingEntity target) {
        return Mth.atan2(this.mob.getZ() - target.getZ(), this.mob.getX() - target.getX());
    }

    /** Tells the rods where to wait and when to strike. */
    private void direct(LivingEntity target) {
        boolean guarded = this.wary > 0;
        double look = (target.getYHeadRot() + 90) * Mth.DEG_TO_RAD, radius = STATION + target.getBbWidth() / 2;
        Vec3 middle = Combat.center(target);
        int out = 0, ready = 0, chosen = -1;
        this.apart--;
        for (int i = 0; i < this.arms.length; i++) {
            Arm arm = this.arms[i];
            if (arm.helps || !arm.isOut() || arm.rod.state() == NickelRod.State.RETURNING) continue;
            out++;
            arm.cool--;
            if (arm.rod.isStriking()) continue;
            // One in front of the shield and the others behind it. Without that, side by side.
            double wish = guarded ? look + i * Math.PI * 2 / this.arms.length : this.bearing(target) + SPREAD[i] + Math.sin(this.mob.tickCount * 0.05 + i * 2) * 0.35;
            // They go around somebody and not through them.
            arm.angle += Mth.clamp(wrap(wish - arm.angle), -0.24, 0.24);
            double bob = Math.sin(this.mob.tickCount * 0.13 + i * 2.6) * 0.2;
            arm.rod.hover(middle.add(Math.cos(arm.angle) * radius, 0.35 + bob, Math.sin(arm.angle) * radius), target);
            if (arm.cool > 0 || !arm.rod.isInPlace() || Math.abs(wrap(wish - arm.angle)) >= 0.6) continue;
            ready++;
            // Any of them, with the same chance.
            if (this.mob.getRandom().nextInt(ready) == 0) chosen = i;
        }
        if (ready == 0) return;
        if (guarded && out > 1) {
            if (ready == out) for (Arm arm : this.arms) if (arm.isOut() && !arm.helps) arm.rod.strike();
        } else if (this.apart <= 0) {
            this.arms[chosen].rod.strike();
            this.apart = APART;
        }
    }

    private static double wrap(double angle) {
        return angle - Mth.TWO_PI * Math.rint(angle / Mth.TWO_PI);
    }

    private void takeBack() {
        boolean any = false;
        for (Arm arm : this.arms) if (arm.isOut() && !arm.helps) {
            arm.rod.comeHome();
            any = true;
        }
        if (this.moves.phase() == HOLD) this.moves.nextPhase();
        if (any) this.mob.playSound(Content.NICKEL_RETRACT.get(), 1, this.shaken ? 0.85F : 1);
    }

    /** There is nobody left to fight, or a better way to do it. */
    void standDown() {
        if (!this.moves.is(Move.REACH)) return;
        if (this.moves.phase() == AIM) this.rest.accept(5);
        else if (this.moves.phase() == HOLD) this.takeBack();
    }

    /** Has to run in every tick on the server. */
    void tick() {
        // Something else has come up, such as a bucket of water. Whatever is still out there comes back anyway.
        boolean stunned = this.isStunned();
        if (!this.moves.is(Move.REACH)) for (Arm arm : this.arms) if (arm.isOut() && (!arm.helps || stunned)) arm.rod.comeHome();
        for (int i = 0; i < this.arms.length; i++) if (this.isOut(i) && !this.arms[i].isOut()) {
            this.arms[i].rod = null;
            this.setOut(i, false);
        }
    }

    // What the rods tell it

    boolean owns(NickelRod rod) {
        return this.arms[rod.arm()].rod == rod;
    }

    /** One has struck, or has been kept from it. */
    void struck(NickelRod rod) {
        this.arms[rod.arm()].cool = COOL + this.mob.getRandom().nextInt(10);
    }

    /** One is back in its circle. */
    void rejoin(NickelRod rod) {
        Arm arm = this.arms[rod.arm()];
        arm.rod = null;
        arm.cool = 15;
        this.setOut(rod.arm(), false);
        this.mob.playSound(Content.NICKEL_REJOIN.get(), 0.6F, 0.95F + this.mob.getRandom().nextFloat() * 0.15F);
    }

    /** Somebody has hit one of them. */
    void strain(NickelRod rod, Entity attacker, float amount) {
        this.jolt.run();
        if (attacker instanceof LivingEntity living) this.mob.setLastHurtByMob(living);
        Arm arm = this.arms[rod.arm()];
        if (arm.helps) {
            arm.tired = TIRED;
            rod.comeHome();
            return;
        }
        this.strain += amount;
        if (this.strain >= LIMIT * this.arms.length) this.shaken = true;
    }

    // Clients

    void notice(NickelRod rod) {
        if (rod.arm() < this.seen.length) this.seen[rod.arm()] = rod;
    }

    /** The rod at the end of this tether, or null if there is none. */
    @Nullable
    public NickelRod seen(int arm) {
        NickelRod rod = this.seen[arm];
        return rod == null || rod.isRemoved() ? null : rod;
    }

    void arrive(int arm, Vec3 at, Quaternionf turn) {
        if (arm < this.arrivals.length) this.arrivals[arm] = new Rods.Arrival(at, turn, this.mob.tickCount);
    }

    /** Where this arm has just come from, if it still is on its last bit of the way. */
    @Nullable
    public Rods.Arrival arrival(int arm) {
        Rods.Arrival arrival = this.arrivals[arm];
        if (arrival != null && this.mob.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[arm] = null;
        return arrival;
    }

    /** How much slower its other rods turn while it holds these out. */
    float calm() {
        return this.moves.is(Move.REACH) && this.moves.phase() == HOLD ? 0.6F : 1;
    }
}

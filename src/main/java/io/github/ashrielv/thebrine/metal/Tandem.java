package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;

/**
 * A silver one looks for one of electrum and stays with it. While they are close a white tether runs from one to the other: then both are
 * invisible when the silver one is, and both are somewhere else when the other one leaves in a flash. This belongs to the silver one, and
 * {@link Cloak} to the other. When that one flies up, it goes up as well, so that the tether holds.
 */
public final class Tandem {
    /** How long the tether can get, how far it looks for somebody, and from how far away it gives them up. */
    public static final double TETHER = 8;
    private static final double SEARCH = 18, LOST = 48;
    /** How far they may drift apart before it goes after the other one, and how close it gets then. */
    private static final double APART = 5, CLOSE = 3;
    /** How high above the ground the other one is when it is up in the air, and until when it still is. Blazes that just float along get to about two. */
    private static final double ALOFT = 2.3, LANDED = 2;
    /** How fast it goes up, down and sideways along with it, in blocks per tick. */
    private static final double RISE = 0.22, SINK = 0.25, DRIFT = 0.16;
    /** How far its owner may be away if it is supposed to follow them. */
    private static final double LEASH = 12;

    private final PathfinderMob mob;
    /** The other one if they are tied together, or -1. */
    private final EntityDataAccessor<Integer> data;
    private final BooleanSupplier veiled;
    private final Runnable startle;
    @Nullable
    private Mob other;
    private boolean returns, aloft;
    /** On clients. */
    private final Fade shown = new Fade(0.12F, 0);
    @Nullable
    private Mob seen;

    /**
     * @param veiled  whether nobody sees it at the moment
     * @param startle what it does when the other one is about to leave
     */
    <T extends PathfinderMob & MetalMob> Tandem(T mob, EntityDataAccessor<Integer> data, BooleanSupplier veiled, Runnable startle) {
        this.mob = mob;
        this.data = data;
        this.veiled = veiled;
        this.startle = startle;
    }

    // Finding each other

    private static boolean isFit(Mob mob) {
        return mob.isAlive() && !(mob instanceof MetalFlicker flicker && flicker.isDoused());
    }

    private boolean suits(Mob other) {
        return isFit(other) && other.level() == this.mob.level() && Allies.areAllies(this.mob, other);
    }

    boolean isWith(Mob other) {
        return this.other == other && !this.mob.isRemoved() && isFit(this.mob);
    }

    boolean isTied() {
        return this.mob.getEntityData().get(this.data) >= 0;
    }

    public boolean isTiedTo(Mob other) {
        return this.mob.getEntityData().get(this.data) == other.getId();
    }

    boolean isVeiled() {
        return this.veiled.getAsBoolean();
    }

    /** Has to run in every tick, on both sides. */
    void tick() {
        if (this.mob.level().isClientSide) {
            this.shown.tick(this.other() != null ? 1 : 0);
            return;
        }
        if (this.other != null && (!isFit(this.mob) || !this.suits(this.other) || this.mob.distanceTo(this.other) > LOST)) this.other = null;
        if (this.other == null && isFit(this.mob) && (this.mob.tickCount + this.mob.getId()) % 20 == 0) {
            this.other = this.mob.level().getEntitiesOfClass(Mob.class, this.mob.getBoundingBox().inflate(SEARCH), one -> one instanceof ElectrumMob electrum && electrum.cloak().isFree() && this.suits(one))
                    .stream().min(Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
            if (this.other instanceof ElectrumMob electrum) electrum.cloak().join(this);
        }
        int tied = this.other != null && this.mob.distanceTo(this.other) <= TETHER ? this.other.getId() : -1;
        if (tied != this.mob.getEntityData().get(this.data)) this.mob.getEntityData().set(this.data, tied);
    }

    // Staying together

    /** Goes back to the other one if they have drifted apart. Returns whether it does. */
    boolean keepUp(double speed) {
        if (this.other == null || Bond.stays(this.mob)) return false;
        // Up there it does not need a way.
        if (this.aloft) return true;
        this.returns = this.mob.distanceTo(this.other) > (this.returns ? CLOSE : APART);
        if (this.returns) Footwork.approach(this.mob, this.other, speed);
        return this.returns;
    }

    /** The same while there is nobody to fight. */
    Goal goal() {
        return new Goal() {
            {
                this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                if (Tandem.this.other == null || Tandem.this.aloft || Tandem.this.mob.getTarget() != null || Tandem.this.mob.distanceTo(Tandem.this.other) < APART) return false;
                Bond bond = Bond.of(Tandem.this.mob);
                if (bond == null || bond.order() == Bond.Order.WANDER) return true;
                Player owner = Bond.owner(Tandem.this.mob);
                return bond.order() == Bond.Order.FOLLOW && owner != null && owner.distanceTo(Tandem.this.other) < LEASH;
            }

            @Override
            public boolean canContinueToUse() {
                return Tandem.this.returns && this.canGoOn();
            }

            private boolean canGoOn() {
                return Tandem.this.other != null && Tandem.this.mob.getTarget() == null && !Bond.stays(Tandem.this.mob);
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void start() {
                Tandem.this.returns = true;
            }

            @Override
            public void tick() {
                if (Tandem.this.other != null) Tandem.this.mob.getLookControl().setLookAt(Tandem.this.other, 20, 60);
                if (!Tandem.this.keepUp(1)) Tandem.this.mob.getNavigation().stop();
            }

            @Override
            public void stop() {
                Tandem.this.returns = false;
                Tandem.this.mob.getNavigation().stop();
            }
        };
    }

    private boolean isAloft() {
        if (this.other == null || Bond.stays(this.mob) || !isFit(this.mob) || this.mob.isPassenger() || this.mob.isInFluidType() || ((MetalMob) this.mob).moves().is(Move.ATTUNE)) return false;
        if (this.other.position().subtract(this.mob.position()).horizontalDistance() > TETHER || !this.mob.getSensing().hasLineOfSight(this.other)) return false;
        double least = this.aloft ? LANDED : ALOFT, height = this.other.getY();
        // It has to come down again as well.
        return this.aloft && this.mob.getY() > height + 1 || height - HoverControl.ground(this.other) > least && height - HoverControl.ground(this.mob) > least;
    }

    /** Has to run in every tick after its goals and before it moves. As long as the other one is up in the air, it floats beside it, whatever else it is doing. */
    void rise() {
        this.aloft = this.isAloft();
        if (!this.aloft) return;
        Vec3 way = this.other.position().subtract(this.mob.position()), beside = way.multiply(1, 0, 1).normalize();
        this.returns = way.horizontalDistance() > (this.returns ? CLOSE : APART);
        Vec3 movement = this.mob.getDeltaMovement(), wish = this.returns ? beside.scale(DRIFT) : Vec3.ZERO;
        double climb = Mth.clamp(way.y * 0.2, -SINK, RISE);
        if (this.mob instanceof MetalBlaze blaze) {
            blaze.glide(beside, this.returns ? 1 : 0);
            blaze.hover().setAltitude(this.other.getY());
            // By itself it only sinks slowly.
            if (way.y < -1) blaze.setDeltaMovement(movement.x, climb, movement.z);
            return;
        }
        ((MetalMob) this.mob).glide(Vec3.ZERO, 0);
        this.mob.setDeltaMovement(Mth.lerp(0.2, movement.x, wish.x), climb, Mth.lerp(0.2, movement.z, wish.z));
        this.mob.hasImpulse = true;
        this.mob.resetFallDistance();
    }

    // Leaving together

    void startle() {
        this.startle.run();
    }

    /** To the same spot, if it fits in there and nobody has told it to stay. */
    void jump(Vec3 to) {
        if (!(this.mob.level() instanceof ServerLevel level) || Bond.stays(this.mob)) return;
        AABB there = this.mob.getDimensions(this.mob.getPose()).makeBoundingBox(to);
        if (!level.noCollision(this.mob, there)) return;
        if (!this.isVeiled()) {
            Vec3 middle = Combat.center(this.mob);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, middle.x, middle.y, middle.z, 14, 0.15, 0.3, 0.15, 0.3);
            level.sendParticles(Glint.flame(Metal.SILVER, 0.9F), middle.x, middle.y, middle.z, 10, 0.15, 0.3, 0.15, 0.04);
        }
        this.mob.getNavigation().stop();
        this.mob.stopRiding();
        this.mob.teleportTo(to.x, to.y, to.z);
        this.mob.setDeltaMovement(Vec3.ZERO);
        this.mob.resetFallDistance();
    }

    // Clients

    /** The one at the other end of the tether, or the one that was there a moment ago while that fades. */
    @Nullable
    public Mob seen() {
        Mob other = this.other();
        if (other != null) this.seen = other;
        return this.seen != null && this.seen.isRemoved() ? null : this.seen;
    }

    @Nullable
    private Mob other() {
        int id = this.mob.getEntityData().get(this.data);
        return id >= 0 && this.mob.level().getEntity(id) instanceof Mob other && other instanceof ElectrumMob ? other : null;
    }

    public float shown(float partialTick) {
        return this.shown.get(partialTick);
    }
}

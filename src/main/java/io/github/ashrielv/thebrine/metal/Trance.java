package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the bell of a bronze blaze does to one of tin: its eyes turn white, all of its rods fall off, and its head flies up to the blaze and
 * goes over and under that like the cabin of a big wheel. Meanwhile its rods raise the dead, see {@link TinRod}.
 */
public final class Trance {
    /** Ticks for which it only stares, and until its head has got up there. */
    public static final int STARE = 18, RISE = 26;
    /** The phases of the move. */
    public static final int STARES = 0, RISES = 1, ORBITS = 2;
    /** There is not much more to it without its rods. */
    static final EntityDimensions HEAD = EntityDimensions.fixed(0.5F, 0.5F).withEyeHeight(0.25F);
    private static final double RADIUS = 2.05, MIDDLE = 0.75, PACE = 0.075;
    // Of the synced number: whether it is under the spell, which of the heads it is, whether that is off, and after that the number of the blaze.
    private static final int ON = 1, LOOSE = 8, MASTER = 4;

    private final Mob mob;
    private final TinMob tin;
    private final EntityDataAccessor<Integer> data;
    private Vec3 from = Vec3.ZERO;
    /** On clients. */
    private boolean loose;
    private final Fade white = new Fade(0.09F, 0);

    <T extends Mob & TinMob> Trance(T mob, EntityDataAccessor<Integer> data) {
        this.mob = mob;
        this.tin = mob;
        this.data = data;
    }

    private int bits() {
        return this.mob.getEntityData().get(this.data);
    }

    private void set(int bits) {
        this.mob.getEntityData().set(this.data, bits);
        this.mob.refreshDimensions();
    }

    public boolean isOn() {
        return this.bits() != 0;
    }

    /** Whether there is only its head. */
    public boolean isLoose() {
        return (this.bits() & LOOSE) != 0;
    }

    @Nullable
    public BronzeBlaze master() {
        return this.isOn() && this.mob.level().getEntity(this.bits() >> MASTER) instanceof BronzeBlaze blaze && blaze.isAlive() ? blaze : null;
    }

    int place() {
        return this.bits() >> 1 & 3;
    }

    /** Whether it would fall for that right now. */
    boolean canBegin() {
        return !this.isOn() && this.mob.isAlive() && !this.tin.isApart() && this.tin.rods().left() > 0 && !(this.mob instanceof MetalFlicker flicker && flicker.isDoused());
    }

    void begin(BronzeBlaze master, int place) {
        this.mob.stopRiding();
        this.mob.getNavigation().stop();
        this.mob.setTarget(null);
        this.tin.moves().start(Move.TRANCE);
        this.set(master.getId() << MASTER | place << 1 | ON);
        this.mob.playSound(Content.BRONZE_LIGHT.get(), 1, 0.7F);
    }

    /** How much there is under its head while it still has its rods. */
    private double height() {
        return this.mob.getType().getHeight() - HEAD.height();
    }

    /** Call this when the synced number has changed. */
    void check() {
        if (!this.mob.level().isClientSide || this.isLoose() == this.loose) return;
        this.loose = this.isLoose();
        this.mob.refreshDimensions();
        // Its feet are somewhere else all of a sudden, and its head is not.
        this.mob.setPos(this.mob.position().add(0, this.loose ? this.height() : -this.height(), 0));
        this.mob.setOldPosAndRot();
    }

    /** Runs on the server in every tick of the move. */
    void perform(ServerLevel level, int ticks) {
        BronzeBlaze master = this.master();
        if (master == null || !master.controls(this.mob)) {
            this.release();
            return;
        }
        switch (this.tin.moves().phase()) {
            case STARES -> {
                Vec3 way = master.getEyePosition().subtract(this.mob.getEyePosition());
                this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), (float) Math.toDegrees(Mth.atan2(-way.x, way.z)), 24));
                this.mob.yBodyRot = this.mob.yHeadRot = this.mob.getYRot();
                this.mob.setXRot(Mth.approachDegrees(this.mob.getXRot(), (float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())), 12));
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().multiply(0.5, 0.7, 0.5));
                if (ticks < STARE) return;
                this.tin.rods().entrance(level, master);
                this.set(this.bits() | LOOSE);
                this.mob.setPos(this.mob.position().add(0, this.height(), 0));
                this.from = this.mob.position();
                this.tin.moves().nextPhase();
                this.mob.playSound(Content.TIN_SCATTER.get(), 0.9F, 0.85F);
            }
            case RISES -> {
                double share = Mth.smoothstep(Math.min(ticks / (double) RISE, 1));
                // A little higher than necessary on the way.
                this.mob.setPos(this.from.lerp(orbit(master, this.place()), share).add(0, Math.sin(share * Math.PI) * 0.7, 0));
                if (ticks >= RISE) this.tin.moves().nextPhase();
            }
            default -> this.mob.setPos(orbit(master, this.place()));
        }
    }

    /** Lets go of it. Its head falls down and waits for its rods. */
    void release() {
        if (!this.isOn()) return;
        boolean loose = this.isLoose(), awake = this.tin.moves().is(Move.TRANCE);
        this.set(0);
        this.mob.noPhysics = false;
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        this.tin.rods().wake(level);
        if (loose) {
            Vec3 lower = this.mob.position().subtract(0, this.height(), 0);
            if (level.noCollision(this.mob, this.mob.getBoundingBox().move(0, -this.height(), 0))) this.mob.setPos(lower);
        }
        if (!awake || !this.mob.isAlive()) return;
        if (!loose) {
            this.tin.moves().end();
            return;
        }
        this.mob.setDeltaMovement(this.mob.getRandom().nextGaussian() * 0.06, 0.2, this.mob.getRandom().nextGaussian() * 0.06);
        this.mob.hasImpulse = true;
        this.tin.moves().start(Move.SCATTER);
    }

    /** Has to run in every tick, on both sides, after everything else. */
    void tick() {
        BronzeBlaze master = this.master();
        if (this.isLoose()) {
            this.mob.noPhysics = true;
            this.mob.setDeltaMovement(Vec3.ZERO);
            this.mob.resetFallDistance();
            this.mob.setXRot(Mth.approachDegrees(this.mob.getXRot(), 0, 6));
            if (master != null) this.mob.setYRot(this.mob.yBodyRot = this.mob.yHeadRot = Mth.rotLerp(0.3F, this.mob.yBodyRot, master.plane()));
        }
        if (this.mob.level().isClientSide) {
            this.white.tick(this.isOn() ? 1 : 0);
            if (this.isLoose() && this.mob.getRandom().nextInt(2) == 0) this.mob.level().addParticle(Glint.flame(Metal.BRONZE, 0.6F), this.mob.getRandomX(0.4), this.mob.getRandomY(), this.mob.getRandomZ(0.4), 0, 0.005, 0);
            // It knows by itself where it has to be, so that nothing stutters.
            if (this.leads() && master != null) this.mob.setPos(this.mob.position().lerp(orbit(master, this.place()), Math.min(1, (this.tin.moves().ticks() + 1) / 6.0)));
            else if (!this.isLoose()) this.mob.noPhysics = false;
        } else if (this.isOn() && !this.tin.moves().is(Move.TRANCE)) this.release();
    }

    /** Whether its place only depends on that of the blaze. */
    boolean leads() {
        return this.isLoose() && this.tin.moves().is(Move.TRANCE) && this.tin.moves().phase() == ORBITS;
    }

    /** Over and under the blaze, and never in front of it. */
    private static Vec3 orbit(BronzeBlaze blaze, int place) {
        double angle = blaze.level().getGameTime() % 100000 * PACE + place * Math.PI * 2 / BronzeBlaze.HEADS;
        return blaze.position().add(Vec3.directionFromRotation(0, blaze.plane() + 90).scale(Math.cos(angle) * RADIUS)).add(0, MIDDLE + Math.sin(angle) * RADIUS, 0);
    }

    /** How white its eyes are, from 0 to 1. */
    public float white(float partialTick) {
        return this.white.get(partialTick);
    }
}

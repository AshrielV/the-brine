package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.function.BooleanSupplier;

/** The rods that a copper Flicker or blaze lends to its friends of constantan, one for each corner of their fields of force. See {@link LentRod}. */
public final class Loans {
    /** How far away they may be before it wants its rods back, and how close they have to be for it to lend them any. */
    static final double FAR = 15;
    private static final double NEAR = 12;
    /** Ticks between two rods, and ticks until one that is back leaves again, also if it has taken a hit. */
    private static final int NEXT = 7, BACK = 20, BRUISED = 100;

    private final Mob mob;
    private final Moves moves;
    /** One bit for each that is somewhere else. */
    private final EntityDataAccessor<Integer> data;
    private final BooleanSupplier able;
    /** Which of its rods it can do without. */
    private final int[] rods;
    private final LentRod[] out;
    private final int[] wait;
    private int next;
    /** On clients. */
    private final Rods.Arrival[] arrivals;

    /** @param able whether it is in a state to do that. If not, it takes them all back. */
    <T extends Mob & CopperMob> Loans(T mob, EntityDataAccessor<Integer> data, BooleanSupplier able, int... rods) {
        this.mob = mob;
        this.moves = mob.moves();
        this.data = data;
        this.able = able;
        this.rods = rods;
        int count = mob instanceof MetalBlaze ? MetalBlaze.RODS : 8;
        this.out = new LentRod[count];
        this.wait = new int[count];
        this.arrivals = new Rods.Arrival[count];
    }

    public Mob mob() {
        return this.mob;
    }

    /** Whether this rod is somewhere else. */
    public boolean isOut(int rod) {
        return (this.mob.getEntityData().get(this.data) >> rod & 1) != 0;
    }

    /** Whether any of them is. */
    public boolean any() {
        return this.mob.getEntityData().get(this.data) != 0;
    }

    private void setOut(int rod, boolean out) {
        int bits = this.mob.getEntityData().get(this.data);
        this.mob.getEntityData().set(this.data, out ? bits | 1 << rod : bits & ~(1 << rod));
    }

    /** Has to run in every tick on the server. */
    void tick(ServerLevel level) {
        for (int rod : this.rods) {
            this.wait[rod]--;
            if (!this.isOut(rod) || this.out[rod] != null && !this.out[rod].isRemoved()) continue;
            this.out[rod] = null;
            this.setOut(rod, false);
        }
        if (!this.able.getAsBoolean()) {
            for (LentRod rod : this.out) if (rod != null) rod.comeHome();
            return;
        }
        if (--this.next > 0 || !this.moves.idle()) return;
        this.next = NEXT;
        int slot = -1;
        for (int rod : this.rods) if (slot < 0 && !this.isOut(rod) && this.wait[rod] <= 0) slot = rod;
        if (slot < 0) return;
        // One field after the other, and whole shields before single walls.
        ForceField field = level.getEntitiesOfClass(ForceField.class, this.mob.getBoundingBox().inflate(NEAR), one -> one.stands() && one.distanceTo(this.mob) < NEAR
                && one.freeCorner() >= 0 && Allies.areAllies(this.mob, one.master()) && Combat.isClear(this.mob, Combat.center(this.mob), one.position())).stream()
                .min(Comparator.comparingDouble(one -> one.distanceTo(this.mob) - (one.isBubble() ? FAR : 0))).orElse(null);
        if (field == null) return;
        int corner = field.freeCorner();
        Vec3 from = Combat.center(this.mob), way = field.corner(corner).subtract(from).normalize();
        LentRod rod = new LentRod(this, slot, field, corner, from.add(way.scale(0.4)), way.scale(0.3).add(0, 0.22, 0));
        this.out[slot] = rod;
        this.setOut(slot, true);
        field.reserve(rod, corner);
        level.addFreshEntity(rod);
        this.mob.playSound(Content.COPPER_KICK.get(), 0.5F, 1.5F + this.mob.getRandom().nextFloat() * 0.15F);
    }

    boolean owns(LentRod rod) {
        return this.out[rod.slot()] == rod;
    }

    /** One is back in its circle. */
    void rejoin(LentRod rod, boolean hit) {
        int slot = rod.slot();
        this.out[slot] = null;
        this.wait[slot] = hit ? BRUISED : BACK;
        this.setOut(slot, false);
        this.mob.playSound(Content.COPPER_COCK.get(), 0.6F, 1.2F + this.mob.getRandom().nextFloat() * 0.15F);
    }

    // Clients

    void arrive(int rod, Vec3 at, Quaternionf turn) {
        if (rod < this.arrivals.length) this.arrivals[rod] = new Rods.Arrival(at, turn, this.mob.tickCount);
    }

    /** Where this rod has just come from, if it still is on its last bit of the way. */
    @Nullable
    public Rods.Arrival arrival(int rod) {
        Rods.Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.mob.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }
}

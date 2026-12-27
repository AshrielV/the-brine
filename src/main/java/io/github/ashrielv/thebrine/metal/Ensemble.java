package io.github.ashrielv.thebrine.metal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The copper ones that play along with one of brass, each on its {@link Horn}. */
final class Ensemble {
    /** How many there can be, how far away they may be, and by how many ticks each of them comes after the one before it. */
    static final int MOST = 2, ECHO = 6;
    private static final double RANGE = 14;

    /** What one of them does once it has caught up with the melody. */
    interface Part {
        /** @param more how many levels stronger that is than what the one of brass does */
        void play(Mob copper, int more);
    }

    private final Mob leader;
    private final List<Mob> band = new ArrayList<>();

    Ensemble(Mob leader) {
        this.leader = leader;
    }

    /** Looks who has got time, when it begins to play. */
    void gather(ServerLevel level, Move move) {
        this.band.clear();
        level.getEntitiesOfClass(Mob.class, this.leader.getBoundingBox().inflate(RANGE), other -> other instanceof CopperMob copper && this.leader.distanceTo(other) < RANGE && copper.horn().isFree() && Allies.areAllies(this.leader, other))
                .stream().sorted(Comparator.<Mob, Boolean>comparing(other -> ((CopperMob) other).horn().isPressed()).thenComparing(this.leader::distanceToSqr)).limit(MOST).forEach(this.band::add);
        for (Mob mob : this.band) ((CopperMob) mob).horn().join(this.leader, move == Move.THRUM);
    }

    private List<Mob> playing() {
        return this.band.stream().filter(mob -> ((CopperMob) mob).horn().follows(this.leader)).toList();
    }

    /** How many are playing right now. */
    int size() {
        return this.playing().size();
    }

    /** They play this note as well, one after the other. */
    void note(float pitch) {
        this.note(pitch, 0);
    }

    /** @param after ticks until then */
    void note(float pitch, int after) {
        int delay = after;
        for (Mob mob : this.playing()) {
            Horn horn = ((CopperMob) mob).horn();
            horn.later(delay += ECHO, () -> horn.play(pitch));
        }
    }

    /** What they do for the others happens later as well, and each of them makes it a little stronger. */
    void echo(Part part) {
        int delay = 0;
        for (Mob mob : this.playing()) ((CopperMob) mob).horn().later(delay += ECHO, () -> {
            int place = this.playing().indexOf(mob);
            if (place >= 0) part.play(mob, place + 1);
        });
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The upper rods of a copper one, which it plays like a trumpet when one of brass close to it plays something: the same melody, a little
 * later. While a brass blaze hums, all of its rods hum along.
 */
public final class Horn {
    /** Told to clients with every note. */
    static final byte NOTE = 106;
    /** Ticks until it puts the horn down after the last note, and after which it does so in any case. */
    private static final int SILENCE = 10, LONGEST = 200;
    private static final double PRESSED = 6;

    private static final class Cue {
        private final Runnable what;
        private int ticks;

        private Cue(int ticks, Runnable what) {
            this.ticks = ticks;
            this.what = what;
        }
    }

    private final Mob mob;
    private final CopperMob copper;
    /** The number of the one of brass that it plays with, or -1. */
    private final EntityDataAccessor<Integer> data;
    private final List<Cue> cues = new ArrayList<>();
    private int silence;
    // Clients: when the two pairs of rods have popped up, which of them comes next, and whether nobody has seen notes come out of the last one yet.
    private final int[] popped = {-100, -100};
    private int pair;
    private boolean fresh;

    <T extends Mob & CopperMob> Horn(T mob, EntityDataAccessor<Integer> data) {
        this.mob = mob;
        this.copper = mob;
        this.data = data;
    }

    /** Whether it has time to play something. */
    boolean isFree() {
        return this.mob.isAlive() && this.copper.moves().idle() && !this.copper.isStiff() && !this.copper.isTooBusyToFight() && !(this.mob instanceof MetalFlicker flicker && flicker.isDoused());
    }

    /** Whether it would rather fight somebody. */
    boolean isPressed() {
        LivingEntity target = this.mob.getTarget();
        return target != null && this.mob.distanceTo(target) < PRESSED;
    }

    public boolean isPlaying() {
        return this.copper.moves().is(Move.TRUMPET) || this.copper.moves().is(Move.THRUM);
    }

    /** The one of brass that it plays with. */
    @Nullable
    public Mob leader() {
        int id = this.mob.getEntityData().get(this.data);
        return id >= 0 && this.mob.level().getEntity(id) instanceof Mob other && other instanceof MetalMob && other.isAlive() ? other : null;
    }

    boolean follows(Mob leader) {
        return this.mob.isAlive() && this.isPlaying() && this.leader() == leader && !(this.copper.moves().is(Move.THRUM) && this.copper.moves().phase() > 1);
    }

    void join(Mob leader, boolean hums) {
        this.mob.getEntityData().set(this.data, leader.getId());
        this.cues.clear();
        this.silence = 0;
        this.mob.getNavigation().stop();
        this.copper.moves().start(hums ? Move.THRUM : Move.TRUMPET);
    }

    void later(int ticks, Runnable what) {
        this.cues.add(new Cue(ticks, what));
    }

    void play(float pitch) {
        this.silence = 0;
        this.mob.playSound(Content.COPPER_TRUMPET.get(), 0.8F, pitch);
        this.mob.level().broadcastEntityEvent(this.mob, NOTE);
    }

    /** Where the notes for the others come from. */
    Vec3 bell() {
        return this.mob.position().add(0, this.mob.getBbHeight() + 0.1, 0);
    }

    /** Runs on the server in every tick of both moves. */
    void perform(ServerLevel level, int ticks) {
        Mob leader = this.leader();
        if (leader != null) this.mob.getLookControl().setLookAt(leader, 25, 40);
        for (Cue cue : List.copyOf(this.cues)) {
            if (--cue.ticks > 0) continue;
            this.cues.remove(cue);
            cue.what.run();
        }
        Moves moves = this.copper.moves();
        if (moves.is(Move.TRUMPET)) {
            this.silence++;
            boolean over = leader == null || ((MetalMob) leader).moves().idle();
            if (over && this.cues.isEmpty() && this.silence > SILENCE || ticks > LONGEST) moves.end();
            return;
        }
        Moves tune = leader == null ? null : ((MetalMob) leader).moves();
        boolean hums = tune != null && tune.is(Move.THRUM) && tune.phase() < 2;
        if (moves.phase() == 2) {
            if (ticks >= BrassBlaze.QUIET) moves.end();
        } else if (!hums) this.hush();
        else if (moves.phase() == 0 && tune.phase() == 1) moves.nextPhase();
    }

    /** Lets the hum fade away. */
    private void hush() {
        while (this.copper.moves().phase() < 2) this.copper.moves().nextPhase();
    }

    /** Its rods lose their tune as easily as those of brass do. */
    void onHit() {
        if (this.copper.moves().is(Move.THRUM) && this.copper.moves().phase() < 2) this.hush();
    }

    // Clients

    void pop() {
        this.pair ^= 1;
        this.popped[this.pair] = this.mob.tickCount;
        this.fresh = true;
    }

    /** Ticks since the pair that this rod belongs to has popped up. */
    public float since(int rod, float partialTick) {
        return this.mob.tickCount - this.popped[rod & 1] + partialTick;
    }

    /** Whether this rod has just popped up. Call {@link #seen()} after looking at all of them. */
    public boolean isFresh(int rod) {
        return this.fresh && (rod & 1) == this.pair;
    }

    public void seen() {
        this.fresh = false;
    }
}

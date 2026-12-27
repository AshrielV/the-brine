package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Slow, and in no hurry to get away from anybody. It taps two of its rods together inside of its body, and every time a {@link RadiationWave}
 * comes out. The worse it gets hurt, the faster it taps, and the more of its rods join in, each pair with a beat of its own. All others stay
 * away from it.
 */
public class UraniumFlicker extends MetalFlicker {
    /** How many pairs of rods tap. */
    private static final EntityDataAccessor<Integer> TAPPING = SynchedEntityData.defineId(UraniumFlicker.class, EntityDataSerializers.INT);
    /** At which tick of the move the beat last got another pace, how far it was then, and how much further it gets in a tick since. */
    private static final EntityDataAccessor<Vector3f> BEAT = SynchedEntityData.defineId(UraniumFlicker.class, EntityDataSerializers.VECTOR3);
    public static final int PAIRS = 4;
    /** How much faster it taps when there is next to nothing left of its health. */
    private static final float HURRY = 0.6F;
    /** Beats until the first tap, and ticks until a pair that joins in later is where it has to be. A beat is a tick for as long as it is unhurt. */
    public static final int LEAD = 14;
    private static final int JOIN = 14;
    /** Beats between two taps of each pair, and by how many those can be off. */
    private static final int[] PERIOD = {36, 31, 41, 28}, STRAY = {1, 5, 6, 5};
    /** How far a wave gets, from how close it begins and up to where it goes on, and how close it wants to be. */
    static final float RANGE = 10;
    private static final double START = 8.5, STOP = 13, CLOSE = 3.5;
    private static final float DAMAGE = 2.5F;

    /** From which tick on each pair counts. */
    private final int[] ready = new int[PAIRS];
    /** How far the beat was a tick ago. */
    private float before;

    public UraniumFlicker(EntityType<? extends UraniumFlicker> type, Level level) {
        super(type, level, Metal.URANIUM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TAPPING, 1);
        builder.define(BEAT, new Vector3f(0, 0, 1));
    }

    /** How many pairs of its rods tap. */
    public int tapping() {
        return this.entityData.get(TAPPING);
    }

    // The beat, which both sides work out for themselves

    /** How far the beat has got at this tick of the move. */
    private float beats(float ticks) {
        Vector3f beat = this.entityData.get(BEAT);
        return beat.y + (ticks - beat.x) * beat.z;
    }

    /** How fast it taps, compared to one that is unhurt. */
    public float pace() {
        return this.entityData.get(BEAT).z;
    }

    /** Goes on from here at the pace that fits its health. */
    private void hurry(int ticks) {
        float pace = 1 + HURRY * (1 - Mth.clamp(this.getHealth() / this.getMaxHealth(), 0, 1));
        if (Math.abs(pace - this.pace()) > 0.005F) this.entityData.set(BEAT, new Vector3f(ticks, this.beats(ticks), pace));
    }

    /** At which beat a pair taps for the so-manyth time. */
    private int beat(int pair, int count) {
        int hash = (this.getId() * 31 + pair) * 0x9E3779B1 + count * 0x85EBCA6B;
        hash = (hash ^ hash >>> 15) * 0x2C1B3C6D;
        int stray = STRAY[pair];
        return LEAD + pair * 9 + count * PERIOD[pair] + Math.floorMod(hash >>> 12, stray * 2 + 1) - stray;
    }

    /** Which tap of this pair is the next one after so many beats. */
    private int next(int pair, float beats) {
        int count = Math.max(0, (int) ((beats - LEAD - pair * 9) / PERIOD[pair]) - 1);
        while (this.beat(pair, count) <= beats) count++;
        return count;
    }

    /** Beats until these rods meet the next time. */
    public float until(int pair, float ticks) {
        float beats = this.beats(ticks);
        return this.beat(pair, this.next(pair, beats)) - beats;
    }

    /** Beats since these rods last met, or very many if they have not yet. */
    public float since(int pair, float ticks) {
        float beats = this.beats(ticks);
        int next = this.next(pair, beats);
        return next == 0 ? 1000 : beats - this.beat(pair, next - 1);
    }

    // Fighting

    /** It has nothing to fear. */
    @Override
    protected float frightenedAt() {
        return -1;
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        double gap = Kick.gap(this, target);
        if (this.moves.is(Move.TAP)) {
            if (gap > STOP) this.rest(10);
        } else if (this.isReady() && gap < START && (sees || gap < START / 2)) {
            this.entityData.set(TAPPING, this.wanted());
            for (int pair = 0; pair < PAIRS; pair++) this.ready[pair] = 0;
            this.entityData.set(BEAT, new Vector3f(0, 0, 1));
            this.before = 0;
            this.moves.start(Move.TAP);
        }
        if (sees && gap < CLOSE) this.getNavigation().stop();
        else this.approach(target, 1);
    }

    /** One pair for each quarter of its health that is gone, and one that always taps. */
    private int wanted() {
        return Math.clamp(PAIRS - (int) Math.ceil(this.getHealth() / this.getMaxHealth() * PAIRS) + 1, 1, PAIRS);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move != Move.TAP) return;
        int wanted = this.wanted();
        for (int pair = this.tapping(); pair < wanted; pair++) this.ready[pair] = ticks + JOIN;
        if (wanted != this.tapping()) this.entityData.set(TAPPING, wanted);
        this.hurry(ticks);
        float beats = this.beats(ticks);
        for (int pair = 0; pair < wanted; pair++) if (ticks >= this.ready[pair] && this.next(pair, beats) != this.next(pair, this.before)) this.tap(level, pair);
        this.before = beats;
    }

    private void tap(ServerLevel level, int pair) {
        this.playSound(Content.URANIUM_TAP.get(), 1.5F, 0.96F + pair * 0.06F + this.random.nextFloat() * 0.05F);
        level.addFreshEntity(new RadiationWave(this, this.position().add(0, this.getBbHeight() * 0.35, 0), RANGE, DAMAGE));
    }

    /** What another one makes of it: a small wave. */
    static void chirp(ServerLevel level, MetalFlicker flicker, Vec3 at) {
        flicker.playSound(Content.URANIUM_TAP.get(), 0.7F, 1.25F);
        level.addFreshEntity(new RadiationWave(flicker, at, 4.5F, 1));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.isAlive() && !this.isDoused()) Dread.spread(this);
    }
}

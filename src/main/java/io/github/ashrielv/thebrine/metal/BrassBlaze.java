package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.Util;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Rings the alarm for its friends, keeps blows away from them with the notes of its harp, and hums until nobody can stand it. Up to two of
 * copper play along and make all of this stronger, see {@link Ensemble}.
 */
public class BrassBlaze extends MetalBlaze {
    /** The bell: ticks until the upper rods are far out, until they strike its head, until they turn back, and until all is over. */
    public static final int OUT = 13, CLANG = 18, TURN = 44, BELL_END = 60;
    /** The harp: ticks until its head is down, from one string to the next one, how many of those there are, and until all is over. */
    public static final int DIP = 9, PLUCK = 4, PLUCKS = 12, HARP_END = DIP + PLUCK * PLUCKS + 9;
    /** The tuning fork: ticks until it hums, for how long it can, and until it is quiet again. */
    public static final int TIGHTEN = 12, HUM = 160, QUIET = 12;

    /** How far away its bell calls somebody, and how far its harp is heard. */
    static final double ALARM = 48, RANGE = 20;
    /** How many of its friends get a note. */
    static final int NOTES = 6;
    /** How long those that it calls are faster. */
    static final int EMPOWERED = 200;
    /** How far the hum reaches when it begins, how far somebody has to get away from it, and for how many ticks they have to hide. */
    static final double HUM_RANGE = 15, HUM_LEASH = 21;
    private static final int HIDDEN = 12;
    /** The hum has a hold on somebody for this long at a time, so that wither hurts as often as it always does. */
    private static final int HOLD = 60, REFRESH = 40;
    private static final double NEAR = 8, FAR = 14, SOUND_PACE = 2.5;
    private static final int BELL_REST = 500, HARP_REST = 320, HUM_REST = 110;
    /** What its harp plays, in half tones. */
    private static final int[] CHORD = {0, 4, 7, 11, 12, 16, 19, 16, 12, 11, 7, 4};
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(BrassBlaze.class, EntityDataSerializers.INT);

    private final Harmony harmony = new Harmony(this);
    private final Ensemble band = new Ensemble(this);
    private final Dash dash = new Dash(this, () -> this.rest(0));
    private List<LivingEntity> audience = List.of();
    private int bellRest, harpRest, humRest = 20, dashRest, hidden, side = 1;
    @Nullable
    private LivingEntity victim;

    public BrassBlaze(EntityType<? extends BrassBlaze> type, Level level) {
        super(type, level, Metal.BRASS);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VICTIM, -1);
    }

    /** Whom it hums at. */
    @Nullable
    public LivingEntity victim() {
        int id = this.entityData.get(VICTIM);
        return id >= 0 && this.level().getEntity(id) instanceof LivingEntity living ? living : null;
    }

    // Whom it plays for

    /** Those who come when it calls: monsters or pets that have nothing else to do. */
    private boolean isIdle(LivingEntity friend) {
        if (!(friend instanceof Mob mob) || mob.getType().is(Content.CANNOT_BE_COMMANDED)) return false;
        if (mob instanceof TamableAnimal pet && pet.isOrderedToSit()) return false;
        Bond bond = Bond.of(mob);
        if (bond != null && bond.order() == Bond.Order.STAY) return false;
        LivingEntity target = mob.getTarget();
        return target == null || !target.isAlive();
    }

    private boolean isWorthAnAlarm(LivingEntity friend) {
        return this.isIdle(friend) || !friend.hasEffect(MobEffects.MOVEMENT_SPEED) && this.distanceTo(friend) < RANGE;
    }

    private boolean chooseInstrument(LivingEntity target, double distance, boolean sees) {
        if (this.bellRest <= 0 && this.harmony.friends(ALARM).stream().anyMatch(this::isWorthAnAlarm)) {
            this.bellRest = BELL_REST;
            this.moves.start(Move.BELL);
            return true;
        }
        if (this.harpRest <= 0) {
            List<LivingEntity> takers = new ArrayList<>(this.harmony.friends(RANGE).stream().filter(friend -> GuardNote.of(friend) == null).toList());
            if (!takers.isEmpty()) {
                Util.shuffle(takers, this.random);
                this.audience = List.copyOf(takers.subList(0, Math.min(NOTES, takers.size())));
                this.harpRest = HARP_REST;
                this.moves.start(Move.HARP);
                return true;
            }
        }
        if (this.humRest <= 0 && sees && distance < HUM_RANGE) {
            this.victim = target;
            this.hidden = 0;
            this.moves.start(Move.THRUM);
            return true;
        }
        return false;
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.ZIP)) return;
        if (this.dashRest <= 0 && distance < BrassFlicker.TOO_CLOSE && this.getFirstPassenger() instanceof ZincFlicker && this.moves.idle() && this.dash.flee(target.position())) {
            this.dashRest = BrassFlicker.DASH_REST;
            return;
        }
        this.watch(this.moves.is(Move.THRUM) && this.victim != null ? this.victim : target);
        if (this.tickCount % 5 == 0 && this.isReady()) this.chooseInstrument(target, distance, sees);
        if (this.random.nextInt(140) == 0) this.side = -this.side;
        boolean plays = !this.moves.idle();
        Footwork.hold(this, target, distance, sees, NEAR, FAR, plays ? 0.4 : 0.85, this.side * (plays ? 0.25 : 0.55));
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (ticks == 0 && move != Move.ZIP && this.moves.phase() == 0) this.band.gather(level, move);
        switch (move) {
            case ZIP -> this.dash.perform(ticks);
            case BELL -> {
                if (ticks == CLANG) this.alarm(level);
                if (ticks >= BELL_END) this.rest(16);
            }
            case HARP -> {
                int string = (ticks - DIP) / PLUCK;
                if (ticks >= DIP && (ticks - DIP) % PLUCK == 0 && string < PLUCKS) {
                    float pitch = (float) Math.pow(2, (CHORD[string % CHORD.length] - 9) / 12.0);
                    this.playSound(Content.BRASS_HARP.get(), 1.3F, pitch);
                    this.band.note(pitch);
                    if (string % 2 == 0 && string / 2 < this.audience.size()) {
                        LivingEntity one = this.audience.get(string / 2);
                        this.harmony.send(level, this.position().add(0, 1.35, 0), one, 0.55, friend -> GuardNote.give(level, friend, 1));
                        this.band.echo((copper, more) -> {
                            if (one.isAlive()) this.harmony.send(level, ((CopperMob) copper).horn().bell(), one, 0.55, true, friend -> GuardNote.give(level, friend, 1 + more));
                        });
                    }
                }
                if (ticks >= HARP_END) this.rest(16);
            }
            case THRUM -> this.hum(level, ticks);
            default -> {
            }
        }
    }

    // The bell

    /** The sound reaches those far away a little later. */
    private void alarm(ServerLevel level) {
        this.playSound(Content.BRASS_BELL.get(), 4, 0.97F + this.random.nextFloat() * 0.06F);
        this.jolt();
        LivingEntity target = this.getTarget();
        List<LivingEntity> friends = this.harmony.friends(ALARM);
        for (LivingEntity friend : friends) this.harmony.whisper(friend, 1 + (int) (this.distanceTo(friend) / SOUND_PACE), to -> {
            this.empower(level, to, 0);
            level.sendParticles(Tune.FREE, to.getX(), to.getY() + to.getBbHeight() + 0.2, to.getZ(), 0, 0, 1, 0, 0.09);
            if (target != null && target.isAlive() && this.isIdle(to)) Orders.direct((Mob) to, target);
        });
        // Three blows of the horn after the one of the bell.
        for (int i = 0; i < 3; i++) this.band.note(1.12F, i * 7);
        this.band.echo((copper, more) -> {
            for (LivingEntity friend : friends) if (friend.isAlive()) this.harmony.whisper(friend, 1 + (int) (copper.distanceTo(friend) / SOUND_PACE), to -> this.empower(level, to, more));
        });
    }

    private void empower(ServerLevel level, LivingEntity to, int more) {
        Harmony.bless(to, MobEffects.MOVEMENT_SPEED, EMPOWERED, 1 + more, this);
        Harmony.bless(to, MobEffects.DIG_SPEED, EMPOWERED, more, this);
        Harmony.mend(to, EMPOWERED, 1 + more, this);
        Harmony.sparkle(level, to);
    }

    // The tuning fork

    private void hum(ServerLevel level, int ticks) {
        int phase = this.moves.phase();
        if (phase == 0) {
            if (ticks == 2) this.playSound(Content.BRASS_TIGHTEN.get(), 0.8F, 1);
            if (ticks < TIGHTEN) return;
            if (this.victim == null || !this.reaches(this.victim)) {
                this.quiet();
                return;
            }
            this.entityData.set(VICTIM, this.victim.getId());
            this.moves.nextPhase();
        } else if (phase == 1) {
            LivingEntity victim = this.victim;
            if (victim == null || ticks >= HUM || !this.reaches(victim)) {
                this.quiet();
                return;
            }
            // The first tick of a phase is number one here. What is heard of it comes from HumSound.
            if (ticks % REFRESH == 1) {
                int left = Math.min(HOLD, HUM - ticks + 2);
                int more = this.band.size();
                for (Hold hold : HOLDS) victim.addEffect(new MobEffectInstance(hold.effect, left, hold.amplifier + more), this);
            }
        } else if (ticks >= QUIET) this.rest(20);
    }

    private record Hold(Holder<MobEffect> effect, int amplifier) {
    }

    private static final List<Hold> HOLDS = List.of(new Hold(MobEffects.MOVEMENT_SLOWDOWN, 3), new Hold(MobEffects.BLINDNESS, 0), new Hold(MobEffects.WITHER, 0));

    private boolean reaches(LivingEntity victim) {
        this.hidden = this.hasLineOfSight(victim) ? 0 : this.hidden + 1;
        return victim.isAlive() && !victim.isSpectator() && victim.level() == this.level() && this.canAttack(victim) && this.distanceTo(victim) < HUM_LEASH && this.hidden < HIDDEN;
    }

    /** What the hum did to somebody ends with it. */
    private void release() {
        if (this.victim == null) return;
        if (this.entityData.get(VICTIM) >= 0) for (Hold hold : HOLDS) {
            // Not what they have from somewhere else.
            MobEffectInstance left = this.victim.getEffect(hold.effect);
            if (left != null && left.getAmplifier() >= hold.amplifier && left.getAmplifier() <= hold.amplifier + Ensemble.MOST && left.getDuration() <= HOLD) this.victim.removeEffect(hold.effect);
        }
        this.victim = null;
        this.entityData.set(VICTIM, -1);
    }

    private void quiet() {
        boolean hummed = this.moves.phase() == 1;
        this.release();
        this.humRest = HUM_REST;
        if (hummed) this.moves.nextPhase();
        else this.rest(20);
    }

    @Override
    public void standDown() {
        super.standDown();
        if (this.moves.is(Move.THRUM) && this.moves.phase() < 2) this.quiet();
    }

    /** A hit by anybody makes its rods lose their tune, whether they hum already or are about to. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!this.level().isClientSide && this.isAlive() && source.getEntity() != null && this.moves.is(Move.THRUM) && this.moves.phase() < 2) {
            this.quiet();
            this.jolt();
        }
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.isDeadOrDying()) this.release();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) this.release();
        super.remove(reason);
    }

    // Every tick

    @Override
    protected void serverTick(ServerLevel level) {
        this.bellRest--;
        this.harpRest--;
        this.humRest--;
        this.dashRest--;
        this.harmony.tick();
    }

    @Override
    protected float spinSpeed() {
        return this.moves.is(Move.THRUM) ? 0 : 1;
    }

    /** How far the rods around its head have gone by now while it plays the harp, as an angle around the model. */
    public static float whirl(float ticks) {
        return Mth.HALF_PI * ticks / PLUCK;
    }

    @Override
    protected void show() {
        if (!this.moves.is(Move.HARP)) return;
        int into = this.moves.ticks() - DIP;
        if (into < 0 || into >= PLUCK * PLUCKS || into % PLUCK != 1) return;
        double around = this.random.nextDouble() * Mth.TWO_PI, x = Math.cos(around), z = Math.sin(around);
        this.level().addParticle(Tune.FREE, this.getX() + x * 0.5, this.getY() + 1.3 + this.random.nextDouble() * 0.4, this.getZ() + z * 0.5, x * 0.06, 0.05, z * 0.06);
        Vec3 up = this.position().add(0, 1.9, 0);
        this.level().addParticle(Glint.glow(Metal.BRASS, 0.7F), up.x, up.y, up.z, x * 0.05, 0.03, z * 0.05);
    }
}

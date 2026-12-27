package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.Util;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ObjIntConsumer;
import java.util.stream.Stream;

/**
 * Hurts nobody. It plays for its friends, and when there are none it takes to its heels and whistles for all it is worth. Up to two of
 * copper play along and make all of this stronger, see {@link Ensemble}.
 */
public class BrassFlicker extends MetalFlicker {
    /** The chimes: ticks until its head is down between the rods, for each round of it, how many of those there are, and until it is up again. */
    public static final int DIP = 7, ROUND = 14, ROUNDS = 3, CHIME_END = DIP + ROUND * ROUNDS + 10;
    /** The flute: ticks until the pipes are up, from one pipe to the next one, how many times one pops up, and until all is over. */
    public static final int RAISED = 8, POP = 4, POPS = 10, FLUTE_END = RAISED + POP * POPS + 8;
    /** The whistle: when the notes come out. Its head is up for a second. */
    public static final int BLOW = 5, WHISTLE_END = 24;
    /** Its pipes, from the lowest to the highest. */
    public static final int PIPES = 4;
    /** What the pipes play, in half tones above the lowest one, and which pipe it is each time. */
    private static final int[] SCALE = {0, 4, 7, 12}, MELODY = {0, 1, 2, 3, 1, 2, 3, 0, 2, 3}, CHIMES = {0, 3, 5, 7, 10, 12};

    /** How long most of it lasts, and how long somebody is blind. */
    static final int LASTS = 160, BLIND = 80;
    /** How far its music is of use, and how close somebody has to be to be whistled at. */
    static final double RANGE = 14, SHRILL = 10;
    private static final double NEAR = 7, FAR = 13, SAFE = 20, LEASH = 14;
    /** How close somebody has to be for it to dash away, if there is a zinc Flicker on it, and how long it takes until it can do that again. */
    static final double TOO_CLOSE = 6;
    static final int DASH_REST = 45;
    private static final int CHIME_REST = 150, FLUTE_REST = 110, WHISTLE_REST = 90;

    private final Harmony harmony = new Harmony(this);
    private final Ensemble band = new Ensemble(this);
    private final Dash dash = new Dash(this, () -> this.rest(0));
    private List<LivingEntity> audience = List.of();
    private int chimeRest, fluteRest, whistleRest = 20, dashRest, side = 1;
    private boolean alone, blinds;

    public BrassFlicker(EntityType<? extends BrassFlicker> type, Level level) {
        super(type, level, Metal.BRASS);
        this.moveControl = new HopControl(this);
    }

    // Getting around

    /** Whether it has no time for a break between its hops. */
    boolean isHurried() {
        return this.alone && this.getTarget() != null;
    }

    void hop() {
        this.playSound(Content.BRASS_HOP.get(), 0.25F, 0.9F + this.random.nextFloat() * 0.35F);
    }

    // Whom it plays for

    private static boolean fights(LivingEntity friend) {
        // Zinc Flickers do not, but whoever they sit on may.
        return friend instanceof Player || friend instanceof ZincFlicker || friend instanceof Mob mob && mob.getTarget() != null;
    }

    /** Those who have not been given this yet. */
    private static List<LivingEntity> without(List<LivingEntity> friends, java.util.function.Predicate<LivingEntity> has) {
        return new ArrayList<>(friends.stream().filter(friend -> !has.test(friend)).toList());
    }

    private Stream<LivingEntity> enemies() {
        return this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SHRILL), other -> this.distanceTo(other) < SHRILL && BronzeFlicker.isEnemy(this, other)).stream();
    }

    private boolean chooseInstrument(List<LivingEntity> friends) {
        if (this.chimeRest <= 0) {
            List<LivingEntity> takers = without(friends, friend -> friend.hasEffect(Harmony.cure(friend)));
            if (!takers.isEmpty()) {
                Util.shuffle(takers, this.random);
                this.audience = List.copyOf(takers.subList(0, Math.min(3, takers.size())));
                this.chimeRest = CHIME_REST;
                this.moves.start(Move.CHIME);
                return true;
            }
        }
        if (this.fluteRest <= 0) {
            // Strength is wasted on those that do not fight.
            List<LivingEntity> takers = without(friends, friend -> friend.hasEffect(MobEffects.DAMAGE_BOOST) || !fights(friend) || friend instanceof BrassFlicker || friend instanceof BrassBlaze || friend instanceof GoldFlicker);
            if (!takers.isEmpty()) {
                this.audience = List.of(takers.get(this.random.nextInt(takers.size())));
                this.fluteRest = FLUTE_REST;
                this.moves.start(Move.FLUTE);
                return true;
            }
        }
        return false;
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.CHIME) || this.moves.is(Move.FLUTE)) {
            this.getNavigation().stop();
            this.watch(target);
            return;
        }
        if (this.moves.is(Move.ZIP)) return;
        if (this.dashRest <= 0 && distance < TOO_CLOSE && this.getFirstPassenger() instanceof ZincFlicker && this.moves.idle() && this.onGround() && this.dash.flee(target.position())) {
            this.dashRest = DASH_REST;
            return;
        }
        List<LivingEntity> friends = this.tickCount % 5 == 0 && this.isReady() ? this.harmony.friends(RANGE) : null;
        if (friends != null) {
            this.alone = friends.isEmpty();
            if (this.chooseInstrument(friends)) return;
            if ((this.alone || this.whistleRest <= 0) && this.enemies().findAny().isPresent()) this.moves.start(Move.WHISTLE);
        }
        Player owner = Bond.owner(this);
        if (this.random.nextInt(90) == 0) this.side = -this.side;
        if (owner != null && this.distanceTo(owner) > LEASH) this.approach(owner, 1.2);
        else if (this.alone) {
            if (distance < SAFE) Footwork.flee(this, target.position(), distance < 9 ? 1.3 : 1.1);
            else this.watch(target);
        } else if (distance < NEAR) Footwork.flee(this, target.position(), 1.15);
        else Footwork.hold(this, target, distance, sees, NEAR, FAR, 0.9, this.side * 0.6);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (ticks == 0 && move != Move.ZIP) this.band.gather(level, move);
        switch (move) {
            case ZIP -> this.dash.perform(ticks);
            case CHIME -> {
                // Each time its head comes by one of the rods.
                int into = ticks - DIP;
                if (into >= 0 && into < ROUND * ROUNDS && into % (ROUND / 4) == 0) this.sound(Content.BRASS_CHIME.get(), 0.9F, pitch(CHIMES[this.random.nextInt(CHIMES.length)]));
                if (ticks == DIP + ROUND) this.offer(level, this.voice(0.55), this.audience, 0.7, (to, more) -> {
                    Harmony.bless(to, MobEffects.MOVEMENT_SPEED, LASTS, more, this);
                    Harmony.mend(to, LASTS, 1 + more, this);
                    Harmony.sparkle(level, to);
                });
                if (ticks >= CHIME_END) this.rest(24);
            }
            case FLUTE -> {
                int pop = (ticks - RAISED) / POP;
                if (ticks >= RAISED && (ticks - RAISED) % POP == 0 && pop < POPS) this.sound(Content.BRASS_FLUTE.get(), 1, pitch(SCALE[pipe(pop)]));
                if (ticks == RAISED + POP * 4) this.offer(level, this.voice(1.5), this.audience, 0.7, (to, more) -> {
                    Harmony.bless(to, MobEffects.DAMAGE_BOOST, LASTS, 1 + more, this);
                    Harmony.sparkle(level, to);
                });
                if (ticks >= FLUTE_END) this.rest(24);
            }
            case WHISTLE -> {
                if (ticks == BLOW) {
                    this.playSound(Content.BRASS_WHISTLE.get(), 1.4F, 0.95F + this.random.nextFloat() * 0.1F);
                    // One time this and one time that. Monsters fight as well as ever when they are blind.
                    boolean blinds = this.blinds = !this.blinds;
                    this.offer(level, this.mouth(), this.enemies().sorted(Comparator.comparingDouble(this::distanceTo)).limit(12).toList(), 0.9, (to, more) -> {
                        // There is nothing darker than blind, so that lasts longer instead.
                        if (blinds && to instanceof Player) to.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND + BLIND * more / 2), this);
                        else to.addEffect(new MobEffectInstance(MobEffects.WITHER, LASTS, more), this);
                    });
                    // One long note, for which those of copper need three.
                    for (int i = 0; i < 3; i++) this.band.note(1.68F, i * 5);
                    this.whistleRest = WHISTLE_REST;
                }
                if (ticks >= WHISTLE_END) this.rest(this.alone ? 12 : 24);
            }
            default -> {
            }
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.playSound(sound, volume, pitch);
        this.band.note(pitch);
    }

    /** Sends a note to each of them. Those of copper that play along send some more, which do the same and are stronger. */
    private void offer(ServerLevel level, Vec3 from, List<LivingEntity> audience, double pace, ObjIntConsumer<LivingEntity> gift) {
        for (LivingEntity one : audience) this.harmony.send(level, from, one, pace, to -> gift.accept(to, 0));
        this.band.echo((copper, more) -> {
            for (LivingEntity one : audience) if (one.isAlive()) this.harmony.send(level, ((CopperMob) copper).horn().bell(), one, pace, true, to -> gift.accept(to, more));
        });
    }

    private static float pitch(int halfTones) {
        return (float) Math.pow(2, (halfTones - 6) / 12.0);
    }

    /** Which of the pipes pops up this time. */
    public static int pipe(int pop) {
        return MELODY[pop % MELODY.length];
    }

    private Vec3 voice(double height) {
        return this.position().add(0, height, 0);
    }

    /** The middle of its face while its head is up. */
    public Vec3 mouth() {
        return this.position().add(0, 1.62, 0).add(Vec3.directionFromRotation(this.getXRot(), this.getYHeadRot()).scale(0.32));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        this.chimeRest--;
        this.fluteRest--;
        this.whistleRest--;
        this.dashRest--;
        this.harmony.tick();
    }

    @Override
    public void standDown() {
        super.standDown();
        this.alone = false;
    }

    @Override
    protected float spinSpeed() {
        // The rods wait for whatever comes to touch them.
        return this.moves.is(Move.CHIME) || this.moves.is(Move.FLUTE) ? 0.25F : super.spinSpeed();
    }

    // Looks

    @Override
    protected void show() {
        int ticks = this.moves.ticks();
        if (this.moves.is(Move.CHIME)) {
            int into = ticks - DIP;
            if (into < 0 || into >= ROUND * ROUNDS || into % 4 != 0) return;
            // Out of the side of the rod that it has just touched.
            double around = this.inWorld(round(into)), x = Math.cos(around), z = Math.sin(around);
            this.note(this.getX() + x * 0.6, this.getY() + 0.55 + this.random.nextDouble() * 0.5, this.getZ() + z * 0.6, x * 0.07, 0.035, z * 0.07);
        } else if (this.moves.is(Move.FLUTE)) {
            int into = ticks - RAISED;
            if (into < 0 || into >= POP * POPS || into % POP != 1) return;
            Vec3 pipe = this.pipeEnd(pipe(into / POP));
            this.note(pipe.x, pipe.y, pipe.z, (pipe.x - this.getX()) * 0.05, 0.11, (pipe.z - this.getZ()) * 0.05);
        } else if (this.moves.is(Move.WHISTLE) && ticks >= BLOW && ticks < WHISTLE_END - 5 && ticks % 2 == 1) {
            Vec3 mouth = this.mouth(), way = Vec3.directionFromRotation(this.getXRot(), this.getYHeadRot()).scale(0.2).offsetRandom(this.random, 0.1F);
            this.note(mouth.x, mouth.y, mouth.z, way.x, way.y + 0.03, way.z);
        }
    }

    /** Turns an angle around the model into one in the world. */
    private double inWorld(float around) {
        return this.yBodyRot * Mth.DEG_TO_RAD - around;
    }

    /** The upper end of one of its pipes when that has popped up. */
    private Vec3 pipeEnd(int pipe) {
        double around = this.inWorld(pipe * Mth.HALF_PI + this.getSpin(1) * UPPER_SPEED);
        return this.position().add(Math.cos(around) * 0.44, 1.75, Math.sin(around) * 0.44);
    }

    /** Where its head is on its way around the chimes, as an angle around the model, this many ticks after it began. */
    public static float round(float ticks) {
        return Mth.TWO_PI * ticks / ROUND;
    }

    /** How fast the upper rods of a Flicker go around. */
    public static final float UPPER_SPEED = -0.09F * Mth.PI;

    private void note(double x, double y, double z, double xd, double yd, double zd) {
        this.level().addParticle(Tune.FREE, x, y, z, xd, yd, zd);
    }
}

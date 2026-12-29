package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Fights with a shield: two of its rods, crossed. It peeps over that, circles its target with a wall behind it if there is one, and waits. A blow
 * that comes in from the front is beaten aside, and answered with a slam that sends people flying. Then it stays right behind them and throws
 * the cross over and over, until somebody gets through to it. Many enemies at once get swept away, and the weakest of them gets leapt on.
 */
public class BronzeFlicker extends MetalFlicker {
    public enum Stance {
        /** There is nobody to fight. */
        CALM,
        /** Behind its cross. */
        GUARD,
        /** Goes after somebody. */
        PRESS,
        /** The same, and nothing makes it stop: somebody has been hiding behind a shield for too long. */
        RAGE
    }

    /** The two rods that make up the cross. */
    public static final int LEFT = 0, RIGHT = 2;
    /** Ticks of the swipe with which it beats a blow aside. */
    public static final int PARRY = 11;
    /** Slam: draws back, rams, and stands there for a moment. */
    public static final int DRAW = 5, LUNGE = 8, RECOVER = 9;
    /** When it lets go of the cross, and how long it takes to catch it. */
    public static final int THROW = 4, CATCH = 3;
    /** Snorts, the ticks from one to the next one, and when in that time they are heard. */
    public static final int SNORTS = 3, BEAT = 12, SNORT = 4;
    /** Swoop: winds up, turns all the way around, and comes to rest. */
    public static final int WIND = 6, SWING = 9, SWOOP_END = 23;
    /** Pounce: crouches, and later it strikes again and again. */
    public static final int CROUCH = 6, BLOW = 6, BLOW_LANDS = 3;
    /** How far the swoop reaches. */
    public static final double REACH = 3.6;

    /** How long no weapon works for somebody whose blow it has beaten aside. */
    private static final int COOLDOWN = 60;
    private static final float SLAM_DAMAGE = 4, SWOOP_DAMAGE = 4, LEAP_DAMAGE = 4, BLOW_DAMAGE = 2;
    private static final double SLAM_RANGE = 6, DASH = 0.78, THROW_RANGE = 11;
    /** Cosine of the angle up to which the cross covers its front, and of that at which somebody has lost sight of it. */
    private static final double COVERED = 0.3, UNSEEN = 0.45;
    /** Where it likes to stand while it waits. */
    private static final double CIRCLE = 4.2, CLOSEST = 2.7, FARTHEST = 6.8, WALL = 0.75;
    /** From this many on there are too many of them, and within this distance they count. */
    private static final int MANY = 3;
    private static final double CROWD = 8;
    /** Blows in a row that a shield has to stop until it has had enough. */
    private static final int REBUFFS = 3;
    /** For how long it goes for the same one. */
    private static final int FURY = 100;
    private static final double GRAVITY = 0.085;

    /** The stance, and whether the cross is on its way. */
    private static final EntityDataAccessor<Byte> SHIELD = SynchedEntityData.defineId(BronzeFlicker.class, EntityDataSerializers.BYTE);
    private static final int OUT = 4;
    private static final EntityDataAccessor<Integer> SPARES = SynchedEntityData.defineId(BronzeFlicker.class, EntityDataSerializers.INT);
    /** How much farther the swoop reaches with each cross that it has from others. */
    private static final double LONGER = 1.2;
    private final Spares spares = new Spares(this, SPARES);
    private double reach = REACH;
    @Nullable
    private BronzeCross cross;
    @Nullable
    private Phalanx phalanx;
    @Nullable
    private LivingEntity foe, counter, prey;
    @Nullable
    private Flung flung;
    @Nullable
    private Vec3 post;
    private Vec3 heading = Vec3.ZERO;
    private final Set<Entity> swept = new HashSet<>();
    private int side = 1, survey, rebuffs, crowdRest, fury;
    private boolean outnumbered, landed, fedUp;
    // Clients
    private final Rods.Arrival[] arrivals = new Rods.Arrival[2];

    public BronzeFlicker(EntityType<? extends BronzeFlicker> type, Level level) {
        super(type, level, Metal.BRONZE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELD, (byte) 0);
        builder.define(SPARES, 0);
    }

    /** The crosses that it has from those of tin. */
    public Spares spares() {
        return this.spares;
    }

    /** How far its swoop reaches. */
    public double reach() {
        return REACH + LONGER * this.spares.held();
    }

    public Stance stance() {
        return Stance.values()[this.entityData.get(SHIELD) & 3];
    }

    private void setStance(Stance stance) {
        this.entityData.set(SHIELD, (byte) (stance.ordinal() | this.entityData.get(SHIELD) & OUT));
    }

    /** Whether it has thrown the cross and not got it back yet. */
    public boolean isCrossOut() {
        return (this.entityData.get(SHIELD) & OUT) != 0;
    }

    private void setCross(@Nullable BronzeCross cross) {
        this.cross = cross;
        this.entityData.set(SHIELD, (byte) (this.stance().ordinal() | (cross == null ? 0 : OUT)));
    }

    // Whom it fights

    /** Whether this one is up against the mob, or against those it stands by. */
    static boolean isEnemy(Mob mob, LivingEntity other) {
        if (Combat.spares(mob, other) || !mob.canAttack(other)) return false;
        if (other == mob.getTarget() || other == mob.getLastHurtByMob()) return true;
        if (other instanceof Player) return Bond.of(mob) == null;
        if (other instanceof Mob foe && foe.getTarget() != null && (foe.getTarget() == mob || Bond.befriends(mob, foe.getTarget()))) return true;
        return Bond.of(mob) != null && other instanceof Enemy && !(other instanceof NeutralMob);
    }

    List<LivingEntity> enemies(double range) {
        return this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range, 4, range), other -> isEnemy(this, other) && this.distanceTo(other) < range && this.hasLineOfSight(other));
    }

    @Nullable
    LivingEntity weakest(double range) {
        return this.enemies(range).stream().min(Comparator.comparingDouble(enemy -> enemy.getHealth() + this.distanceTo(enemy) * 0.05)).orElse(null);
    }

    /** Whether somebody looks the other way. */
    private boolean isOutOfView(LivingEntity target) {
        Vec3 way = this.position().subtract(target.position()).multiply(1, 0, 1);
        return way.lengthSqr() > 0.04 && Vec3.directionFromRotation(0, target.getYHeadRot()).dot(way.normalize()) < UNSEEN;
    }

    // What it does about them

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        this.spares.fight(target, distance, sees);
        if (target != this.foe) {
            this.foe = target;
            this.rebuffs = 0;
            this.fedUp = false;
            this.post = null;
            if (this.stance() != Stance.GUARD) this.setStance(Stance.GUARD);
        }
        if (this.stance() == Stance.CALM) this.setStance(Stance.GUARD);
        switch (this.moves.current()) {
            case NONE -> {
            }
            case TOSS -> {
                this.pursue(target, distance, sees);
                return;
            }
            case CLANGOR -> {
                // After the last snort it stands its ground, so that they can catch up.
                if (this.outnumbered && this.moves.ticks() < SNORTS * BEAT) this.retreat();
                else this.getNavigation().stop();
                return;
            }
            case POUNCE -> {
                if (this.moves.phase() != 2) this.getNavigation().stop();
                return;
            }
            default -> {
                this.getNavigation().stop();
                return;
            }
        }
        if (this.isReady() && !this.isCrossOut() && this.isOutnumbered()) this.makeRoom();
        else if (this.stance() == Stance.GUARD) this.guard(target, distance, sees);
        else if (this.fedUp && this.isReady()) {
            this.fedUp = this.outnumbered = false;
            this.moves.start(Move.CLANGOR);
        } else {
            this.pursue(target, distance, sees);
            if (this.isReady() && !this.isCrossOut() && sees && distance < THROW_RANGE) this.moves.start(Move.TOSS);
        }
    }

    private boolean isOutnumbered() {
        return this.phalanx == null && this.stance() != Stance.RAGE && this.crowdRest <= 0 && this.enemies(CROWD).size() >= MANY;
    }

    private void makeRoom() {
        this.setStance(Stance.GUARD);
        this.outnumbered = true;
        this.moves.start(Move.CLANGOR);
    }

    private void guard(LivingEntity target, double distance, boolean sees) {
        if (this.phalanx != null) {
            this.phalanx.lead(this);
            return;
        }
        if (this.isReady() && !this.isCrossOut()) {
            if (sees && distance < SLAM_RANGE && Math.abs(target.getY() - this.getY()) < 2 && this.isOutOfView(target)) {
                this.counter = target;
                this.moves.start(Move.SLAM);
                return;
            }
        }
        this.circle(target, distance, sees);
    }

    /** Slowly around its target, and rather to where there is a wall behind it. */
    private void circle(LivingEntity target, double distance, boolean sees) {
        if (!sees || distance > FARTHEST + 1.5) {
            this.approach(target, 1);
            return;
        }
        Vec3 from = this.position().subtract(target.position());
        double angle = Math.atan2(from.z, from.x), far = from.horizontalDistance();
        if (--this.survey <= 0) {
            this.survey = 10 + this.random.nextInt(4);
            this.post = this.findWall(target, angle);
        }
        double ahead = 0.6 * this.side, radius = CIRCLE;
        if (this.post != null) {
            Vec3 to = this.post.subtract(target.position());
            ahead = Mth.wrapDegrees((Math.atan2(to.z, to.x) - angle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            radius = to.horizontalDistance();
            if (Math.abs(ahead) > 0.02) this.side = ahead > 0 ? 1 : -1;
        } else if (this.random.nextInt(160) == 0) this.side = -this.side;
        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle)), around = new Vec3(-out.z, 0, out.x);
        // Not through its target, if the wall is on the other side of that.
        Vec3 way = around.scale(Mth.clamp(ahead * far, -1, 1)).add(out.scale(Mth.clamp((radius - far) * 0.8, -1, 1)));
        // One that runs at it is not outrun by somebody who strolls.
        double pace = distance < CLOSEST ? 1.1 : 0.8;
        if (way.lengthSqr() < 0.01) this.getNavigation().stop();
        else this.glide(way.normalize(), pace * Math.min(way.length() + 0.25, 1));
    }

    /** The next place along its way around the target where it would have a wall behind it, or null if there is none. */
    @Nullable
    private Vec3 findWall(LivingEntity target, double angle) {
        Vec3 best = null, middle = target.position();
        double least = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            // It starts to look a little ahead, so that it keeps on moving along a long wall, and turns around at its end.
            double off = (i + 1) / 2 * (i % 2 == 0 ? -1 : 1) * Math.PI / 12 + this.side * 0.45, at = angle + off;
            Vec3 way = new Vec3(Math.cos(at), 0, Math.sin(at));
            double low = this.wall(target, middle.add(0, 0.6, 0), way), high = this.wall(target, middle.add(0, 1.3, 0), way), far = Math.min(low, high) - WALL;
            if (low < 0 || high < 0 || Math.abs(low - high) > 1.2 || far < CLOSEST || far > FARTHEST) continue;
            double cost = Math.abs(off - this.side * 0.45) + Math.abs(far - CIRCLE) * 0.06;
            if (cost >= least) continue;
            Vec3 place = middle.add(way.scale(far));
            if (GlideControl.step(this, BlockPos.containing(place.x, this.getY() + 0.1, place.z)) == null) continue;
            least = cost;
            best = place;
        }
        return best;
    }

    /** How far it is to something solid in this direction, or less than 0 if there is nothing. */
    private double wall(LivingEntity target, Vec3 from, Vec3 way) {
        BlockHitResult hit = SubLevels.clip(this.level(), new ClipContext(from, from.add(way.scale(FARTHEST + WALL)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? -1 : hit.getLocation().distanceTo(from);
    }

    /** Right behind whoever it is after. */
    private void pursue(LivingEntity target, double distance, boolean sees) {
        Footwork.hold(this, target, distance, sees, 2.2, 3.6, 1.35, this.side * 0.3);
    }

    /** Away from the middle of them all, with the cross in front. */
    private void retreat() {
        List<LivingEntity> crowd = this.enemies(CROWD);
        if (crowd.isEmpty()) return;
        Vec3 middle = crowd.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / crowd.size()), away = this.position().subtract(middle).multiply(1, 0, 1);
        this.glide(away.lengthSqr() < 0.01 ? this.getLookAngle().scale(-1) : away.normalize(), 0.75);
    }

    @Override
    public void standDown() {
        super.standDown();
        this.setStance(Stance.CALM);
        this.foe = null;
    }

    // Under the command of a blaze

    void join(@Nullable Phalanx phalanx) {
        this.phalanx = phalanx;
    }

    /** Leaps on somebody, whatever it was about to do. */
    void pounce(LivingEntity prey) {
        if (this.isDoused() || this.isCrossOut() || !this.canAttack(prey)) return;
        this.setTarget(prey);
        if (this.getTarget() != prey) return;
        this.foe = this.prey = prey;
        this.fury = 0;
        this.moves.start(Move.POUNCE);
    }

    boolean isPouncing() {
        return this.moves.is(Move.POUNCE);
    }

    // Behind the shield

    /** Whether the cross is in front of it. */
    public boolean isGuarding() {
        if (this.stance() != Stance.GUARD || this.isCrossOut() || this.isDoused() || !this.isAlive()) return false;
        return switch (this.moves.current()) {
            case NONE, PARRY, CLANGOR -> true;
            case SLAM -> this.moves.phase() < 2;
            default -> false;
        };
    }

    private boolean covers(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
        Vec3 way = from.subtract(this.position()).multiply(1, 0, 1);
        return way.lengthSqr() < 0.01 || Vec3.directionFromRotation(0, this.getYHeadRot()).dot(way.normalize()) > COVERED;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level() instanceof ServerLevel level && amount > 0 && this.isGuarding() && !this.isInvulnerableTo(source) && this.covers(source)) {
            this.parry(level, source);
            return false;
        }
        if (this.level() instanceof ServerLevel level && amount > 0 && !this.isInvulnerableTo(source)) {
            int cross = this.spares.covering(source);
            if (cross >= 0) {
                this.spares.stop(level, cross, source, amount);
                return false;
            }
        }
        if (!super.hurt(source, amount)) return false;
        // Whoever gets through to it makes it think again.
        if (this.stance() == Stance.PRESS && source.getEntity() != null) {
            this.setStance(Stance.GUARD);
            if (!this.moves.is(Move.TOSS)) this.rest(4);
        }
        return true;
    }

    private void parry(ServerLevel level, DamageSource source) {
        Vec3 at = this.grip();
        this.playSound(Content.BRONZE_CLANG.get(), 1.6F, 0.97F + this.random.nextFloat() * 0.06F);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.12, 0.12, 0.12, 0.4);
        level.sendParticles(Glint.glow(Metal.BRONZE, 1.4F), at.x, at.y, at.z, 5, 0.1, 0.1, 0.1, 0.08);
        this.jolt();
        Entity direct = source.getDirectEntity();
        if (source.getEntity() instanceof LivingEntity attacker && !Combat.spares(this, attacker)) {
            if (direct == attacker && attacker instanceof Player player) Rattled.rattle(player, COOLDOWN);
            this.counter = attacker;
            if (this.phalanx == null && attacker != this.getTarget() && this.canAttack(attacker)) this.setTarget(attacker);
        }
        if (!this.moves.is(Move.SLAM) && !this.moves.is(Move.CLANGOR)) this.moves.start(Move.PARRY);
    }

    // Attacks

    private float strength() {
        return (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** It hits somebody with the cross, and learns whether they are behind a shield. */
    boolean lands(LivingEntity victim, DamageSource source, float damage) {
        boolean shield = victim.isBlocking(), hurt = victim.hurt(source, this.strength() * damage);
        if (hurt) this.rebuffs = 0;
        else if (shield && victim.isAlive() && ++this.rebuffs >= REBUFFS && victim == this.foe && this.stance() != Stance.RAGE) {
            this.setStance(Stance.RAGE);
            this.fedUp = true;
        }
        return hurt;
    }

    /** Where it holds the cross. */
    Vec3 grip() {
        return this.position().add(0, 0.75, 0).add(Vec3.directionFromRotation(0, this.getYHeadRot()).scale(0.55));
    }

    boolean owns(BronzeCross cross) {
        return cross.number() == 0 ? this.cross == cross : this.spares.owns(cross);
    }

    void caught(BronzeCross cross) {
        if (cross.number() > 0) {
            this.spares.caught(cross);
            return;
        }
        this.setCross(null);
        this.playSound(Content.BRONZE_CATCH.get(), 0.8F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        switch (move) {
            case PARRY -> {
                if (ticks < PARRY) return;
                LivingEntity attacker = this.counter;
                boolean near = attacker != null && attacker.isAlive() && this.distanceTo(attacker) < (this.phalanx == null ? SLAM_RANGE : 3.2) && this.hasLineOfSight(attacker);
                if (this.isOutnumbered()) this.makeRoom();
                else if (near) this.moves.start(Move.SLAM);
                else this.rest(3);
            }
            case SLAM -> this.slam(level, ticks);
            case TOSS -> this.toss(level, target, ticks);
            case CLANGOR -> this.clang(level, ticks);
            case SWOOP -> this.swoop(level, ticks);
            case POUNCE -> this.leap(level, target, ticks);
            default -> {
            }
        }
    }

    private void slam(ServerLevel level, int ticks) {
        LivingEntity target = this.counter != null && this.counter.isAlive() ? this.counter : this.getTarget();
        if (this.moves.phase() == 0) {
            if (target != null) {
                this.watch(target);
                this.heading = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
            }
            if (ticks < DRAW) return;
            if (target == null || this.heading.lengthSqr() < 0.5) {
                this.rest(6);
                return;
            }
            this.landed = false;
            this.moves.nextPhase();
            this.playSound(Content.BRONZE_SLAM.get(), 1, 0.95F + this.random.nextFloat() * 0.1F);
        }
        if (this.moves.phase() == 1) {
            if (target != null) this.heading = Combat.turn(this.heading, target.position().subtract(this.position()).multiply(1, 0, 1).normalize(), 0.3);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(this.heading.scale(0.9)).inflate(0.25, 0, 0.25))) {
                if (Combat.spares(this, victim)) continue;
                this.landed = true;
                boolean blocked = victim.isBlocking(), hurt = this.lands(victim, this.damageSources().mobAttack(this), SLAM_DAMAGE / 3);
                boolean immune = victim.isInvulnerable() || victim instanceof Player player && player.getAbilities().invulnerable;
                if (!immune) this.flung = Flung.fling(this, victim, this.heading, hurt ? 1 : blocked ? 0.45 : 0.8);
                Vec3 at = Combat.center(victim).subtract(this.heading.scale(victim.getBbWidth() / 2));
                level.sendParticles(Glint.glow(Metal.BRONZE, 1.6F), at.x, at.y, at.z, 5, 0.1, 0.2, 0.1, 0.1);
                level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.15, 0.25, 0.15, 0.35);
            }
            if (this.landed) {
                this.playSound(Content.BRONZE_HIT.get(), 1.3F, 0.95F + this.random.nextFloat() * 0.1F);
                this.jolt();
            } else if (ticks < LUNGE && !(ticks > 1 && this.horizontalCollision)) {
                this.setDeltaMovement(this.heading.x * DASH, this.getDeltaMovement().y, this.heading.z * DASH);
                this.hasImpulse = true;
                return;
            }
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.15, 1, 0.15));
            this.moves.nextPhase();
            return;
        }
        if (this.moves.phase() < 2 || ticks < RECOVER) return;
        // Those in a line stay there.
        boolean chases = this.landed && this.phalanx == null && this.stance() == Stance.GUARD;
        this.counter = null;
        if (chases) this.setStance(Stance.PRESS);
        this.rest(this.landed ? 1 : 12);
    }

    private void toss(ServerLevel level, @Nullable LivingEntity target, int ticks) {
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks < THROW) return;
                if (target == null || !target.isAlive()) {
                    this.rest(4);
                    return;
                }
                BronzeCross cross = new BronzeCross(this, this.grip(), target);
                this.setCross(cross);
                level.addFreshEntity(cross);
                this.playSound(Content.BRONZE_THROW.get(), 1, 0.92F + this.random.nextFloat() * 0.16F);
                this.moves.nextPhase();
            }
            case 1 -> {
                if (!this.isCrossOut()) this.moves.nextPhase();
            }
            default -> {
                if (ticks < CATCH) return;
                this.rest(this.stance() == Stance.GUARD ? 4 : 0);
            }
        }
    }

    /** Beats its rods together and snorts, so that everybody knows that it is about to get serious. */
    private void clang(ServerLevel level, int ticks) {
        if (ticks % BEAT == SNORT && ticks < SNORTS * BEAT) {
            this.playSound(Content.BRONZE_SNORT.get(), 1.4F, (this.outnumbered ? 1 : 0.88F) + this.random.nextFloat() * 0.08F);
            this.jolt();
            Vec3 look = Vec3.directionFromRotation(0, this.getYHeadRot()), nose = this.position().add(0, 0.85, 0).add(look.scale(0.45)), aside = new Vec3(-look.z, 0, look.x);
            for (int nostril = -1; nostril <= 1; nostril += 2) {
                Vec3 way = look.scale(0.16).add(aside.scale(nostril * 0.07)).add(0, -0.05, 0);
                for (int i = 0; i < 3; i++) level.sendParticles(i == 0 ? ParticleTypes.CLOUD : Glint.flame(Metal.BRONZE, 0.8F), nose.x + aside.x * nostril * 0.12, nose.y, nose.z + aside.z * nostril * 0.12, 0, way.x, way.y, way.z, 0.7 + i * 0.35);
            }
        }
        if (ticks < SNORTS * BEAT) return;
        if (!this.outnumbered) {
            this.rest(0);
            return;
        }
        // It waits for most of them to come close, and less and less patiently.
        int near = this.enemies(this.reach()).size(), late = ticks - SNORTS * BEAT;
        if (near >= MANY || near > 0 && late > 14 || late > 50) this.moves.start(Move.SWOOP);
    }

    /** All the way around. */
    private void swoop(ServerLevel level, int ticks) {
        if (ticks <= 1) {
            this.swept.clear();
            this.reach = this.reach();
        }
        if (ticks == WIND) this.playSound(Content.BRONZE_SWOOP.get(), 1.3F, 0.95F + this.random.nextFloat() * 0.1F);
        if (ticks > WIND && ticks <= WIND + SWING) {
            double from = swing(ticks - 1), to = swing(ticks), start = (this.yBodyRot + 90) * Mth.DEG_TO_RAD;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(this.reach, 0.6, this.reach))) {
                Vec3 way = victim.position().subtract(this.position()).multiply(1, 0, 1);
                double far = way.length() - victim.getBbWidth() / 2;
                if (far > this.reach || this.swept.contains(victim) || Combat.spares(this, victim) || !this.hasLineOfSight(victim)) continue;
                double ahead = Mth.positiveModulo(Math.atan2(way.z, way.x) - start, Mth.TWO_PI), half = far <= 0 ? Math.PI : Math.asin(Math.min(1, victim.getBbWidth() / 2 / way.length()));
                if (ahead - half > to || ahead + half < from) continue;
                this.swept.add(victim);
                if (this.lands(victim, this.damageSources().mobAttack(this), SWOOP_DAMAGE / 3)) this.playSound(Content.BRONZE_HIT.get(), 1, 0.95F + this.random.nextFloat() * 0.2F);
                victim.knockback(0.9, -way.x, -way.z);
                victim.hurtMarked = true;
                level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.2, 0.2, 0.2, 0.3);
            }
        }
        if (ticks < SWOOP_END) return;
        LivingEntity weakest = this.weakest(CROWD + 2);
        this.crowdRest = 30;
        if (weakest != null) this.pounce(weakest);
        if (!this.moves.is(Move.POUNCE)) this.rest(6);
    }

    /** How far the swoop has got after so many ticks, in radians. */
    public static double swing(double ticks) {
        double share = Mth.clamp((ticks - WIND) / SWING, 0, 1);
        return share * share * (3 - 2 * share) * Mth.TWO_PI;
    }

    private void leap(ServerLevel level, @Nullable LivingEntity target, int ticks) {
        this.fury++;
        // Whoever hits it meanwhile has to wait.
        if (this.prey != null && this.prey.isAlive() && target != this.prey) this.setTarget(target = this.prey);
        if (target != null) this.watch(target);
        if (target == null || !target.isAlive() || this.fury > FURY || this.distanceTo(target) > 14) {
            this.settle();
            return;
        }
        double gap = this.distanceTo(target) - target.getBbWidth() / 2;
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks < CROUCH) return;
                Vec3 way = target.position().add(target.getKnownMovement().multiply(4, 0, 4)).subtract(this.position());
                double time = Mth.clamp(way.horizontalDistance() / 0.8, 7, 15);
                // Onto their head, more or less.
                this.heading = new Vec3(way.x / time, Math.max((way.y + target.getBbHeight() * 0.35) / time + GRAVITY * time / 2, 0.35), way.z / time);
                this.playSound(Content.BRONZE_LEAP.get(), 1.1F, 0.95F + this.random.nextFloat() * 0.1F);
                this.moves.nextPhase();
                this.fly(this.heading);
            }
            case 1 -> {
                boolean reached = gap < 1.1 && Math.abs(target.getY() - this.getY()) < 1.6;
                if (!reached && ticks < 22 && !(ticks > 2 && (this.onGround() || this.isInWater()))) {
                    this.heading = this.heading.subtract(0, GRAVITY, 0);
                    this.fly(this.heading);
                    return;
                }
                this.fly(new Vec3(0, Math.min(this.getDeltaMovement().y, 0), 0));
                if (gap < 1.9) this.smash(level, target, LEAP_DAMAGE);
                this.moves.nextPhase();
            }
            default -> {
                if (gap > 3.4 && this.onGround()) {
                    // They got away. Not for long.
                    this.moves.start(Move.POUNCE);
                    return;
                }
                if (gap > 1.2) this.approach(target, 1.6);
                else this.getNavigation().stop();
                if (ticks % BLOW == BLOW_LANDS && gap < 2.2 && this.hasLineOfSight(target)) this.smash(level, target, BLOW_DAMAGE);
            }
        }
    }

    private void smash(ServerLevel level, LivingEntity target, float damage) {
        if (this.lands(target, this.damageSources().source(Content.POMMEL, this), damage / 3)) {
            Vec3 at = Combat.center(target);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.3, at.z, 6, 0.2, 0.2, 0.2, 0.25);
            level.sendParticles(Glint.glow(Metal.BRONZE, 1), at.x, at.y + 0.3, at.z, 2, 0.1, 0.1, 0.1, 0.05);
        }
        this.playSound(Content.BRONZE_STRIKE.get(), 1, 0.9F + this.random.nextFloat() * 0.2F);
        this.jolt();
    }

    /** Behind the shield again. */
    private void settle() {
        if (this.stance() != Stance.RAGE) this.setStance(Stance.GUARD);
        this.crowdRest = 30;
        this.rest(5);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        if (this.isRemoved()) return;
        if (this.isDoused()) this.spares.drop();
        else this.spares.tick(level);
        this.crowdRest--;
        if (this.flung != null && this.flung.tick(level)) this.flung = null;
        if (this.cross != null && this.cross.isRemoved()) this.setCross(null);
        if (this.cross != null && !this.moves.is(Move.TOSS)) this.cross.comeHome();
    }

    @Override
    protected void show() {
        super.show();
        this.spares.clientTick();
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (!this.spares.handle(event)) super.handleEntityEvent(event);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.isDeadOrDying()) this.spares.drop();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) this.spares.drop();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.spares.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.spares.load(tag);
    }

    // Through the air

    private boolean flies() {
        return this.moves.is(Move.POUNCE) && this.moves.phase() == 1;
    }

    private void fly(Vec3 movement) {
        this.setDeltaMovement(movement);
        this.hasImpulse = true;
    }

    @Override
    protected boolean floatsDown() {
        return !this.flies();
    }

    @Override
    protected void customServerAiStep() {
        Vec3 movement = this.getDeltaMovement();
        super.customServerAiStep();
        if (this.flies()) this.setDeltaMovement(movement);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.flies() && this.isControlledByLocalInstance()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.calculateEntityAnimation(true);
        } else super.travel(input);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        super.lerpTo(x, y, z, yRot, xRot, this.flies() || this.moves.is(Move.SLAM) ? 1 : steps);
    }

    // Looks

    /** The cross is about to be back in its place. */
    void arrive(BronzeCross cross) {
        Vec3 at = cross.position().add(cross.middle());
        if (cross.number() > 0) {
            for (int i = 0; i < 2; i++) this.spares.arrive(cross.number() * 2 - 2 + i, at, turn(cross.heading(), cross.spin(1), i));
            return;
        }
        for (int i = 0; i < 2; i++) this.arrivals[i] = new Rods.Arrival(at, turn(cross.heading(), cross.spin(1), i), this.tickCount);
    }

    /** How a rod of the cross is turned while that spins through the air like a disc. */
    public static Quaternionf turn(Vec3 heading, float spin, int rod) {
        float yaw = (float) Math.atan2(heading.x, heading.z);
        return new Quaternionf().rotationY(yaw).rotateZ(0.45F).rotateY(spin + rod * Mth.HALF_PI).rotateX(Mth.HALF_PI);
    }

    /** Where a rod of the cross, 0 or 1, was a moment ago, if it has just come back. */
    @Nullable
    public Rods.Arrival arrival(int rod) {
        Rods.Arrival arrival = this.arrivals[rod];
        if (arrival != null && this.tickCount - arrival.since() > Rods.ARRIVAL) arrival = this.arrivals[rod] = null;
        return arrival;
    }

    @Override
    protected float spinSpeed() {
        return this.stance() == Stance.CALM ? super.spinSpeed() : this.stance() == Stance.GUARD ? 0.6F : 1.7F;
    }
}

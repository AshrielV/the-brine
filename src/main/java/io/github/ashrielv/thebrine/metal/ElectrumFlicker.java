package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Circles somebody and shoots lightning that no shield stops. If they come too close, or get too far away, it is somewhere else all of a
 * sudden. That takes a lot out of it: until it is bright again it can do neither.
 */
public class ElectrumFlicker extends MetalFlicker implements ElectrumMob {
    private static final EntityDataAccessor<Boolean> SURGE = SynchedEntityData.defineId(ElectrumFlicker.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> VEILED = SynchedEntityData.defineId(ElectrumFlicker.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPENT = SynchedEntityData.defineId(ElectrumFlicker.class, EntityDataSerializers.BOOLEAN);
    /** Where it is about to be, seen from where it is. */
    private static final EntityDataAccessor<Vector3f> WAY = SynchedEntityData.defineId(ElectrumFlicker.class, EntityDataSerializers.VECTOR3);
    /** Ticks until it has made up its mind where to shoot, until it does, and until it is done. */
    public static final int AIMED = 11, FIRE = 15, END = 24;
    /** Ticks until it is bright again. */
    public static final int RECOVER = 40;
    /** How far in front of its eyes the lightning starts. */
    public static final double MUZZLE = 0.72;
    private static final double RANGE = 14, CLOSE = 3.4, FAR = 10.5;
    /** How far it gets at once. */
    private static final double SHORTEST = 4, LONGEST = 9;
    private static final float DAMAGE = 4;
    private static final int REST = 14, LOST = 15, CORNERED = 60;

    private final Surge surge = new Surge(this, SURGE);
    private final Cloak cloak = new Cloak(this, VEILED);
    private final Fade glow = new Fade(0.07F, 1);
    private int side = 1, sideTicks, lost, spent, cornered;
    private boolean startled;
    private Vec3 aim = Vec3.ZERO, landing = Vec3.ZERO;

    public ElectrumFlicker(EntityType<? extends ElectrumFlicker> type, Level level) {
        super(type, level, Metal.ELECTRUM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SURGE, false);
        builder.define(VEILED, false);
        builder.define(SPENT, false);
        builder.define(WAY, new Vector3f());
    }

    @Override
    public Surge surge() {
        return this.surge;
    }

    @Override
    public Cloak cloak() {
        return this.cloak;
    }

    public boolean isSpent() {
        return this.entityData.get(SPENT);
    }

    /** How bright it is: 1 as usual, and 0 just after it was somewhere else. Only clients keep count. */
    public float glow(float partialTick) {
        return this.glow.get(partialTick);
    }

    /** Where it is about to be, seen from where it is, or where it was, once it is there. */
    public Vec3 way() {
        return new Vec3(this.entityData.get(WAY));
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.moves.is(Move.BLINK)) {
            this.getNavigation().stop();
            return;
        }
        this.lost = sees && distance < FAR ? 0 : this.lost + 1;
        boolean crowded = distance < CLOSE, startled = this.startled && crowded;
        this.startled = false;
        this.cornered--;
        if (!this.isSpent() && !this.isDoused()) {
            // A blow makes it forget what it was about to do.
            boolean away = startled || crowded && this.cornered <= 0 && this.moves.idle() && this.random.nextInt(5) == 0;
            if (away || this.moves.idle() && this.lost > LOST && this.tickCount % 5 == 0) {
                if (this.leave(target, away)) return;
                if (away) this.cornered = CORNERED;
            }
        }
        if (this.isReady() && !this.isSpent() && sees && distance < RANGE && (!crowded || this.cornered > 0)) this.moves.start(Move.ZAP);
        if (--this.sideTicks <= 0 || this.horizontalCollision && this.sideTicks < 20) {
            this.side = -this.side;
            this.sideTicks = 30 + this.random.nextInt(50);
        }
        Footwork.hold(this, target, distance, sees, 5.5, 9.5, this.moves.is(Move.ZAP) ? 0.75 : 1.1, this.side * 0.95);
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.BLINK) {
            this.blink(level, ticks);
            return;
        }
        LivingEntity target = this.getTarget();
        if (ticks == 1) this.playSound(Content.ELECTRUM_CHARGE.get(), 0.9F, 1);
        // From then on, whoever keeps moving gets out of its way.
        if (ticks <= AIMED) this.aim = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
        if (ticks == FIRE) this.zap(level);
        if (ticks >= END) this.rest(REST + this.random.nextInt(10));
    }

    private void zap(ServerLevel level) {
        Vec3 eyes = this.getEyePosition(), from = eyes.add(this.aim.scale(MUZZLE));
        HitResult hit = Combat.ray(this, eyes, this.aim, RANGE + 3);
        Vec3 to = hit.getLocation().add(this.aim.scale(hit instanceof EntityHitResult ? 0.15 : 0));
        if (to.distanceToSqr(eyes) < 1) from = eyes.add(this.aim.scale(0.2));
        this.discharge(level, from, to, 1, 4, 4);
        this.playSound(Content.ELECTRUM_ZAP.get(), 1.4F, 0.97F + this.random.nextFloat() * 0.06F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, hit.getType() == HitResult.Type.MISS ? 3 : 12, 0.05, 0.05, 0.05, 0.3);
        if (hit instanceof EntityHitResult entity) entity.getEntity().hurt(this.damageSources().source(Content.SHOCK, this), DAMAGE * this.surge.boost());
    }

    // Somewhere else

    private boolean leave(LivingEntity target, boolean away) {
        Vec3 to = this.landing(target, away);
        if (to == null || !(this.level() instanceof ServerLevel level)) return false;
        this.landing = to;
        this.lost = 0;
        this.startled = false;
        this.entityData.set(WAY, to.subtract(this.position()).toVector3f());
        this.getNavigation().stop();
        this.moves.start(Move.BLINK);
        this.cloak.beginJump();
        // Nothing tells where it goes if nobody can see it.
        if (!this.cloak.isVeiled()) Arc.strike(level, Combat.center(this), to.add(0, this.getBbHeight() / 2, 0), Arc.VANISH, 2, 7);
        this.playSound(Content.ELECTRUM_BLINK.get(), 1, 1);
        return true;
    }

    /** The lightning gets there first, and then it follows. */
    private void blink(ServerLevel level, int ticks) {
        this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
        if (this.moves.phase() > 0) {
            if (ticks >= Arc.APPEAR) this.rest(0);
            return;
        }
        if (ticks < Arc.VANISH) return;
        Vec3 middle = Combat.center(this);
        if (!this.cloak.isVeiled()) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, middle.x, middle.y, middle.z, 14, 0.15, 0.3, 0.15, 0.3);
            level.sendParticles(ParticleTypes.SMOKE, middle.x, middle.y, middle.z, 8, 0.15, 0.3, 0.15, 0.01);
        }
        // Somebody may have put something there in the meantime.
        if (level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(this.landing))) {
            this.cloak.jump(this.landing);
            this.teleportTo(this.landing.x, this.landing.y, this.landing.z);
            this.resetFallDistance();
        }
        this.spent = RECOVER;
        this.entityData.set(SPENT, true);
        this.moves.nextPhase();
        this.playSound(Content.ELECTRUM_APPEAR.get(), 0.8F, 1);
    }

    /** A place to stand not far away, with nothing in between: farther from its target, or closer to them and in sight of them. */
    @Nullable
    private Vec3 landing(LivingEntity target, boolean away) {
        Vec3 from = this.position(), middle = Combat.center(this), way = target.position().subtract(from).multiply(1, 0, 1), best = null;
        double now = way.length(), most = Double.NEGATIVE_INFINITY;
        way = now < 0.05 ? new Vec3(1, 0, 0) : way.scale(1 / now);
        if (away) way = way.scale(-1);
        for (int i = 0; i < 32; i++) {
            Vec3 to = from.add(way.yRot((this.random.nextFloat() - 0.5F) * (away ? 3.2F : 2.6F)).scale(SHORTEST + this.random.nextDouble() * (LONGEST - SHORTEST)));
            Vec3 ground = this.ground(BlockPos.containing(to));
            if (ground == null || !Combat.isClear(this, middle, ground.add(0, this.getBbHeight() / 2, 0))) continue;
            double distance = ground.distanceTo(target.position());
            boolean sees = Combat.isClear(this, ground.add(0, this.getEyeHeight(), 0), target.getEyePosition());
            if (away ? distance < now + 1.5 : distance < 3.5 || !sees && distance > now - 2) continue;
            double worth = (sees ? 5 : 0) - Math.abs(distance - (away ? 8.5 : 6.5));
            if (worth <= most) continue;
            most = worth;
            best = ground;
        }
        return best;
    }

    @Nullable
    private Vec3 ground(BlockPos pos) {
        for (int y = 3; y >= -4; y--) {
            BlockPos at = pos.above(y);
            if (WalkNodeEvaluator.getPathTypeStatic(this, at) != PathType.WALKABLE || !this.isWithinRestriction(at)) continue;
            Vec3 feet = at.getBottomCenter();
            if (this.level().noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(feet))) return feet;
        }
        return null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getDirectEntity() instanceof LivingEntity) this.startled = true;
        if (hurt) this.surge.strikeBack(source);
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        this.surge.tick();
        this.cloak.tick();
        if (this.level().isClientSide || this.spent <= 0 || --this.spent > 0) return;
        this.entityData.set(SPENT, false);
    }

    @Override
    protected void show() {
        boolean dim = this.isSpent();
        float before = this.glow.get(1);
        this.glow.tick(dim ? 0 : 1);
        // It lights up again.
        if (!dim && before < 1 && this.presence(1) > 0.6F && this.random.nextInt(2) == 0) this.addParticle(ParticleTypes.ELECTRIC_SPARK, 0.05);
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * Mth.lerp(this.glow.get(1), 0.45F, 1);
    }

    /** It does not slide over there. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (Arc.jumps(this, x, y, z)) steps = 1;
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }
}

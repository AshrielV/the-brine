package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * What a mithril blaze leaves behind when it is fast: an image of itself, which folds up into a spark after a while. That flies at somebody, never quite
 * straight, and takes everything away from them that helps them. Those for its owner take away what harms them instead, and do not hurt.
 */
public class Afterimage extends Projectile {
    /** Whose image it is, and after how many ticks it becomes a spark. */
    private static final EntityDataAccessor<Integer> SOURCE = SynchedEntityData.defineId(Afterimage.class, EntityDataSerializers.INT), TURNS = SynchedEntityData.defineId(Afterimage.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GIFT = SynchedEntityData.defineId(Afterimage.class, EntityDataSerializers.BOOLEAN);
    /** Ticks it takes to fold up. */
    public static final int FOLD = 7;
    /** How many of the places where it has been clients remember. */
    public static final int TRAIL = 9;
    private static final float DAMAGE = 2;
    private static final int LIFE = 90;
    /** Blocks per tick, how much it turns in one, in radians, and how far it swerves. */
    private static final double SLOWEST = 0.18, FASTEST = 0.62, TURN = 0.13, SWERVE = 0.34;

    @Nullable
    private LivingEntity target;
    private Vec3 heading = new Vec3(0, 1, 0), last = Vec3.ZERO;
    private float phase, rhythm;
    private final Deque<Vec3> trail = new ArrayDeque<>();

    public Afterimage(EntityType<? extends Afterimage> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    private Afterimage(MithrilBlaze blaze, @Nullable LivingEntity target, Vec3 at, int turns, boolean gift) {
        this(Content.AFTERIMAGE.get(), blaze.level());
        this.setOwner(blaze);
        Bond.lend(blaze, this);
        this.target = target;
        this.setPos(at.x, at.y - this.getBbHeight() / 2, at.z);
        this.setOldPosAndRot();
        this.entityData.set(SOURCE, blaze.getId());
        this.entityData.set(TURNS, turns);
        this.entityData.set(GIFT, gift);
        this.phase = this.random.nextFloat() * 6.28F;
        this.rhythm = 0.45F + this.random.nextFloat() * 0.25F;
    }

    /** An image of all of it. */
    Afterimage(MithrilBlaze blaze, @Nullable LivingEntity target, int turns) {
        this(blaze, target, Combat.center(blaze), turns, false);
    }

    /** Only a spark, for a friend. */
    Afterimage(MithrilBlaze blaze, LivingEntity friend, Vec3 at) {
        this(blaze, friend, at, 1, true);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(SOURCE, 0);
        this.entityData.define(TURNS, 20);
        this.entityData.define(GIFT, false);
    }

    /** The number of the one that it looks like. */
    public int source() {
        return this.entityData.get(SOURCE);
    }

    public boolean isGift() {
        return this.entityData.get(GIFT);
    }

    /** Ticks since it is a spark, or until then if that is negative. */
    public float sparks(float partialTick) {
        return this.tickCount + partialTick - this.entityData.get(TURNS);
    }

    /** Where it has been, the latest first. Only clients know. */
    public Iterable<Vec3> trail() {
        return this.trail;
    }

    @Override
    public void tick() {
        super.tick();
        int age = this.tickCount - this.entityData.get(TURNS);
        if (this.level() instanceof ServerLevel level) {
            if (age >= 0) this.fly(level, age);
            return;
        }
        if (age < 0) return;
        this.trail.addFirst(this.getBoundingBox().getCenter());
        if (this.trail.size() > TRAIL) this.trail.removeLast();
        this.setPos(this.position().add(this.getDeltaMovement()));
        if (this.random.nextInt(2) == 0) this.level().addParticle(Glint.glow(Metal.MITHRIL, 0.45F), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, -0.01, 0);
    }

    private void fly(ServerLevel level, int age) {
        boolean gift = this.isGift();
        if (age == 0) {
            // Off to any side at first, but not down.
            this.heading = new Vec3(this.random.nextGaussian(), 0.4 + this.random.nextDouble(), this.random.nextGaussian()).normalize();
            this.playSound(Content.MITHRIL_SPARK.get(), 0.8F, 0.9F + this.random.nextFloat() * 0.25F);
        } else if (this.getDeltaMovement().distanceToSqr(this.last) > 1.0E-4) {
            // Somebody has beaten it aside, or blown it off course.
            this.heading = this.getDeltaMovement().normalize();
            this.target = null;
        }
        if (this.target != null && (!this.target.isAlive() || this.target.level() != level)) this.target = null;
        if (age > LIFE || this.target == null && gift) {
            this.burst(level);
            return;
        }
        double speed = Math.min(SLOWEST + age * 0.035, FASTEST), near = 1;
        if (this.target != null) {
            Vec3 way = Combat.center(this.target).subtract(this.getBoundingBox().getCenter());
            this.heading = Combat.turn(this.heading, way.normalize(), gift ? 0.1 + age * 0.02 : TURN);
            near = Math.min(way.length() / 3, 1);
        }
        // It swerves around the way that it wants to go, less when it is almost there.
        Vec3 side = Math.abs(this.heading.y) > 0.95 ? new Vec3(1, 0, 0) : this.heading.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(this.heading);
        float beat = this.phase + age * this.rhythm;
        Vec3 swerve = side.scale(Math.cos(beat) * SWERVE).add(up.scale(Math.cos(beat * 1.37F + 1) * SWERVE * 0.7)).scale(near);
        this.setDeltaMovement(this.last = this.heading.scale(speed).add(swerve));
        this.hasImpulse = true;
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        // Nothing keeps it from its owner.
        if (gift && hit instanceof BlockHitResult) hit = BlockHitResult.miss(this.position(), this.getDirection(), this.blockPosition());
        if (hit.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hit)) this.onHit(hit);
        if (this.isRemoved()) return;
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (this.isGift()) return entity == this.target;
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        if (hit.getEntity() instanceof LivingEntity victim) {
            if (this.isGift()) cleanse(level, victim, MobEffectCategory.HARMFUL);
            else {
                DamageSource source = this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null);
                boolean shielded = victim.isDamageSourceBlocked(source);
                victim.hurt(source, DAMAGE);
                // It does not matter whether something else has just hurt them.
                if (!shielded) cleanse(level, victim, MobEffectCategory.BENEFICIAL);
            }
        } else hit.getEntity().hurt(this.damageSources().mobProjectile(this, null), DAMAGE);
    }

    /** Takes all effects of this kind away from somebody. */
    private static void cleanse(ServerLevel level, LivingEntity victim, MobEffectCategory what) {
        boolean any = false;
        for (MobEffectInstance effect : List.copyOf(victim.getActiveEffects())) {
            if (effect.getEffect().getCategory() != what || !victim.removeEffect(effect.getEffect())) continue;
            any = true;
            int color = effect.getEffect().getColor();
            // It rises from them and is gone.
            level.sendParticles(Glint.glow(color, 0xFFFFFF, 0.9F), victim.getX(), victim.getY(0.6), victim.getZ(), 10, victim.getBbWidth() * 0.4, victim.getBbHeight() * 0.25, victim.getBbWidth() * 0.4, 0.05);
        }
        if (any) victim.playSound(Content.MITHRIL_CLEANSE.get(), 1, 1);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) this.burst(level);
    }

    private void burst(ServerLevel level) {
        level.sendParticles(Glint.glow(Metal.MITHRIL, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 7, 0.05, 0.05, 0.05, 0.07);
        level.sendParticles(Glint.spark(Metal.MITHRIL, 0.8F), this.getX(), this.getY(0.5), this.getZ(), 6, 0.05, 0.05, 0.05, 0.15);
        this.discard();
    }

    /** It is much larger as an image, and what it draws behind it is long. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(2.5);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}

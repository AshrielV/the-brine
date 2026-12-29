package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** An arc of fire that spreads out from where the Flicker stood. The entity itself stays there, only its front moves. */
public class FlameWave extends Projectile {
    /** How far to either side the arc reaches, in degrees, and how many rays it is made of. Walls and water stop each ray on its own. */
    public static final float SPREAD = 38;
    public static final int RAYS = 13;
    public static final float RANGE = 7;
    private static final float SPEED = 0.55F;
    private static final int LIFE = Mth.ceil(RANGE / SPEED), BURN_SECONDS = 3;
    /** Half the height of the flames, and how thick the front is. */
    private static final double HEIGHT = 0.7, DEPTH = 0.9;

    private final Set<Entity> scorched = new HashSet<>();
    @Nullable
    private float[] reach;

    public FlameWave(EntityType<? extends FlameWave> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    FlameWave(Flicker owner, Vec3 from, Vec3 aim) {
        this(Content.FLAME_WAVE.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        float pitch = (float) Mth.clamp(-Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG, -50, 50);
        this.setRot((float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90, pitch);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    /** How far the front has come. */
    public float front(float partialTick) {
        return Math.min((this.tickCount + partialTick) * SPEED, RANGE);
    }

    /** From 0 for a wave that has just begun to 1 for one that has burnt out. */
    public float age(float partialTick) {
        return Math.min((this.tickCount + partialTick) / LIFE, 1);
    }

    /** The direction of a ray, one block forward. */
    public Vec3 ray(float index) {
        float yaw = this.getYRot() + SPREAD * (2 * index / (RAYS - 1) - 1);
        return Vec3.directionFromRotation(0, yaw).add(0, -Math.tan(this.getXRot() * Mth.DEG_TO_RAD), 0);
    }

    /** How far a ray gets before it hits something. */
    public float reach(int ray) {
        if (this.reach == null) {
            this.reach = new float[RAYS];
            for (int i = 0; i < RAYS; i++) {
                Vec3 end = this.position().add(this.ray(i).scale(RANGE));
                Vec3 hit = SubLevels.clip(this.level(), new ClipContext(this.position(), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, this)).getLocation();
                this.reach[i] = (float) hit.subtract(this.position()).horizontalDistance();
            }
        }
        return this.reach[ray];
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > LIFE) {
            if (!this.level().isClientSide) this.discard();
        } else if (this.level().isClientSide) this.spark();
        else this.scorch();
    }

    private void scorch() {
        Flicker owner = this.getOwner() instanceof Flicker flicker ? flicker : null;
        float front = this.front(0), damage = owner == null ? 3 : (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource source = this.damageSources().source(Content.SCORCH, this, owner);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(front + 1))) {
            if (this.scorched.contains(entity) || Bond.spares(this, entity) || !this.touches(entity, front)) continue;
            this.scorched.add(entity);
            ignite(entity, source, damage, BURN_SECONDS);
        }
    }

    /** Sets someone on fire, unless they shrug it off. */
    static void ignite(LivingEntity entity, DamageSource source, float damage, int seconds) {
        int before = entity.getRemainingFireTicks();
        entity.igniteForSeconds(seconds);
        if (!entity.hurt(source, damage)) entity.setRemainingFireTicks(before);
    }

    private boolean touches(LivingEntity entity, float front) {
        Vec3 offset = entity.position().subtract(this.position());
        double distance = offset.horizontalDistance(), halfWidth = entity.getBbWidth() / 2;
        if (distance - halfWidth > front || distance + halfWidth < front - DEPTH - SPEED) return false;
        float angle = Mth.wrapDegrees((float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90 - this.getYRot());
        double margin = distance < halfWidth + 0.3 ? 180 : Math.asin(Math.min(halfWidth / distance, 1)) * Mth.RAD_TO_DEG;
        if (Math.abs(angle) > SPREAD + margin) return false;
        int ray = Mth.clamp(Math.round((angle / SPREAD + 1) / 2 * (RAYS - 1)), 0, RAYS - 1);
        if (this.reach(ray) < distance - halfWidth - 0.2) return false;
        double flames = this.getY() + this.ray(ray).y * distance;
        return entity.getBoundingBox().minY - HEIGHT < flames && entity.getBoundingBox().maxY + HEIGHT > flames;
    }

    private void spark() {
        float front = this.front(1);
        for (int i = 0; i < 7; i++) {
            int ray = this.random.nextInt(RAYS);
            if (front > this.reach(ray)) continue;
            Vec3 direction = this.ray(ray), pos = this.position().add(direction.scale(front - this.random.nextFloat() * 0.8));
            ParticleOptions particle = i < 3 ? ParticleTypes.FLAME : i == 3 && this.random.nextBoolean() ? ParticleTypes.LAVA : ParticleTypes.SMOKE;
            this.level().addParticle(particle, pos.x, pos.y - 0.3 + this.random.nextFloat() * 0.8, pos.z, direction.x * 0.12, 0.03, direction.z * 0.12);
        }
    }

    /** Projectiles turn to where they fly. This one stands still, so it would forget where it points. */
    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64;
    }

    /** The arc is much bigger than the entity. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(RANGE + 1);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}

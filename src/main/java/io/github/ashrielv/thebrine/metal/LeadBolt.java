package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.HashSet;
import java.util.Set;

/** A rod as long as a block and a half that still glows from being welded. It goes through everybody and through several blocks, the fewer the harder they are, until it is melted away. */
public class LeadBolt extends Projectile {
    static final double SPEED = 1.8;
    private static final float DAMAGE = 30;
    /** How much hardness it goes through, how much each block takes of that at least, and how much somebody does. */
    static final float HARDNESS = 12;
    private static final float LEAST = 0.4F, FLESH = 3;
    private static final int LIFE = 90, MOST = 24;

    private float left = HARDNESS;
    private final Set<Integer> struck = new HashSet<>();

    public LeadBolt(EntityType<? extends LeadBolt> type, Level level) {
        super(type, level);
    }

    LeadBolt(LeadBlaze owner, Vec3 from, Vec3 direction) {
        this(Content.LEAD_BOLT.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from);
        this.setDeltaMovement(direction.scale(SPEED));
        this.setYRot((float) (Math.atan2(direction.x, direction.z) * 180 / Math.PI));
        this.setXRot((float) (Math.atan2(direction.y, direction.horizontalDistance()) * 180 / Math.PI));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 movement = this.getDeltaMovement();
        if (this.level() instanceof ServerLevel level) {
            // Several things may be in its way in one tick.
            for (int i = 0; i < MOST && !this.isRemoved(); i++) {
                HitResult hit = SubLevels.getHitResultOnMoveVector(this, this::canHitEntity);
                if (hit.getType() == HitResult.Type.MISS) break;
                if (EventHooks.onProjectileImpact(this, hit)) break;
                if (hit instanceof EntityHitResult entity) this.strike(level, entity.getEntity());
                else if (hit instanceof BlockHitResult block && !this.drill(level, block.getBlockPos())) this.melt(level, SubLevels.real(level, block).getLocation());
            }
            if (this.isRemoved()) return;
            if (this.tickCount > LIFE) this.melt(level, this.position());
        } else {
            for (int i = 0; i < 10; i++) {
                Vec3 at = this.position().add(movement.scale(this.random.nextDouble()));
                this.level().addParticle(Glint.flame(Metal.IRON, 1 + this.random.nextFloat() * 0.7F), at.x + this.random.nextGaussian() * 0.15, at.y + this.random.nextGaussian() * 0.15,
                        at.z + this.random.nextGaussian() * 0.15, movement.x * 0.1, movement.y * 0.1, movement.z * 0.1);
            }
        }
        this.setPos(this.position().add(movement));
    }

    private void strike(ServerLevel level, Entity victim) {
        this.struck.add(victim.getId());
        this.left -= FLESH;
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        victim.hurt(this.damageSources().mobProjectile(this, owner), DAMAGE);
        this.playSound(Content.LEAD_SMACK.get(), 1.6F, 0.6F);
        if (this.left <= 0) this.melt(level, this.position());
    }

    /** Returns whether it gets through there. */
    private boolean drill(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness > this.left || !EventHooks.canEntityGrief(level, this.getOwner())) return false;
        this.left -= Math.max(hardness, LEAST);
        level.destroyBlock(pos, true, this.getOwner());
        // Whatever is still there after that, it does not get through.
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** All that is left of it are a few drops. */
    private void melt(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.02);
        level.sendParticles(Glint.flame(Metal.IRON, 1.4F), at.x, at.y, at.z, 24, 0.25, 0.25, 0.25, 0.1);
        this.playSound(Content.LEAD_IMPACT.get(), 1.8F, 0.7F);
        this.playSound(SoundEvents.LAVA_EXTINGUISH, 0.8F, 0.8F);
        this.discard();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !this.struck.contains(entity.getId()) && !Combat.sparesFrom(this, entity);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SoulFire;
import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A quick little charge of blue fire. With Soul Fire'd it sets people on real soul fire. */
public class SoulCharge extends AbstractHurtingProjectile {
    /** Blocks per tick. */
    static final double PACE = 1.5;
    private static final float DAMAGE = 4;
    private static final int BURN = 4, LIFE = 60;

    /** The game insists on something here, and nothing comes from a block of air. */
    private static final ParticleOptions NO_TRAIL = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AIR.defaultBlockState());

    public SoulCharge(EntityType<? extends SoulCharge> type, Level level) {
        super(type, level);
    }

    SoulCharge(BoneBlaze owner, Vec3 from, Vec3 direction) {
        this(Content.SOUL_CHARGE.get(), owner.level());
        this.setOwner(owner);
        Bond.lend(owner, this);
        this.setPos(from.x, from.y - this.getBbHeight() / 2, from.z);
        this.setOldPosAndRot();
        this.setDeltaMovement(direction.scale(PACE));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (this.tickCount > LIFE) this.discard();
            return;
        }
        for (int i = 0; i < 3; i++) {
            Vec3 at = this.position().subtract(this.getDeltaMovement().scale(i / 3.0));
            this.level().addParticle(i == 0 && this.tickCount % 2 == 0 ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + this.getBbHeight() / 2, at.z, 0, 0.01, 0);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !Combat.sparesFrom(this, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.level().isClientSide) return;
        Entity victim = hit.getEntity();
        if (victim.hurt(Game.source(this.level(), Content.SOUL_CHARGE_DAMAGE, this, this.getOwner()), DAMAGE)) SoulFire.ignite(victim, BURN);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(0.5), this.getZ(), 10, 0.1, 0.1, 0.1, 0.07);
        this.discard();
    }

    /** It is blue all by itself. The game would draw ordinary fire over it. */
    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected float getInertia() {
        return 1;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return NO_TRAIL;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}

/*
 * Ported from EmberEntity of Dry Twigs by AshrielV, MIT.
 * It belongs to a Flicker, hurts whom it hits, and only starts fires where mobs may change the world.
 */
package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** A glowing ember that flies like the ones that lava spits out, and lights a fire where it lands. */
public class Ember extends Projectile {
    private static final double GRAVITY = 0.03, DRAG = 0.98, REACH = 0.3;
    private static final int MAX_LIFE = 120, BURN_SECONDS = 4;
    private static final float DAMAGE = 2;

    public Ember(EntityType<? extends Ember> type, Level level) {
        super(type, level);
    }

    /** Throws embers up in all directions, the first of them at the target. */
    static void fountain(ServerLevel level, Flicker flicker, int count) {
        LivingEntity target = flicker.getTarget();
        double start = flicker.getRandom().nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < count; i++) {
            double yaw = start + Mth.TWO_PI * (i + flicker.getRandom().nextDouble() * 0.6) / count;
            double speed = 0.07 + flicker.getRandom().nextDouble() * 0.11, rise = 0.36 + flicker.getRandom().nextDouble() * 0.14;
            if (i == 0 && target != null) {
                Vec3 offset = target.position().subtract(flicker.position());
                yaw = Mth.atan2(offset.z, offset.x);
                speed = Math.min(offset.horizontalDistance() / 24, 0.25);
            }
            Ember ember = new Ember(Content.EMBER.get(), level);
            ember.setOwner(flicker);
            Bond.lend(flicker, ember);
            ember.setPos(flicker.getX(), flicker.getY(1) + 0.1, flicker.getZ());
            ember.setDeltaMovement(Math.cos(yaw) * speed, rise, Math.sin(yaw) * speed);
            level.addFreshEntity(ember);
        }
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 movement = this.getDeltaMovement().add(0, -GRAVITY, 0);
        if (this.level() instanceof ServerLevel level && this.hitsSomeone(level, movement)) {
            this.discard();
            return;
        }
        this.setDeltaMovement(movement);
        this.move(MoverType.SELF, movement);
        this.setDeltaMovement(this.getDeltaMovement().scale(DRAG));

        if (!(this.level() instanceof ServerLevel level)) {
            if (this.random.nextFloat() < Math.min(0.6F, this.tickCount / 20F)) this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
            return;
        }
        boolean landed = this.onGround() || this.horizontalCollision || this.verticalCollision;
        if (this.isInWaterOrRain() || this.isInLava() || this.tickCount > MAX_LIFE) this.discard();
        else if (landed) {
            this.light(level);
            this.discard();
        }
    }

    private boolean hitsSomeone(ServerLevel level, Vec3 movement) {
        Flicker owner = this.getOwner() instanceof Flicker flicker ? flicker : null;
        AABB path = this.getBoundingBox().expandTowards(movement).inflate(REACH);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, path, entity -> entity.isAlive() && !entity.isSpectator() && !entity.fireImmune())) {
            if (Bond.spares(this, entity)) continue;
            FlameWave.ignite(entity, Game.source(this.level(), Content.SCORCH, this, owner), DAMAGE, BURN_SECONDS);
            return true;
        }
        return false;
    }

    /** Fire would never go out while doFireTick is off, so then it lights none. */
    private void light(ServerLevel level) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK) || !ForgeEventFactory.getMobGriefingEvent(level, this.getOwner())) return;
        BlockPos pos = this.blockPosition();
        for (BlockPos fire : new BlockPos[]{pos, pos.above()}) {
            if (!BaseFireBlock.canBePlacedAt(level, fire, Direction.UP)) continue;
            level.setBlock(fire, BaseFireBlock.getState(level, fire), Block.UPDATE_ALL_IMMEDIATE);
            return;
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64;
    }
}

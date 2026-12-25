/*
 * Ported from DeepOneMageEntity and DeepOneBaseEntity of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: made to work for the Brine, without the trading, summoning and reputation, and it goes
 * after targets that hide.
 */
package io.github.ashrielv.thebrine.entity;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Strafes around its target and throws waves and water bolts at it. Spins into anything that comes too close. */
public final class MageCombat {
    static final int RELEASE_TICK = 16;
    private static final int PATIENCE_WITHOUT_SIGHT = 10;

    private final Brine brine;
    private int spinCooldown;
    private int castCooldown;
    private int unseen;
    private int nextPath;
    @Nullable
    private Vec3 strafeTarget;

    MageCombat(Brine brine) {
        this.brine = brine;
    }

    void coolDown() {
        if (this.spinCooldown > 0) this.spinCooldown--;
        if (this.castCooldown > 0) this.castCooldown--;
    }

    /** Called every other tick while there is a target. */
    public void fight(LivingEntity target) {
        Brine brine = this.brine;
        RandomSource random = brine.getRandom();
        brine.yBodyRot = brine.getYRot();
        boolean sees = brine.hasLineOfSight(target);
        this.unseen = sees ? 0 : this.unseen + 1;
        double distance = brine.distanceTo(target);
        float width = brine.getBbWidth() + target.getBbWidth();

        if (distance > 20 + width || this.unseen > PATIENCE_WITHOUT_SIGHT) {
            this.approach(target);
        } else if (distance < 2 + width && this.spinCooldown <= 0) {
            if (brine.getMove() == Move.NONE) {
                brine.setMove(Move.SPIN);
                this.spinCooldown = 1000 + random.nextInt(60);
            }
        } else {
            boolean there = this.strafeTarget == null || this.strafeTarget.distanceTo(brine.position()) < 4;
            if (there || brine.getNavigation().isDone()) {
                Vec3 possible = target.position().add(random.nextInt(20) - 10, random.nextInt(2), random.nextInt(20) - 10);
                if (!this.isBlocked(brine.getEyePosition(), possible)) {
                    this.strafeTarget = possible;
                    brine.getNavigation().moveTo(possible.x, possible.y, possible.z, 1.5);
                }
            }
            if (this.castCooldown <= 0 && brine.getMove() == Move.NONE && sees) {
                brine.setMove(Move.CAST);
                brine.playSound(Content.BRINE_CAST.get());
                this.castCooldown = 30 + random.nextInt(20);
            }
        }
        brine.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), 30, 10);
    }

    private void approach(LivingEntity target) {
        this.strafeTarget = null;
        if (this.brine.tickCount < this.nextPath && !this.brine.getNavigation().isDone()) return;
        this.nextPath = this.brine.tickCount + 20;
        Vec3 lookout = this.unseen > 0 && this.brine.isInWaterOrBubble() && !target.isInWaterOrBubble() ? this.findLookout(target) : null;
        if (lookout == null) this.brine.getNavigation().moveTo(target, 1.2);
        else this.brine.getNavigation().moveTo(lookout.x, lookout.y, lookout.z, 1.5);
    }

    /** The closest place it can find at the surface from where it can see someone on the shore. */
    @Nullable
    private Vec3 findLookout(LivingEntity target) {
        RandomSource random = this.brine.getRandom();
        Vec3 best = null;
        for (int i = 0; i < 16; i++) {
            int x = this.brine.getBlockX() + random.nextInt(49) - 24, z = this.brine.getBlockZ() + random.nextInt(49) - 24;
            if (!this.brine.level().hasChunk(x >> 4, z >> 4)) continue;
            BlockPos surface = this.brine.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
            Vec3 pos = Vec3.atBottomCenterOf(surface);
            if (!this.brine.level().getFluidState(surface.below()).is(FluidTags.WATER)) continue;
            if (best != null && best.distanceToSqr(this.brine.position()) < pos.distanceToSqr(this.brine.position())) continue;
            if (!this.isBlocked(pos.add(0, this.brine.getEyeHeight(), 0), target.getEyePosition())) best = pos;
        }
        return best;
    }

    public void stop() {
        this.strafeTarget = null;
        this.unseen = 0;
        this.nextPath = 0;
    }

    private boolean isBlocked(Vec3 from, Vec3 to) {
        return this.brine.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.brine)).getType() != HitResult.Type.MISS;
    }

    void act(Move move, int tick) {
        LivingEntity target = this.brine.getTarget();
        if (move == Move.SPIN) {
            this.brine.setDeltaMovement(this.brine.getDeltaMovement().scale(0.6));
            if (target != null) this.brine.addDeltaMovement(target.position().subtract(this.brine.position()).normalize().scale(0.1));
            if (tick % 6 == 0) {
                for (LivingEntity entity : this.brine.level().getEntitiesOfClass(LivingEntity.class, this.brine.getBoundingBox().inflate(2, 0, 2))) {
                    if (!this.brine.spares(entity)) this.strike(entity, 0.4F, 1);
                }
            }
        } else if (move == Move.CAST && target != null && target.isAlive()) {
            if (tick == RELEASE_TICK) this.release(target);
            this.brine.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), 180, 10);
        }
    }

    private void strike(LivingEntity target, float multiplier, float knockback) {
        if (!this.brine.hasLineOfSight(target)) return;
        float damage = (float) this.brine.getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier;
        target.hurt(this.brine.damageSources().mobAttack(this.brine), damage);
        target.knockback(knockback * multiplier, this.brine.getX() - target.getX(), this.brine.getZ() - target.getZ());
        Entity vehicle = target.getVehicle();
        if (vehicle != null) {
            vehicle.setDeltaMovement(target.getDeltaMovement());
            vehicle.hurt(this.brine.damageSources().mobAttack(this.brine), damage);
        }
    }

    private void release(LivingEntity target) {
        RandomSource random = this.brine.getRandom();
        if (random.nextBoolean()) {
            Vec3 toTarget = target.position().subtract(this.brine.position());
            float yaw = (float) (-Mth.atan2(toTarget.x, toTarget.z) * Mth.RAD_TO_DEG);
            for (int i = -2; i <= 2; i++) {
                Wave wave = new Wave(this.brine, Mth.floor(this.brine.distanceTo(target)) + 10);
                wave.moveTo(this.brine.getX(), target.getY(), this.brine.getZ(), yaw + i * 10, 0);
                this.brine.level().addFreshEntity(wave);
            }
        } else {
            WaterBolt bolt = new WaterBolt(this.brine, target);
            Vec3 aim = new Vec3(target.getX() - this.brine.getX(), target.getY(1 / 3.0) - bolt.getY(), target.getZ() - this.brine.getZ());
            bolt.setBubbling(random.nextBoolean());
            bolt.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.67, aim.z, 0.6F, 30);
            this.brine.level().addFreshEntity(bolt);
        }
    }
}

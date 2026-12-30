package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** What the attacks of the metal ones have in common. */
final class Combat {
    private Combat() {
    }

    /** Whether the attacks of this mob pass someone by: itself, those its owner protects, and for a wild one the other monsters. One in a pylon that nobody has placed is not on their side. */
    static boolean spares(@Nullable Entity attacker, Entity entity) {
        if (entity == attacker || entity.isSpectator() || !entity.isAlive()) return true;
        if (attacker == null) return false;
        Turret turret = Turret.of(attacker);
        if (turret != null) return !turret.isAfter(entity);
        return Bond.of(attacker) != null ? Bond.protects(attacker, entity) : attacker instanceof Mob mob && mob.isAddedToLevel() && entity instanceof Enemy && mob.getTarget() != entity;
    }

    /** The same for what it shoots, which may outlive it. */
    static boolean sparesFrom(Projectile shot, Entity entity) {
        Entity shooter = shot.getOwner();
        return spares(shooter != null ? shooter : shot, entity);
    }

    /** Whether something flies there that this mob had better not get hit by. Those of its friends do not count, nor those of its kind that go past it anyway. */
    static boolean isThreat(Mob mob, Projectile shot) {
        if (!shot.isAlive() || shot.getType().is(Content.CANNOT_BE_BATTED) || shot instanceof Scrap scrap && !scrap.isThrown()) return false;
        Entity shooter = shot.getOwner();
        return shooter == null || shooter != mob && !Bond.befriends(mob, shooter) && !(shooter instanceof MetalMob && spares(shooter, mob));
    }

    /** Those that are stuck somewhere may still think that they fly. */
    static boolean flies(Projectile shot) {
        return shot.getDeltaMovement().lengthSqr() >= 0.02 && (shot.tickCount <= 1 || shot.position().distanceToSqr(shot.xo, shot.yo, shot.zo) >= 0.002);
    }

    /** Ticks until this would hit somebody if it went on like that, or far too many if it would miss. */
    static double arrival(Projectile shot, Vec3 movement, LivingEntity target) {
        Vec3 way = Combat.center(target).subtract(shot.getBoundingBox().getCenter());
        double time = way.dot(movement) / movement.lengthSqr(), reach = target.getBbHeight() / 2 + 0.35;
        if (time <= 0 || way.subtract(movement.scale(time)).length() > reach) return Double.MAX_VALUE;
        return Math.max(0, time - reach / movement.length());
    }

    /** Whether something that has just moved this far touched another one on its way, or came this close to it. A box around all of the way would be much too big if it is a slanted one. */
    static boolean brushes(Entity mover, Vec3 moved, Entity other, double margin) {
        Vec3 to = center(mover), from = to.subtract(moved);
        AABB box = other.getBoundingBox().inflate(mover.getBbWidth() / 2 + margin, mover.getBbHeight() / 2, mover.getBbWidth() / 2 + margin);
        return box.contains(to) || box.contains(from) || box.clip(from, to).isPresent();
    }

    static Vec3 center(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    /** The same for one that may be on a sub-level of Sable, like armor stands and snow golems are. */
    static Vec3 realCenter(Entity entity) {
        return SubLevels.outside(entity.level(), entity.blockPosition(), center(entity));
    }

    /** Where a ray ends for the eye: in the middle of whomever it hits. */
    static Vec3 end(HitResult hit, Vec3 from, Vec3 direction) {
        return hit instanceof EntityHitResult entity ? from.add(direction.scale(realCenter(entity.getEntity()).distanceTo(from))) : hit.getLocation();
    }

    static boolean isClear(Entity viewer, Vec3 from, Vec3 to) {
        return viewer.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS;
    }

    /** Hands over everyone whom one of the evenly spread arms has passed over during this tick. */
    static void sweep(Mob mob, Spinner spinner, int arms, double reach, Consumer<LivingEntity> hit) {
        for (LivingEntity entity : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach, 0.2, reach))) {
            double dx = entity.getX() - mob.getX(), dz = entity.getZ() - mob.getZ(), distance = Math.sqrt(dx * dx + dz * dz), radius = entity.getBbWidth() / 2;
            if (distance - radius > reach || spares(mob, entity)) continue;
            double bearing = Mth.atan2(dz, dx), half = distance <= radius ? Math.PI : Math.asin(radius / distance);
            for (int arm = 0; arm < arms; arm++) {
                // How far the arm still had to go to the middle of this one when the tick began.
                double ahead = Mth.positiveModulo(bearing - spinner.from() - arm * Mth.TWO_PI / arms + half, Mth.TWO_PI) - half;
                if (ahead > spinner.speed() + half) continue;
                if (isClear(mob, center(mob), center(entity))) hit.accept(entity);
                break;
            }
        }
    }

    /** Hands over everyone inside a cone who is not behind a wall. */
    static void cone(Mob mob, Vec3 from, Vec3 direction, double range, double halfAngle, Consumer<LivingEntity> hit) {
        for (LivingEntity entity : mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(range))) {
            Vec3 to = center(entity), way = to.subtract(from);
            double distance = way.length(), radius = Math.max(entity.getBbWidth(), entity.getBbHeight()) / 2;
            if (distance - radius > range || spares(mob, entity)) continue;
            double angle = distance < 0.01 ? 0 : Math.acos(Mth.clamp(way.dot(direction) / distance, -1, 1));
            double margin = distance <= radius ? Math.PI : Math.asin(radius / distance);
            if (angle < halfAngle + margin && isClear(mob, from, to)) hit.accept(entity);
        }
    }

    /** The first thing that a ray hits. Walls stop it, and so does whoever stands in the way, except for friends. */
    static HitResult ray(Mob mob, Vec3 from, Vec3 direction, double range) {
        HitResult wall = SubLevels.clip(mob.level(), new ClipContext(from, from.add(direction.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(mob.level(), mob, from, wall.getLocation(), new AABB(from, wall.getLocation()).inflate(1),
                other -> other instanceof LivingEntity && other.isPickable() && !spares(mob, other), 0.25F);
        if (entity == null) return wall;
        // The game only says whom it has hit, and that their feet are there.
        Vec3 middle = realCenter(entity.getEntity());
        return new EntityHitResult(entity.getEntity(), entity.getEntity().getBoundingBox().clip(from, wall.getLocation()).orElse(from.add(direction.scale(middle.distanceTo(from)))));
    }

    /** Hurts someone with metal fire. It only burns those that it hurts. */
    static boolean scorch(LivingEntity entity, Entity direct, @Nullable Entity attacker, float damage, int seconds) {
        int before = entity.getRemainingFireTicks();
        entity.igniteForSeconds(seconds);
        if (entity.hurt(direct.damageSources().source(Content.SCORCH, direct, attacker), damage)) return true;
        entity.setRemainingFireTicks(before);
        return false;
    }

    /** Lights a fire here, where mobs may change the world. Fire would never go out while doFireTick is off, so then it lights none. */
    static void light(ServerLevel level, @Nullable Entity arsonist, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK) || !EventHooks.canEntityGrief(level, arsonist)) return;
        for (BlockPos fire : new BlockPos[]{pos, pos.above()}) {
            if (!BaseFireBlock.canBePlacedAt(level, fire, Direction.UP)) continue;
            level.setBlock(fire, BaseFireBlock.getState(level, fire), Block.UPDATE_ALL_IMMEDIATE);
            return;
        }
    }

    /** Turns a direction towards another one by at most this many radians. */
    static Vec3 turn(Vec3 from, Vec3 to, double limit) {
        double angle = Math.acos(Mth.clamp(from.dot(to), -1, 1));
        if (angle <= limit) return to;
        return from.scale(Math.sin(angle - limit)).add(to.scale(Math.sin(limit))).normalize();
    }
}

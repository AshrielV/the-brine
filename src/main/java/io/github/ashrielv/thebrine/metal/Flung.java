package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Somebody whom a shield has sent flying. If there is something hard in their way, that hurts once more. */
final class Flung {
    private static final double FORCE = 1.1, LIFT = 0.4;
    private static final float DAMAGE = 4;
    /** Ticks for which they are fast enough to get hurt. */
    private static final int FAST = 14;
    private final Mob thrower;
    private final LivingEntity victim;
    private final Vec3 way;
    private int ticks;

    private Flung(Mob thrower, LivingEntity victim, Vec3 way) {
        this.thrower = thrower;
        this.victim = victim;
        this.way = way;
    }

    /** @return the one in the air, or null if they are too heavy for that */
    static Flung fling(Mob thrower, LivingEntity victim, Vec3 way, double strength) {
        double force = FORCE * strength * Math.max(0, 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (force <= 0 || !victim.isAlive()) return null;
        Vec3 flat = way.multiply(1, 0, 1).normalize();
        victim.setDeltaMovement(flat.x * force, LIFT * force / FORCE, flat.z * force);
        victim.hurtMarked = true;
        victim.hasImpulse = true;
        return new Flung(thrower, victim, flat);
    }

    /** @return whether that is over */
    boolean tick(ServerLevel level) {
        this.ticks++;
        if (!this.victim.isAlive() || this.victim.level() != level || this.ticks > FAST || this.ticks > 4 && this.victim.onGround()) return true;
        AABB box = this.victim.getBoundingBox();
        // The server does not know how fast players are, so it looks at what is ahead of them.
        AABB ahead = box.move(this.way.scale(0.55)).deflate(0, 0.15, 0).move(0, 0.1, 0);
        boolean ceiling = this.victim.verticalCollision && !this.victim.onGround();
        if (Game.isFree(level, this.victim, ahead) && !ceiling) return false;
        this.victim.setDeltaMovement(this.way.scale(-0.12));
        this.victim.hurtMarked = true;
        this.victim.invulnerableTime = 0;
        this.victim.hurt(Game.source(this.victim.level(), Content.SLAMMED, this.thrower), DAMAGE);
        Vec3 at = box.getCenter().add(ceiling ? new Vec3(0, box.getYsize() / 2, 0) : this.way.scale(box.getXsize() / 2));
        BlockState wall = level.getBlockState(BlockPos.containing(at.add(ceiling ? new Vec3(0, 0.4, 0) : this.way.scale(0.4))));
        if (!wall.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), at.x, at.y, at.z, 24, 0.2, 0.4, 0.2, 0.15);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, 0.15, 0.3, 0.15, 0.04);
        level.playSound(null, at.x, at.y, at.z, Content.BRONZE_CRASH.get(), this.thrower.getSoundSource(), 1.2F, 0.95F + level.random.nextFloat() * 0.1F);
        return true;
    }
}

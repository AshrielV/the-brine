package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Swims through the air for the fun of it: long strokes, breaks, and quite often straight back to where it came from. */
final class SwimAboutGoal extends Goal {
    private static final double SPEED = 0.3;
    private static final int PATIENCE = 90;
    private final AluminumBlaze blaze;
    @Nullable
    private Vec3 to;
    private int ticks, pause;

    SwimAboutGoal(AluminumBlaze blaze) {
        this.blaze = blaze;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.blaze.isPassenger() || !this.blaze.moves().idle() || --this.pause > 0) return false;
        this.to = this.choose();
        if (this.to == null) this.pause = 5;
        return this.to != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.to != null && this.ticks < PATIENCE && this.blaze.position().distanceToSqr(this.to) > 1 && !(this.ticks > 5 && this.blaze.horizontalCollision);
    }

    @Override
    public void start() {
        this.ticks = 0;
    }

    @Override
    public void stop() {
        RandomSource random = this.blaze.getRandom();
        // Counted in every other tick.
        this.pause = random.nextInt(5) < 3 ? 0 : 8 + random.nextInt(24);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.to != null) this.blaze.swim(this.to, SPEED);
    }

    @Nullable
    private Vec3 choose() {
        RandomSource random = this.blaze.getRandom();
        LivingEntity company = this.blaze.company();
        Vec3 middle = company != null ? company.position() : this.blaze.position(), movement = this.blaze.getDeltaMovement().multiply(1, 0, 1);
        double most = company != null ? 4.5 : 10, least = company != null ? 1.5 : 4;
        boolean back = movement.lengthSqr() > 0.01 && random.nextInt(5) < 2;
        for (int i = 0; i < 8; i++) {
            double far = least + random.nextDouble() * (most - least), around = random.nextDouble() * Math.PI * 2;
            Vec3 way = back && i < 3 && company == null ? movement.normalize().yRot((random.nextFloat() - 0.5F) * 0.7F).scale(-far) : new Vec3(Math.cos(around) * far, 0, Math.sin(around) * far);
            Vec3 at = middle.add(way);
            Vec3 above = new Vec3(at.x, middle.y + 4, at.z);
            BlockHitResult ground = SubLevels.clip(this.blaze.level(), new ClipContext(above, above.subtract(0, 16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this.blaze));
            if (ground.getType() == HitResult.Type.MISS) continue;
            Vec3 to = ground.getLocation().add(0, company != null ? 1 + random.nextDouble() * 1.5 : 1.2 + random.nextDouble() * 4, 0);
            if (this.blaze.isWithinRestriction(BlockPos.containing(to)) && this.blaze.isClear(to)) return to;
        }
        return null;
    }
}

package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.data.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Follows like a wolf does, except that nothing gets it to follow someone into water, unless it likes water. */
public class FollowOwnerGoal extends Goal {
    private static final double START = 6, STOP = 3, TELEPORT = 14;
    private final double start, stop;
    private final Mob mob;
    @Nullable
    private Player owner;
    private int nextPath;

    public FollowOwnerGoal(Mob mob) {
        this(mob, START, STOP);
    }

    /**
     * @param start how far away its owner has to be for it to follow
     * @param stop  how close it comes to them
     */
    public FollowOwnerGoal(Mob mob, double start, double stop) {
        this.start = start;
        this.stop = stop;
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean shouldFollow(double distance) {
        Bond bond = Bond.of(this.mob);
        if (bond == null || bond.order() != Bond.Order.FOLLOW || this.mob.isPassenger()) return false;
        this.owner = Bond.owner(this.mob);
        return this.owner != null && this.owner.isAlive() && !this.owner.isSpectator() && (this.dives() || !this.owner.isInWaterOrBubble())
                && this.mob.distanceToSqr(this.owner) > distance * distance;
    }

    @Override
    public boolean canUse() {
        return this.shouldFollow(this.start);
    }

    @Override
    public boolean canContinueToUse() {
        return this.shouldFollow(this.stop);
    }

    @Override
    public void start() {
        this.nextPath = 0;
    }

    @Override
    public void stop() {
        this.owner = null;
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        this.mob.getLookControl().setLookAt(this.owner, 10, this.mob.getMaxHeadXRot());
        if (--this.nextPath > 0) return;
        this.nextPath = this.adjustedTickDelay(10);
        if (this.mob.distanceToSqr(this.owner) >= TELEPORT * TELEPORT) this.catchUp();
        else this.mob.getNavigation().moveTo(this.owner, 1.2);
    }

    private boolean dives() {
        return this.mob.getPathfindingMalus(BlockPathTypes.WATER) >= 0;
    }

    private void catchUp() {
        RandomSource random = this.mob.getRandom();
        for (int i = 0; i < 10; i++) {
            BlockPos pos = this.owner.blockPosition().offset(random.nextIntBetweenInclusive(-3, 3), random.nextIntBetweenInclusive(-1, 1), random.nextIntBetweenInclusive(-3, 3));
            if (pos.distManhattan(this.owner.blockPosition()) < 2 || !this.isSafe(pos)) continue;
            this.mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.mob.getYRot(), this.mob.getXRot());
            this.mob.getNavigation().stop();
            return;
        }
    }

    private boolean isSafe(BlockPos pos) {
        BlockPathTypes type = Game.pathType(this.mob, pos);
        return (type == BlockPathTypes.WALKABLE || type == BlockPathTypes.DANGER_FIRE || type == BlockPathTypes.DAMAGE_FIRE || type == BlockPathTypes.WATER && this.dives())
                && this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(this.mob.position())));
    }
}

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Flies along the axes of the world and never in between, like the bullet of a shulker: along one of them, and then along the next, up and down as well. */
final class AxisControl extends GlideControl {
    /** How close is close enough, in blocks. Just below the edge of a wall is not. */
    static final double EXACT = 0.01;
    /** Blocks per tick for each point of its speed. */
    private static final double PACE = 0.75;
    /** The share of its pace that it begins a line with, and that it gets faster by in each tick. */
    private static final double START = 0.3, FASTER = 0.2;
    /** How much longer the way along another axis has to be until it leaves the one it is on early, while it follows somebody. */
    private static final double IMPATIENCE = 1.5;
    private static final double SINK = 0.16, SEARCH = 12;
    private static final float TURN = 24;
    private final ConstantanFlicker flicker;
    /** The line that it is on, and how fast it is. */
    @Nullable
    private Direction way;
    private double pace;
    private int stuck;
    /** What it was told to do in this tick. */
    @Nullable
    private Vec3 dash, goal;

    AxisControl(ConstantanFlicker flicker) {
        super(flicker);
        this.flicker = flicker;
    }

    /** Goes exactly like this for a tick, in blocks per tick. */
    void dash(Vec3 movement) {
        this.dash = movement;
        this.halt();
    }

    /** Flies there without looking for a way, for a tick. */
    void head(Vec3 goal, double speed) {
        Direction way = this.way;
        double pace = this.pace;
        this.halt();
        this.way = way;
        this.pace = pace;
        this.goal = goal;
        this.speedModifier = speed;
    }

    private void halt() {
        this.way = null;
        this.mob.getNavigation().stop();
        this.operation = Operation.WAIT;
    }

    /** Whether something has been in its way for a while. */
    boolean isStuck() {
        return this.stuck > 6;
    }

    @Override
    public void tick() {
        if (!this.flicker.flies()) {
            this.way = null;
            this.dash = this.goal = null;
            super.tick();
            return;
        }
        this.mob.resetFallDistance();
        if (this.dash != null) {
            this.go(this.dash);
            this.dash = null;
            return;
        }
        boolean led = this.operation == Operation.MOVE_TO;
        this.operation = Operation.WAIT;
        Vec3 to = this.goal != null ? this.goal : led ? new Vec3(this.wantedX, this.wantedY, this.wantedZ) : null;
        if (to == null) {
            this.way = null;
            this.stuck = 0;
            this.settle();
            return;
        }
        Vec3 off = to.subtract(this.mob.position());
        this.choose(off, this.goal != null);
        this.goal = null;
        LivingEntity target = this.mob.getTarget();
        if (target != null) this.face(target.position().subtract(this.mob.position()));
        if (this.way == null) {
            this.go(Vec3.ZERO);
            return;
        }
        if (target == null && this.way.getAxis().isHorizontal()) this.face(Vec3.atLowerCornerOf(this.way.getNormal()));
        double speed = this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier, top = speed * PACE, left = Math.abs(off.get(this.way.getAxis()));
        // The game looks at this to see whether it is stuck.
        this.mob.setSpeed((float) speed);
        this.pace = Math.min(this.pace + top * FASTER, top);
        this.stuck = this.way.getAxis().isVertical() ? this.mob.verticalCollision ? this.stuck + 1 : 0 : this.mob.horizontalCollision ? this.stuck + 1 : 0;
        this.go(Vec3.atLowerCornerOf(this.way.getNormal()).scale(Math.min(left, Math.min(this.pace, 0.05 + left * 0.45))));
    }

    /** Stays on its line until that ends. Then it takes the shortest one first if it follows a path, as that only gets it onto the next one, and otherwise the longest. */
    private void choose(Vec3 off, boolean freely) {
        double ahead = this.way == null ? 0 : off.get(this.way.getAxis()) * this.way.getAxisDirection().getStep();
        double longest = Math.max(Math.abs(off.x), Math.max(Math.abs(off.y), Math.abs(off.z)));
        if (ahead > EXACT && !(freely && (longest > ahead + IMPATIENCE || this.isStuck()))) return;
        Direction before = this.way;
        this.way = null;
        double best = 0;
        for (Direction.Axis axis : Direction.Axis.values()) {
            double far = Math.abs(off.get(axis));
            if (far <= EXACT || freely && this.isStuck() && before != null && before.getAxis() == axis) continue;
            if (this.way != null && (freely ? far <= best : far >= best)) continue;
            this.way = Direction.fromAxisAndDirection(axis, off.get(axis) > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
            best = far;
        }
        if (this.way != before) {
            this.pace = this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier * PACE * START;
            this.stuck = 0;
        }
    }

    /** With nothing to do it comes down, unless there is somebody below whom it would land on. */
    private void settle() {
        double height = this.height();
        LivingEntity target = this.mob.getTarget();
        if (target != null) this.face(target.position().subtract(this.mob.position()));
        if (this.mob.isInWater()) this.go(new Vec3(0, SINK, 0));
        else if (height < EXACT) this.go(new Vec3(0, -height - 0.01, 0));
        else if (this.flicker.wouldLandOn(height)) this.go(Vec3.ZERO);
        else {
            this.pace = Math.min(this.pace + 0.03, SINK);
            this.go(new Vec3(0, -Math.min(this.pace, height), 0));
            return;
        }
        this.pace = 0;
    }

    /** How far it is above the ground, or above any fluid. */
    private double height() {
        Vec3 from = this.mob.position().add(0, 0.2, 0);
        var hit = SubLevels.clip(this.mob.level(), new ClipContext(from, from.add(0, -SEARCH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this.mob));
        return hit.getType() == HitResult.Type.MISS ? SEARCH : Math.max(0, this.mob.getY() - hit.getLocation().y);
    }

    private void face(Vec3 way) {
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, TURN));
        this.mob.yBodyRot = this.mob.getYRot();
    }

    private void go(Vec3 movement) {
        this.mob.setDeltaMovement(movement);
        this.mob.setZza(0);
        this.mob.setXxa(0);
    }
}

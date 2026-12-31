package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the nozzle of a turret is, and how the turret has to turn so that this points at something. The nozzle may be far away from what everything turns around.
 *
 * @param home   what the tether itself is on, or null
 * @param muzzle where the nozzle is if nothing has been turned, seen from the middle of the block above the tether
 * @param rail   why it stays level, or null if it may tip over
 * @param arc    how far above whatever it is after it points, in radians
 */
record Nozzle(BlockPos tether, Mount own, @Nullable ServerSubLevel home, Swivel swivel, Vec3 muzzle, @Nullable Rail rail, double arc) implements Sight {
    /** There is no use in pointing further up than that, as it would have to turn around then. */
    private static final double STEEPEST = Math.toRadians(89.5);
    /** If it has to stay level: how much higher or lower something may be, in blocks, and in radians as long as a seeker is still on its way there. */
    private static final double NEAR = 0.2, ASIDE = Math.toRadians(10);

    /**
     * @param own   how the tether itself is mounted
     * @param first where the block is now that has been right above the tether
     */
    static Nozzle of(BlockPos tether, Mount own, @Nullable ServerSubLevel home, BlockPos first, Barrel barrel) {
        return of(tether, own, home, first, barrel, null);
    }

    /** @param rail null if the tether may tip it over */
    static Nozzle of(BlockPos tether, Mount own, @Nullable ServerSubLevel home, BlockPos first, Barrel barrel, @Nullable Rail rail) {
        Mount mount = barrel.mount();
        Vec3 muzzle = own.wayBack(Vec3.atLowerCornerOf(barrel.pos()).add(mount.place(barrel.muzzle())).subtract(Vec3.atCenterOf(first)));
        return new Nozzle(tether, own, home, new Swivel(Swivel.of(own.wayBack(mount.top())).rest(), rail != null), muzzle, rail, rail == null ? barrel.arc() : 0);
    }

    // As the tether sees it, which believes that it is upright, from the middle of the block above it

    private Vec3 turned(Pose pose, Vec3 way) {
        Vector3d turned = this.swivel.turn(pose).transform(new Vector3d(way.x, way.y, way.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    Vec3 aim(Pose pose) {
        return this.turned(pose, this.swivel.rest());
    }

    private Vec3 middle() {
        return Vec3.atCenterOf(this.tether.relative(this.own.top()));
    }

    private Vec3 inside(Vec3 real) {
        return this.own.wayBack((this.home == null ? real : this.home.logicalPose().transformPositionInverse(real)).subtract(this.middle()));
    }

    /** The same way, but further up by the arc, no matter how the tether is turned. */
    private Vec3 raised(Vec3 way) {
        if (this.arc <= 0) return way;
        Vec3 real = new Vec3(0, 1, 0), up = this.own.wayBack(this.home == null ? real : this.home.logicalPose().transformNormalInverse(real));
        double high = way.dot(up);
        Vec3 flat = way.subtract(up.scale(high));
        double far = flat.length(), length = way.length();
        if (far < 1.0E-3) return way;
        double angle = Math.max(Math.atan2(high, far), Math.min(Math.atan2(high, far) + this.arc, STEEPEST));
        return flat.scale(length * Math.cos(angle) / far).add(up.scale(length * Math.sin(angle)));
    }

    /** The nozzle may be next to what it turns around, so it aims a bit past that. */
    @Override
    public boolean mightAim(int sides, Vec3 real) {
        Vec3 goal = this.raised(this.inside(real)), rest = this.swivel.rest();
        double aside = this.muzzle.subtract(rest.scale(this.muzzle.dot(rest))).length(), far = goal.length();
        return aside < far && FieldOfFire.almost(sides, goal, Math.asin(aside / far) + 0.01);
    }

    @Override
    public boolean mayAim(int sides, Pose pose, Vec3 real) {
        return FieldOfFire.contains(sides, this.aim(pose)) && this.isLevel(this.inside(real));
    }

    /** Whether something is about as high as the nozzle, if that has to stay there. While a seeker is on its way, it already points to where that is going to be. */
    private boolean isLevel(Vec3 goal) {
        double off = Math.abs(goal.y - this.muzzle.y);
        return this.rail == null || off < NEAR || this.rail == Rail.LED && Math.atan2(off, goal.horizontalDistance()) < ASIDE;
    }

    private static Vec3 flat(Vec3 way) {
        return new Vec3(way.x, 0, way.z);
    }

    /** The closest direction to this one that it may point to. */
    Vec3 clamp(int sides, Vec3 way) {
        return this.rail == null ? FieldOfFire.clamp(sides, way) : flat(FieldOfFire.clamp(sides, flat(way).lengthSqr() < 1.0E-4 ? this.swivel.rest() : flat(way)));
    }

    @Override
    public Vec3 nudge(Vec3 real, AABB box) {
        return this.rail != Rail.ALONE ? real : nudge(real, box, this.real(new Vec3(0, this.muzzle.y - this.inside(real).y, 0)));
    }

    /** As far as this way as it can get without leaving the box. */
    static Vec3 nudge(Vec3 at, AABB box, Vec3 way) {
        Vec3 there = at.add(way);
        return new Vec3(Math.clamp(there.x, box.minX, box.maxX), Math.clamp(there.y, box.minY, box.maxY), Math.clamp(there.z, box.minZ, box.maxZ));
    }

    @Override
    public double length() {
        return this.muzzle.length();
    }

    @Override
    public List<Vec3> spread(int sides, double degrees) {
        if (this.rail == null) return FieldOfFire.spread(sides, degrees);
        List<Vec3> found = new ArrayList<>();
        int steps = (int) Math.round(720 / FieldOfFire.finer(sides, degrees));
        for (int step = 0; step < steps; step++) {
            double angle = 2 * Math.PI * step / steps;
            Vec3 way = new Vec3(Math.sin(angle), 0, Math.cos(angle));
            if (FieldOfFire.contains(sides, way)) found.add(way);
        }
        return found;
    }

    @Override
    public Ray ray(Vec3 way, Pose now) {
        Pose pose = this.swivel.towards(way, now);
        return new Ray(pose, this.real(this.aim(pose)));
    }

    /** Null if that is too close for it. If it has to stay level, it gets as close as it can. */
    @Override
    @Nullable
    public Pose pose(Vec3 real, Pose now) {
        return this.pose(this.inside(real), now, this.rail != null);
    }

    @Nullable
    private Pose pose(Vec3 goal, Pose now, boolean level) {
        if (level && this.swivel.isUpright()) return null;
        double far = level ? this.muzzle.horizontalDistance() : this.muzzle.length();
        if (level) goal = new Vec3(goal.x, this.muzzle.y, goal.z);
        if ((level ? goal.horizontalDistance() : goal.length()) < far + 0.25) return null;
        Vec3 way = level ? flat(goal) : goal;
        Pose pose = level ? new Pose(now.yaw(), 0) : now;
        for (int i = 0; i < 7; i++) {
            pose = this.swivel.towards(this.raised(way), pose);
            way = goal.subtract(this.turned(pose, this.muzzle));
            if (way.lengthSqr() < 1.0E-4) return null;
        }
        return this.swivel.towards(this.raised(way), pose);
    }

    /**
     * The same if the tether itself was somewhere else, and turned another way.
     *
     * @param goal  where it would see it from there
     * @param spare how far away from the edge of where it may aim that has to be, in radians
     * @return null if it could not point at that, or is not allowed to
     */
    @Nullable
    Pose poseThere(int sides, Vec3 goal, Pose now, double spare) {
        Pose pose = this.pose(goal, now, this.rail != null);
        return pose != null && this.isLevel(goal) && FieldOfFire.almost(sides, this.aim(pose), -spare) ? pose : null;
    }

    /**
     * Whether nothing that is on the same ship as the tether would be in front of the nozzle then. The turret itself is not a part of that.
     *
     * @param goal what it would point at, as the tether would see it from there
     * @param room how far away from that line everything has to be, in blocks
     */
    boolean isOpen(Pose pose, Vec3 goal, double room) {
        if (this.home == null) return true;
        Vec3 from = this.turned(pose, this.muzzle), way = goal.subtract(from);
        if (!this.isOpen(from, goal)) return false;
        if (room <= 0) return true;
        Vec3 side = way.cross(Math.abs(way.y) > way.horizontalDistance() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(room), up = way.cross(side).normalize().scale(room);
        for (Vec3 off : List.of(side, side.reverse(), up, up.reverse())) if (!this.isOpen(from.add(off), goal.add(off))) return false;
        return true;
    }

    private boolean isOpen(Vec3 from, Vec3 to) {
        Vec3 start = this.middle().add(this.own.way(from)), end = this.middle().add(this.own.way(to));
        BoundingBox3ic all = this.home.getPlot().getBoundingBox();
        AABB blocks = new AABB(all.minX(), all.minY(), all.minZ(), all.maxX() + 1, all.maxY() + 1, all.maxZ() + 1);
        // There is nothing else in that space.
        if (!blocks.contains(end)) end = blocks.clip(end, start).orElse(null);
        if (end == null) return true;
        Vec3 last = end;
        Level level = this.home.getLevel();
        return BlockGetter.traverseBlocks(start, last, level, (one, pos) -> {
            if (!blocks.contains(Vec3.atCenterOf(pos))) return null;
            return level.getBlockState(pos).getCollisionShape(level, pos).clip(start, last, pos.immutable()) == null ? null : false;
        }, one -> true);
    }

    /** The real direction to this one, as the tether sees it. */
    Vec3 wayTo(Vec3 real, Pose now) {
        return this.raised(this.inside(real).subtract(this.turned(now, this.muzzle)));
    }

    // As everybody sees it

    @Override
    public Vec3 mouth(Pose pose) {
        return Rig.outside(this.home, this.middle().add(this.own.way(this.turned(pose, this.muzzle))));
    }

    @Override
    public Vec3 pivot() {
        return Rig.outside(this.home, this.middle());
    }

    /** The real direction for one that the tether sees. */
    Vec3 real(Vec3 way) {
        Vec3 there = this.own.way(way);
        return this.home == null ? there : this.home.logicalPose().transformNormal(there);
    }

    /** Where the nozzle of the turret points right now, no matter where it should. */
    Vec3 bearing(ServerSubLevel ship) {
        Vec3 rest = this.own.way(this.swivel.rest());
        Vector3d way = new Quaterniond(ship.logicalPose().orientation()).transform(new Vector3d(rest.x, rest.y, rest.z));
        return new Vec3(way.x, way.y, way.z);
    }

    /** The same for the nozzle itself. */
    Vec3 mouth(ServerSubLevel ship, BlockPos first) {
        return ship.logicalPose().transformPosition(Vec3.atCenterOf(first).add(this.own.way(this.muzzle)));
    }
}

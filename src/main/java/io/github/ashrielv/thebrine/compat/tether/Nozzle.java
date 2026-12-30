package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;

/**
 * Where the nozzle of a turret is, and how the turret has to turn so that this points at something. The nozzle may be far away from what everything turns around.
 *
 * @param home   what the tether itself is on, or null
 * @param muzzle where the nozzle is if nothing has been turned, seen from the middle of the block above the tether
 * @param rail   where it has to stay if a seeker does the rest, or null
 */
record Nozzle(BlockPos tether, Mount own, @Nullable ServerSubLevel home, Swivel swivel, Vec3 muzzle, @Nullable Rail rail) implements Sight {
    /**
     * @param own   how the tether itself is mounted
     * @param first where the block is now that has been right above the tether
     */
    static Nozzle of(BlockPos tether, Mount own, @Nullable ServerSubLevel home, BlockPos first, Pylon pylon) {
        return of(tether, own, home, first, pylon, null, 0);
    }

    /**
     * @param seeker how the seeker is mounted that leaves only a part of the work to the tether, or null
     * @param sides  where the tether may aim
     */
    static Nozzle of(BlockPos tether, Mount own, @Nullable ServerSubLevel home, BlockPos first, Pylon pylon, @Nullable Mount seeker, int sides) {
        Mount mount = pylon.mount();
        Swivel swivel = Swivel.of(own.wayBack(mount.top()));
        return new Nozzle(tether, own, home, swivel, own.wayBack(Vec3.atLowerCornerOf(pylon.pos()).add(mount.place(PrismPower.MUZZLE)).subtract(Vec3.atCenterOf(first))), seeker == null ? null : Rail.of(seeker, own, sides, swivel.rest()));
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

    /** The nozzle may be next to what it turns around, so it aims a bit past that. */
    @Override
    public boolean mightAim(int sides, Vec3 real) {
        Vec3 goal = this.inside(real), rest = this.swivel.rest();
        double aside = this.muzzle.subtract(rest.scale(this.muzzle.dot(rest))).length(), far = goal.length();
        return aside < far && FieldOfFire.almost(sides, goal, Math.asin(aside / far) + 0.01);
    }

    @Override
    public boolean mayAim(int sides, Pose pose, Vec3 real) {
        return FieldOfFire.contains(sides, this.aim(pose)) && (this.rail == null || this.rail.isNear(this.inside(real), this.turned(pose, this.muzzle).dot(this.rail.across())));
    }

    /** If it is on rails, how far away from that plane the nozzle is, which may be next to what everything turns around, and which way that is. */
    Vec3 shift(Vec3 way, Pose now) {
        return this.rail == null ? Vec3.ZERO : this.rail.across().scale(this.turned(this.swivel.towards(way, now), this.muzzle).dot(this.rail.across()));
    }

    /** The closest direction to this one that it may point to. */
    Vec3 clamp(int sides, Vec3 way) {
        return this.rail == null ? FieldOfFire.clamp(sides, way) : this.rail.flat(FieldOfFire.clamp(this.rail.only(sides), this.rail.ahead(way)));
    }

    @Override
    public double length() {
        return this.muzzle.length();
    }

    @Override
    public List<Vec3> spread(int sides, double degrees) {
        return this.rail == null ? FieldOfFire.spread(sides, degrees) : this.rail.spread(sides, FieldOfFire.finer(sides, degrees) / 2);
    }

    @Override
    public Ray ray(Vec3 way, Pose now) {
        Pose pose = this.swivel.towards(way, now);
        return new Ray(pose, this.real(this.aim(pose)));
    }

    /** Null if that is too close for it. On rails, it gets as close as it can. */
    @Override
    @Nullable
    public Pose pose(Vec3 real, Pose now) {
        Vec3 goal = this.inside(real);
        if (this.rail != null) {
            Vec3 flat = this.rail.flat(goal);
            if (flat.lengthSqr() < 1.0E-4 || this.rail.front() != null && flat.dot(Rail.way(this.rail.front())) <= 0) return null;
            goal = flat.add(this.shift(this.rail.front() == null ? flat : Rail.way(this.rail.front()), now));
        }
        Vec3 way = goal;
        if (goal.length() < this.muzzle.length() + 0.25) return null;
        Pose pose = now;
        for (int i = 0; i < 6; i++) {
            pose = this.swivel.towards(way, pose);
            way = goal.subtract(this.turned(pose, this.muzzle));
            if (way.lengthSqr() < 1.0E-4) return null;
        }
        return this.swivel.towards(way, pose);
    }

    /** The real direction to this one, as the tether sees it. */
    Vec3 wayTo(Vec3 real, Pose now) {
        return this.inside(real).subtract(this.turned(now, this.muzzle));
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

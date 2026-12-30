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
 */
record Nozzle(BlockPos tether, Mount own, @Nullable ServerSubLevel home, Swivel swivel, Vec3 muzzle) implements Sight {
    /**
     * @param own   how the tether itself is mounted
     * @param first where the block is now that has been right above the tether
     */
    static Nozzle of(BlockPos tether, Mount own, @Nullable ServerSubLevel home, BlockPos first, Pylon pylon) {
        Mount mount = pylon.mount();
        return new Nozzle(tether, own, home, Swivel.of(own.wayBack(mount.top())), own.wayBack(Vec3.atLowerCornerOf(pylon.pos()).add(mount.place(PrismPower.MUZZLE)).subtract(Vec3.atCenterOf(first))));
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
        return FieldOfFire.contains(sides, this.aim(pose));
    }

    @Override
    public double length() {
        return this.muzzle.length();
    }

    @Override
    public List<Vec3> spread(int sides, double degrees) {
        return FieldOfFire.spread(sides, degrees);
    }

    @Override
    public Ray ray(Vec3 way, Pose now) {
        Pose pose = this.swivel.towards(way, now);
        return new Ray(pose, this.real(this.aim(pose)));
    }

    /** Null if that is too close for it. */
    @Override
    @Nullable
    public Pose pose(Vec3 real, Pose now) {
        Vec3 goal = this.inside(real), way = goal;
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

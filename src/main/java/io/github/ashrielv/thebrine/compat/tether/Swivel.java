package io.github.ashrielv.thebrine.compat.tether;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;

/**
 * How a turret turns so that it points somewhere, as its tether sees it, in radians. One whose nozzle is level turns around the axis of the tether, and then tips up or down, and never leans to one side.
 * One whose nozzle points straight up or down leans over to wherever it should point.
 *
 * And the platform of a seeker is flat: that only turns around the axis, no matter what points where on it.
 *
 * @param rest where the nozzle points when it has not been turned
 */
record Swivel(Vec3 rest, boolean isFlat) {
    static final Swivel FLAT = new Swivel(new Vec3(0, 0, 1), true);
    static final Swivel UPRIGHT = of(Direction.UP);

    static Swivel of(Direction rest) {
        return new Swivel(Vec3.atLowerCornerOf(rest.getNormal()), false);
    }

    /** Which way it points: around the axis of the tether, and up and down, or if it is upright, how far away from where it rests. */
    record Pose(double yaw, double pitch) {
        static final Pose HOME = new Pose(0, 0);
    }

    boolean isHome(Pose pose) {
        return Math.abs(pose.pitch) < 1.0E-4 && (this.isUpright() || Math.abs(pose.yaw) < 1.0E-4);
    }

    boolean isUpright() {
        return Math.abs(this.rest.y) > 0.9;
    }

    Quaterniond turn(Pose pose) {
        if (this.isUpright()) return new Quaterniond().rotateY(pose.yaw).rotateX(this.rest.y > 0 ? pose.pitch : -pose.pitch).rotateY(-pose.yaw);
        double front = Math.atan2(this.rest.x, this.rest.z);
        return new Quaterniond().rotateY(front + pose.yaw).rotateX(-pose.pitch).rotateY(-front);
    }

    /** @param now where it points at the moment. If it does not matter how it turns, it stays like that. */
    Pose towards(Vec3 aim, Pose now) {
        Vec3 way = aim.normalize();
        boolean sideways = way.x * way.x + way.z * way.z > 1.0E-6;
        double yaw = Math.atan2(way.x, way.z);
        if (this.isUpright()) return new Pose(sideways ? yaw : now.yaw, Math.acos(Math.clamp(way.dot(this.rest), -1, 1)));
        return new Pose(sideways ? wrap(yaw - Math.atan2(this.rest.x, this.rest.z)) : now.yaw, Math.asin(Math.clamp(way.y, -1, 1)));
    }

    /** The way back to where it rests. */
    Pose home(Pose now) {
        return this.isUpright() ? new Pose(now.yaw, 0) : Pose.HOME;
    }

    /** How much of a turn there is in this much of the yaw. */
    private double weight(double pitch) {
        return this.isUpright() ? 2 * Math.sin(Math.abs(pitch) / 2) : 1;
    }

    double distance(Pose from, Pose to) {
        return Math.hypot(wrap(to.yaw - from.yaw) * Math.max(this.weight(from.pitch), this.weight(to.pitch)), to.pitch - from.pitch);
    }

    /** One step of the way, straight ahead. */
    Pose step(Pose from, Pose to, double most) {
        // Without leaning at all, all directions are the same.
        if (this.isUpright() && Math.abs(from.pitch) < 1.0E-3) from = new Pose(to.yaw, from.pitch);
        double way = this.distance(from, to);
        if (way <= most) return to;
        double share = most / way;
        return new Pose(wrap(from.yaw + wrap(to.yaw - from.yaw) * share), from.pitch + (to.pitch - from.pitch) * share);
    }

    static double wrap(double angle) {
        double turned = angle % (2 * Math.PI);
        return turned > Math.PI ? turned - 2 * Math.PI : turned <= -Math.PI ? turned + 2 * Math.PI : turned;
    }

    static double degrees(double angle) {
        return angle * Mth.RAD_TO_DEG;
    }
}

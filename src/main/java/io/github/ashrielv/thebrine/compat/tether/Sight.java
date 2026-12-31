package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** How whatever is on a tether or a seeker has to turn so that it points at something. */
sealed interface Sight permits Nozzle, Compass {
    BlockPos tether();

    /** What the tether itself is on, or null. */
    @Nullable
    ServerSubLevel home();

    /** How far away from what everything turns around it is where it looks from. */
    double length();

    /** What everything turns around. */
    Vec3 pivot();

    /** Where it really looks from in this pose. */
    Vec3 mouth(Pose pose);

    /** How it has to turn to point at this real place, or null if it can not. */
    @Nullable
    Pose pose(Vec3 real, Pose now);

    /** Whether it could point there if nothing was in its way. */
    default boolean isShut(Vec3 real, Pose now) {
        return false;
    }

    /** Whether it is allowed to be turned like that, because of something at this real place. */
    boolean mayAim(int sides, Pose pose, Vec3 real);

    /** For something that does not only have to be hit right in the middle: the place in this box that is the easiest one to point at. */
    Vec3 nudge(Vec3 real, AABB box);

    /** Whether this real place could be somewhere in the cones, without thinking about it for long. */
    boolean mightAim(int sides, Vec3 real);

    /** Directions all over where it may look, about this many degrees from each other, as the tether sees them. */
    List<Vec3> spread(int sides, double degrees);

    /**
     * One look around.
     *
     * @param pose how it is turned for that
     * @param way  the real direction
     */
    record Ray(Pose pose, Vec3 way) {
    }

    Ray ray(Vec3 way, Pose now);
}

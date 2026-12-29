package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** How much air there is for those who live by it. With Sable that depends on how high up they are, and on the dimension. */
public final class Air {
    private Air() {
    }

    /**
     * Only on servers.
     *
     * @param at a real place
     * @return 1 where it is as thick as on the ground, and 0 where there is none
     */
    public static float pressure(Level level, Vec3 at) {
        return SubLevels.isLoaded() ? (float) Math.max(Sable.pressure(level, at), 0) : 1;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        static double pressure(Level level, Vec3 at) {
            return DimensionPhysicsData.getAirPressure(level, new Vector3d(at.x, at.y, at.z));
        }
    }
}

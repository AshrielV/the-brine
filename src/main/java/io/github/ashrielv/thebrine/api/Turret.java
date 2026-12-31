package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A Blaze Tether, and where it points its prism or foolglass. */
public interface Turret extends ShipHolder {
    /** The real direction in which its nozzle points right now, one block long, or null if it holds nothing that could point anywhere. Only on servers. */
    @Nullable
    Vec3 aim();

    /**
     * From now on it points at this place, and at nothing else, until somebody calls {@link #aimFreely} or it is loaded anew. It goes before its own targets and before players.
     * It needs all that it usually needs for that: a signal at one of its sides, something that turns it, and a link. If the place is out of its arcs, it follows along the edge.
     *
     * @param place in the world, and not on a sub-level
     * @param fire  whether its link gives a signal meanwhile
     */
    void aimAt(Vec3 place, boolean fire);

    /** It looks for its own targets again, or waits for a player. */
    void aimFreely();

    /** What {@link #aimAt} has told it, or null. */
    @Nullable
    Vec3 aimedAt();

    @Nullable
    static Turret at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Turret turret ? turret : null;
    }
}

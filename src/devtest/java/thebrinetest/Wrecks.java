package thebrinetest;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import io.github.ashrielv.thebrine.compat.SubLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Only with Sable. Test worlds are saved, and with them the ships of the last time, which would take the blasts for those of this time. */
final class Wrecks {
    private Wrecks() {
    }

    static List<ServerSubLevel> near(ServerLevel level, Vec3 around, double radius) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream().filter(ship -> {
            BlockPos middle = ship.getPlot().getCenterBlock();
            return SubLevels.outside(level, middle, Vec3.atCenterOf(middle)).closerThan(around, radius);
        }).toList();
    }

    static void scrap(ServerLevel level, Vec3 around, double radius) {
        List<ServerSubLevel> old = near(level, around, radius);
        old.forEach(ship -> SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED));
        if (!old.isEmpty()) DevTest.LOG.info("SHIPS scrapped {}", old.size());
    }
}

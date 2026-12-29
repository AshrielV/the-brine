package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** The blocks of the sub-levels of Sable are far away from where everybody sees them, while the mobs that stand on them are really there. This goes back and forth between the two. */
public final class SubLevels {
    private static final boolean LOADED = ModList.get().isLoaded("sable");

    private SubLevels() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /** Whether this block is on one of them. */
    public static boolean isOn(Level level, BlockPos block) {
        return LOADED && Sable.at(level, block) != null;
    }

    /** Where this place next to a block really is. */
    public static Vec3 outside(Level level, BlockPos block, Vec3 at) {
        return LOADED ? Sable.outside(level, block, at) : at;
    }

    /** Where a real place would be next to that block. */
    public static Vec3 inside(Level level, BlockPos block, Vec3 at) {
        return LOADED ? Sable.inside(level, block, at) : at;
    }

    /** The same for clients, where it is drawn in this frame. */
    public static Vec3 insideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
        return LOADED ? Sable.insideShown(level, block, at, partialTick) : at;
    }

    /** The same for a direction. */
    public static Vec3 turnInside(Level level, BlockPos block, Vec3 direction) {
        return LOADED ? Sable.turnInside(level, block, direction) : direction;
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        @Nullable
        private static SubLevelAccess at(Level level, BlockPos block) {
            return SableCompanion.INSTANCE.getContaining(level, block);
        }

        static Vec3 outside(Level level, BlockPos block, Vec3 at) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : sub.logicalPose().transformPosition(at);
        }

        static Vec3 inside(Level level, BlockPos block, Vec3 at) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : sub.logicalPose().transformPositionInverse(at);
        }

        static Vec3 insideShown(Level level, BlockPos block, Vec3 at, float partialTick) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? at : (sub instanceof ClientSubLevelAccess shown ? shown.renderPose(partialTick) : sub.logicalPose()).transformPositionInverse(at);
        }

        static Vec3 turnInside(Level level, BlockPos block, Vec3 direction) {
            SubLevelAccess sub = at(level, block);
            return sub == null ? direction : sub.logicalPose().transformNormalInverse(direction);
        }
    }
}

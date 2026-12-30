package io.github.ashrielv.thebrine.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Things that hold on to each other, of which each may be a sub-level of Sable, or the world. */
public final class Pull {
    private Pull() {
    }

    /**
     * A place on one of them.
     *
     * @param block a block of it
     * @param at    the place, as the blocks there see it
     */
    public record Spot(BlockPos block, Vec3 at) {
        public Vec3 real(Level level) {
            return SubLevels.outside(level, this.block, this.at);
        }
    }

    /** Whether these two blocks always stay where they are to each other. */
    public static boolean isOne(Level level, BlockPos one, BlockPos other) {
        return !SubLevels.isLoaded() || Sable.isOne(level, one, other);
    }

    /** Only ever loaded together with the mod. */
    private static final class Sable {
        static boolean isOne(Level level, BlockPos one, BlockPos other) {
            return SableCompanion.INSTANCE.getContaining(level, one) == SableCompanion.INSTANCE.getContaining(level, other);
        }
    }
}

package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** With Create Aeronautics, a tether takes blocks and puts them back exactly like the swivel bearing of that: with its honey glue, its limits, its complaints and its sounds. */
final class Bearing {
    private static boolean works = ModList.get().isLoaded("simulated");

    /** @param step from where the blocks have been to where they are now */
    record Taken(ServerSubLevel ship, BlockPos step) {
    }

    private Bearing() {
    }

    static boolean works() {
        return works;
    }

    /** Returns null if there is nothing that it could take. */
    @Nullable
    static Taken take(ServerLevel level, BlockPos tether, BlockPos above) throws AssemblyException {
        try {
            return Inside.take(level, tether, above);
        } catch (LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** Returns whether that has worked. */
    static boolean giveBack(ServerLevel level, ServerSubLevel ship, BlockPos first, BlockPos goal) {
        try {
            Inside.giveBack(level, ship, first, goal);
            return true;
        } catch (LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** It may look different in some other version. Then the tether does it by itself. */
    private static void fail(LinkageError e) {
        works = false;
        LogUtils.getLogger().warn("Blaze Tethers cannot work like the swivel bearing of this version of Create Aeronautics", e);
    }

    private static final class Inside {
        @Nullable
        static Taken take(ServerLevel level, BlockPos tether, BlockPos above) throws AssemblyException {
            SimAssemblyHelper.AssemblyResult result = SimAssemblyHelper.assembleFromSingleBlock(level, tether, above, false, false);
            return result != null && result.subLevel() instanceof ServerSubLevel ship ? new Taken(ship, result.offset()) : null;
        }

        static void giveBack(ServerLevel level, ServerSubLevel ship, BlockPos first, BlockPos goal) {
            SimAssemblyHelper.disassembleSubLevel(level, ship, first, goal, Rotation.NONE, true);
        }
    }
}

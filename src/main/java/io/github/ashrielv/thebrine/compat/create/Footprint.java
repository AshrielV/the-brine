package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** On clients: shows how much room a pylon needs where there is too little of it, in the same way and with the same words as for a large water wheel. */
public final class Footprint {
    private Footprint() {
    }

    public static void show(Player player, BlockPos pos, int color) {
        Outliner.getInstance().showAABB(Pair.of("blaze_pylon", pos), new AABB(pos).expandTowards(0, 1, 0)).colored(color);
        CreateLang.translate("large_water_wheel.not_enough_space").color(color).sendStatus(player);
    }
}

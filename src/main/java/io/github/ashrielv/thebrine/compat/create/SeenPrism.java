package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** With Create: goggles that look at a prism ask the pylon below that. */
public final class SeenPrism extends BlazePrism implements IProxyHoveringInformation {
    private SeenPrism(Properties properties) {
        super(properties);
    }

    /** Whoever calls this does not have to know what it really is. Java would look for Create even if it is not there otherwise. */
    public static BlazePrism create(Properties properties) {
        return new SeenPrism(properties);
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos chamber = state.getValue(PART) == Part.BURNER ? other(pos, state) : pos;
        return chamber.relative(mount(state).top(), -1);
    }
}

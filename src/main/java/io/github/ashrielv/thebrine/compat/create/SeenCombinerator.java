package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A combinerator that goggles can say something about. */
public class SeenCombinerator extends CombineratorEntity implements IHaveGoggleInformation {
    public SeenCombinerator(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public static BlockEntity create(BlockPos pos, BlockState state) {
        return new SeenCombinerator(pos, state);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int before = tooltip.size();
        SeenHood.add(this.lines(), tooltip);
        Goggles.wrap(tooltip, before);
        return true;
    }
}

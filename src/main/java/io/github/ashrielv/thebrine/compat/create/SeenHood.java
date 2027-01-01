package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A blaze hood that goggles can say something about. */
public class SeenHood extends HoodEntity implements IHaveGoggleInformation {
    public SeenHood(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public static BlockEntity create(BlockPos pos, BlockState state) {
        return new SeenHood(pos, state);
    }

    static boolean add(HoodEntity hood, List<Component> tooltip) {
        return add(hood.lines(), tooltip);
    }

    /** The first one is the title. */
    static boolean add(List<Component> lines, List<Component> tooltip) {
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, Math.min(i, 1));
        return true;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int before = tooltip.size();
        add(this, tooltip);
        Goggles.wrap(tooltip, before);
        return true;
    }
}

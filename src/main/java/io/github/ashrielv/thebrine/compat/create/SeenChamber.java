package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The chamber of a prism that goggles can say something about, if its blazes come through a pipe. Otherwise the pylon does that. */
public class SeenChamber extends PrismEntity implements IHaveGoggleInformation {
    public SeenChamber(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public static BlockEntity create(BlockPos pos, BlockState state) {
        return new SeenChamber(pos, state);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int before = tooltip.size();
        boolean said = this.explain(tooltip);
        Goggles.wrap(tooltip, before);
        return said;
    }

    private boolean explain(List<Component> tooltip) {
        Pylon pylon = this.pylon();
        if (pylon != null && this.sink() != null) return PrismNotes.feeds(this, this.sink(), tooltip);
        if (this.level == null || pylon == null || !pylon.isGuest()) return false;
        if (!PrismNotes.add(this.level, pylon.power(), tooltip)) CreateLang.builder().add(Component.translatable("the_brine.prism.piped").withStyle(ChatFormatting.WHITE)).forGoggles(tooltip);
        int helpers = pylon.helpers();
        CreateLang.builder().add(Component.translatable(helpers == 1 ? "the_brine.prism.piped.one" : "the_brine.prism.piped.many", helpers).withStyle(ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        int might = pylon.magnitude();
        if (might > 1) CreateLang.builder().add(Component.translatable("the_brine.prism.piped.might", might).withStyle(ChatFormatting.GOLD)).forGoggles(tooltip, 1);
        return true;
    }
}

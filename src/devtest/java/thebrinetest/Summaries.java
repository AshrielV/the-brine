package thebrinetest;

import com.simibubi.create.foundation.item.ItemDescription;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.create.PylonSummary;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Two pylons and their tooltips as they look with the shift key, and the first two without it. */
final class Summaries extends Screen {
    private final int first;

    Summaries(int first) {
        super(Component.empty());
        this.first = first;
    }

    private ItemStack pylon(int number) {
        if (number == 0) return new ItemStack(Content.BLAZE_PYLON_ITEM.get());
        String type = number == 1 ? "minecraft:blaze" : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(Content.blaze(Metal.values()[number - 2])).toString();
        try {
            ItemParser.ItemResult item = new ItemParser(this.minecraft.level.registryAccess()).parse(new com.mojang.brigadier.StringReader("the_brine:blaze_pylon[the_brine:soul={id:\"" + type + "\"}]"));
            return new net.minecraft.commands.arguments.item.ItemInput(item.item(), item.components()).createItemStack(1, false);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xFF30343C);
        for (int i = 0; i < 2; i++) {
            ItemStack stack = this.pylon((this.first + i) % 20);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(this.minecraft, stack));
            ItemDescription summary = PylonSummary.of(stack);
            int at = lines.indexOf(summary.lines().getFirst());
            if (this.first < 20) {
                lines.remove(at);
                lines.addAll(at, summary.linesOnShift());
            }
            graphics.renderTooltip(this.font, lines, Optional.empty(), i % 2 * (this.width / 2), 18);
        }
        if (this.first != 0) return;
        // On the first page there is also the prism.
        ItemStack prism = new ItemStack(Content.BLAZE_PRISM_ITEM.get());
        List<Component> lines = new ArrayList<>(List.of(prism.getHoverName()));
        lines.addAll(ItemDescription.create(PylonSummary.PRISM, net.createmod.catnip.lang.FontHelper.Palette.STANDARD_CREATE).linesOnShift());
        graphics.renderTooltip(this.font, lines, Optional.empty(), 0, this.height / 2 + 30);
    }
}

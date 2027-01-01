package io.github.ashrielv.thebrine.compat.create;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What goggles say should fit next to the crosshair. Only for clients. */
public final class Goggles {
    /** In pixels of the screen, as large as the player has them. The tooltips of items in Create are about as wide. */
    private static final int WIDTH = 190;

    private Goggles() {
    }

    /**
     * Breaks long lines, and moves the rest of each as far in as it begins.
     *
     * @param from the first line that is about this block
     */
    public static void wrap(List<Component> tooltip, int from) {
        List<Component> lines = new ArrayList<>();
        for (Component line : tooltip.subList(from, tooltip.size())) {
            if (Minecraft.getInstance().font.width(line) <= WIDTH) {
                lines.add(line);
                continue;
            }
            String all = line.getString(), gap = all.substring(0, all.length() - all.stripLeading().length());
            int room = WIDTH - Minecraft.getInstance().font.width(gap);
            List<FormattedText> parts = Minecraft.getInstance().font.getSplitter().splitLines(line, WIDTH, Style.EMPTY);
            lines.add(whole(parts.getFirst(), ""));
            // All after the first one have less room, as they begin further in.
            MutableComponent rest = Component.empty();
            for (int i = 1; i < parts.size(); i++) rest.append(whole(parts.get(i), i == 1 ? "" : " "));
            for (FormattedText part : Minecraft.getInstance().font.getSplitter().splitLines(rest, room, Style.EMPTY)) lines.add(whole(part, gap));
        }
        tooltip.subList(from, tooltip.size()).clear();
        tooltip.addAll(lines);
    }

    private static Component whole(FormattedText part, String gap) {
        MutableComponent line = Component.literal(gap);
        part.visit((style, text) -> {
            line.append(Component.literal(text).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return line;
    }
}

package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.Recharge;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What goggles say about a prism and the pylon below that. */
public final class PrismNotes {
    private static final String KEY = "the_brine.prism.notes.";

    private PrismNotes() {
    }

    /** Only on clients, since Create measures how wide it all is. Returns whether there is anything to say. */
    static boolean add(Level level, PylonJob power, List<Component> tooltip) {
        List<Component> lines = lines(level, power);
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, Math.min(i, 1));
        return !lines.isEmpty();
    }

    /** The first one is the title. */
    public static List<Component> lines(Level level, PylonJob power) {
        if (power instanceof ZincBeam beam && beam.perches(level).isEmpty()) return List.of(Component.translatable(KEY + "zinc").withStyle(ChatFormatting.WHITE), Component.translatable(KEY + "zinc.missing", ZincBeam.NEAR).withStyle(ChatFormatting.GOLD));
        if (power instanceof ElectrumGate gate) return recharge("electrum", gate.recharge(), gate.canHurry());
        if (power instanceof MithrilDash dash) return recharge("mithril", dash.recharge(), false);
        return power instanceof Etcher etcher ? etcher.notes() : List.of();
    }

    /** @param hurries whether there is no need to wait for that */
    private static List<Component> recharge(String who, Recharge rest, boolean hurries) {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(KEY + who).withStyle(ChatFormatting.WHITE)));
        if (rest.left() > 0) lines.add(Component.translatable(KEY + (hurries ? "recharging.hurries" : "recharging"), time(rest.left())).withStyle(hurries ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        else if (rest.next() > 0) lines.add(Component.translatable(KEY + "recharged").withStyle(ChatFormatting.GREEN));
        // Nothing but a ship can dash.
        if (rest.next() <= 0) lines.add(Component.translatable(KEY + "no_ship").withStyle(ChatFormatting.GOLD));
        else if (rest.weight() > 0) lines.add(Component.translatable(KEY + "weighs", time(rest.next()), rest.weight()).withStyle(ChatFormatting.GRAY));
        else lines.add(Component.translatable(KEY + "rests", time(rest.next())).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static Component time(int ticks) {
        return ticks < 1200 ? Component.translatable(KEY + "seconds", String.format(Locale.ROOT, "%.1f", ticks / 20F)) : Component.translatable(KEY + "minutes", ticks / 1200, ticks % 1200 / 20);
    }
}

package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.List;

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
        return power instanceof Etcher etcher ? etcher.notes() : List.of();
    }
}

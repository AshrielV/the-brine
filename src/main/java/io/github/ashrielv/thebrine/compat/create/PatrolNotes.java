package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Patrol;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What goggles say about a bronze pylon: how many guards it has, and why some of them are missing. */
public final class PatrolNotes {
    private static final String KEY = "the_brine.patrol.";

    private PatrolNotes() {
    }

    /** Only on clients, since Create measures how wide it all is. */
    public static void add(Patrol patrol, List<Component> tooltip) {
        List<Component> lines = lines(patrol);
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, Math.min(i, 1));
    }

    /** The first one is the title. */
    public static List<Component> lines(Patrol patrol) {
        List<Component> lines = new ArrayList<>();
        Patrol.Report report = patrol.report();
        line(lines, ChatFormatting.WHITE, "title");
        if (!patrol.route().isEmpty()) line(lines, ChatFormatting.GRAY, "points", patrol.route().points().size());
        String trouble = switch (report.trouble()) {
            case NONE -> null;
            case NO_ROUTE -> "no_route";
            case OPEN -> "open";
            case AWAY -> "away";
            case COVERED -> "covered";
            case NO_SIGNAL -> "no_signal";
            case NO_FUEL -> "needs_fuel";
            case PEACEFUL -> "peaceful";
        };
        if (trouble != null) {
            line(lines, patrol.route().isEmpty() ? ChatFormatting.RED : ChatFormatting.GOLD, trouble);
            return lines;
        }
        line(lines, report.guards() == Patrol.GUARDS ? ChatFormatting.GREEN : ChatFormatting.GOLD, "guards", report.guards(), Patrol.GUARDS);
        if (report.blocked() > 0) line(lines, ChatFormatting.RED, "blocked", report.blocked(), report.cramped());
        if (report.asleep() > 0) line(lines, ChatFormatting.RED, "asleep", report.asleep());
        if (report.fallen() > 0) line(lines, ChatFormatting.GRAY, "fallen", report.fallen());
        return lines;
    }

    private static void line(List<Component> lines, ChatFormatting color, String key, Object... values) {
        lines.add(Component.translatable(KEY + key, values).withStyle(color));
    }
}

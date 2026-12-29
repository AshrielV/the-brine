package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.LeadTurret;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What goggles say about a lead blaze that turns a ship. */
public final class GyroNotes {
    private GyroNotes() {
    }

    /** Only on clients, since Create measures how wide it all is. Returns whether there is anything to say. */
    static boolean add(LeadTurret turret, List<Component> tooltip) {
        List<Component> lines = lines(turret);
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, i);
        return !lines.isEmpty();
    }

    /** The first one is the title. There are none if it does not care where its face points. */
    public static List<Component> lines(LeadTurret turret) {
        if (turret.toward() == null) return List.of();
        return List.of(Component.translatable("the_brine.gyroscope.title").withStyle(ChatFormatting.WHITE), Component.translatable("the_brine.gyroscope." + turret.toward().getSerializedName()).withStyle(ChatFormatting.GOLD));
    }
}

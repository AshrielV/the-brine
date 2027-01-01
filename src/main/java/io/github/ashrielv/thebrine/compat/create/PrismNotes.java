package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.ElectrumGate;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.MithrilDash;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.Recharge;
import io.github.ashrielv.thebrine.metal.ZincBeam;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import io.github.ashrielv.thebrine.hood.HoodEntity;
import io.github.ashrielv.thebrine.prism.PrismEntity;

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

    /** The same for one that points into a combinerator, and does nothing else. */
    static boolean feeds(PrismEntity prism, CombineratorEntity sink, List<Component> tooltip) {
        List<Component> lines = feeds(prism, sink);
        for (int i = 0; i < lines.size(); i++) CreateLang.builder().add(lines.get(i).copy()).forGoggles(tooltip, Math.min(i, 1));
        return true;
    }

    public static List<Component> feeds(PrismEntity prism, CombineratorEntity sink) {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable("the_brine.prism.piped").withStyle(ChatFormatting.WHITE)));
        Pylon pylon = prism.pylon();
        boolean fits = pylon == null || pylon.soul() == null || sink.accepts(HoodEntity.kind(pylon.soul()));
        lines.add(Component.translatable(KEY + (!fits ? "feeds.other" : sink.status().isGood() ? "feeds" : "feeds.nowhere")).withStyle(fits && sink.status().isGood() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (pylon != null && pylon.isGuest() && prism.guest().crowd() > 1) lines.add(Component.translatable(KEY + "feeds.wasted", prism.guest().crowd()).withStyle(ChatFormatting.GOLD));
        return lines;
    }

    /** The first one is the title. */
    public static List<Component> lines(Level level, PylonJob power) {
        if (power instanceof ZincBeam beam && beam.perches(level).isEmpty()) return List.of(Component.translatable(KEY + "zinc").withStyle(ChatFormatting.WHITE), Component.translatable(KEY + "zinc.missing", ZincBeam.NEAR).withStyle(ChatFormatting.GOLD));
        if (power instanceof ElectrumGate gate) return recharge("electrum", gate.recharge(), gate.canHurry(), gate.pylon().helpers());
        if (power instanceof MithrilDash dash) return recharge("mithril", dash.recharge(), false, dash.pylon().helpers());
        return power instanceof Etcher etcher ? etcher.notes() : List.of();
    }

    /** Only on servers: in a few words what it is doing at the moment, or what it waits for. */
    public static MutableComponent state(Level level, @Nullable Pylon pylon) {
        if (pylon == null || pylon.soul() == null) return state("nobody");
        if (!(pylon.power() instanceof PrismPower power) || !pylon.ascent().isAway()) return state("idle");
        if (!pylon.ascent().isThere()) return state("rising");
        if (power instanceof Etcher etcher && etcher.isCrafting()) return state("crafting", etcher.product().getHoverName());
        if (power.isLoading()) return Component.translatable(KEY + "recharging", time(power.left()));
        return power.isSignaled() ? state("active") : Component.translatable(KEY + "recharged");
    }

    private static MutableComponent state(String key, Object... arguments) {
        return Component.translatable(KEY + "state." + key, arguments);
    }

    /** What else there is to say about it, without what it does and how long that takes. */
    static List<MutableComponent> details(Level level, PylonJob power) {
        List<Component> lines = lines(level, power);
        if (lines.isEmpty()) return List.of();
        List<Component> rest = power instanceof ElectrumGate || power instanceof MithrilDash ? lines.subList(lines.size() - 1, lines.size()) : lines.subList(1, lines.size());
        // Without the colors.
        return rest.stream().map(line -> line.copy().setStyle(Style.EMPTY)).toList();
    }

    /**
     * @param hurries whether there is no need to wait for that
     * @param pace    how many times as fast as usual that goes
     */
    private static List<Component> recharge(String who, Recharge rest, boolean hurries, int pace) {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(KEY + who).withStyle(ChatFormatting.WHITE)));
        if (rest.left() > 0) lines.add(Component.translatable(KEY + (hurries ? "recharging.hurries" : "recharging"), time(Mth.positiveCeilDiv(rest.left(), pace))).withStyle(hurries ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        else if (rest.next() > 0) lines.add(Component.translatable(KEY + "recharged").withStyle(ChatFormatting.GREEN));
        // Nothing but a ship can dash.
        if (rest.next() <= 0) lines.add(Component.translatable(KEY + "no_ship").withStyle(ChatFormatting.GOLD));
        else if (rest.weight() > 0) lines.add(Component.translatable(KEY + "weighs", time(Mth.positiveCeilDiv(rest.next(), pace)), rest.weight()).withStyle(ChatFormatting.GRAY));
        else lines.add(Component.translatable(KEY + "rests", time(Mth.positiveCeilDiv(rest.next(), pace))).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    static MutableComponent time(int ticks) {
        return ticks < 1200 ? Component.translatable(KEY + "seconds", String.format(Locale.ROOT, "%.1f", ticks / 20F)) : Component.translatable(KEY + "minutes", ticks / 1200, ticks % 1200 / 20);
    }
}

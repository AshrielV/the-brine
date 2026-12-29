package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement.Kind;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.EmberCaster;
import io.github.ashrielv.thebrine.metal.LinkedBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Where the dawnstone or electrum blaze in the hand of a player should send its ember or its energy. */
final class LinkChoice {
    private static final List<BlockPos> CHOSEN = new ArrayList<>();

    /** What the frame around one of them belongs to. */
    private record Frame(BlockPos pos) {
    }

    private LinkChoice() {
    }

    private static int color(Kind kind) {
        return (kind == Kind.RECEIVERS ? Metal.DAWNSTONE : Metal.ELECTRUM).flame;
    }

    private static String key(Kind kind) {
        return "the_brine.pylon." + (kind == Kind.RECEIVERS ? "receiver" : "battery");
    }

    /** Returns whether that was one. */
    static boolean click(Kind kind, Player player, Level level, BlockPos pos) {
        if (!kind.takes(level, pos)) return false;
        if (!CHOSEN.contains(pos) && CHOSEN.size() < (kind == Kind.RECEIVERS ? EmberCaster.MOST : Dynamo.MOST)) CHOSEN.add(pos.immutable());
        Component name = level.getBlockState(pos).getBlock().getName().withStyle(ChatFormatting.WHITE);
        player.displayClientMessage(Component.translatable(key(kind), name, CHOSEN.size()).withColor(color(kind)), true);
        return true;
    }

    static boolean drop(BlockPos pos) {
        return CHOSEN.remove(pos);
    }

    static void clear() {
        CHOSEN.clear();
    }

    /** The pylon has been put down here. Returns what there is to say about that. */
    static List<Component> settle(Kind kind, BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        int all = CHOSEN.size();
        List<BlockPos> places = CHOSEN.stream().map(link -> link.subtract(pos)).filter(place -> LinkedBlaze.isWithin(place, kind == Kind.RECEIVERS ? EmberCaster.FAR : Dynamo.REACH)).toList();
        // An electrum one does not feed anybody without fuel.
        long far = kind == Kind.RECEIVERS ? places.stream().filter(place -> !LinkedBlaze.isWithin(place, EmberCaster.NEAR)).count() : places.size();
        if (!places.isEmpty()) lines.add(Component.translatable(key(kind) + ".linked", places.size()));
        if (all > places.size()) lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", all - places.size()).withStyle(ChatFormatting.RED));
        if (far > 0) lines.add(Component.translatable("the_brine.pylon.points_need_fuel", far).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.ofBurners(pos, places));
        return lines;
    }

    static void show(Kind kind, Level level) {
        CHOSEN.removeIf(link -> level.isLoaded(link) && !kind.takes(level, link));
        CHOSEN.forEach(link -> ArmChoice.outline(new Frame(link), level, link, color(kind)));
    }

    /** @param pylon what somebody looks at with a wrench */
    static void show(Level level, BlockPos pylon, LinkedBlaze job) {
        for (BlockPos place : job.links()) ArmChoice.outline(new Frame(pylon.offset(place)), level, pylon.offset(place), (job instanceof EmberCaster ? Metal.DAWNSTONE : Metal.ELECTRUM).flame);
    }
}

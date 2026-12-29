package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Stoker;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Which furnaces and the like the iron blaze in the hand of a player should help. */
final class HearthChoice {
    private static final List<BlockPos> CHOSEN = new ArrayList<>();

    /** What the frame around one of them belongs to. */
    private record Frame(BlockPos pos) {
    }

    private HearthChoice() {
    }

    /** Returns whether that was one. */
    static boolean click(Player player, Level level, BlockPos pos) {
        BlockPos hearth = Stoker.hearth(level, pos);
        if (hearth == null) return false;
        if (!CHOSEN.contains(hearth) && CHOSEN.size() < Stoker.MOST) CHOSEN.add(hearth);
        Component name = level.getBlockState(hearth).getBlock().getName().withStyle(ChatFormatting.WHITE);
        player.displayClientMessage(Component.translatable("the_brine.pylon.hearth", name, CHOSEN.size()).withColor(Metal.IRON.flame), true);
        return true;
    }

    static boolean drop(Level level, BlockPos pos) {
        BlockPos hearth = Stoker.hearth(level, pos);
        return CHOSEN.remove(hearth == null ? pos : hearth);
    }

    static void clear() {
        CHOSEN.clear();
    }

    /** The pylon has been put down here. Returns what there is to say about that. */
    static List<Component> settle(BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        int all = CHOSEN.size();
        List<BlockPos> places = CHOSEN.stream().map(hearth -> hearth.subtract(pos)).filter(Stoker::isWithinReach).toList();
        if (!places.isEmpty()) lines.add(Component.translatable("the_brine.pylon.hearths", places.size()));
        if (all > places.size()) lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", all - places.size()).withStyle(ChatFormatting.RED));
        if (places.size() > 1) lines.add(Component.translatable("the_brine.pylon.points_need_fuel", Math.min(places.size(), Stoker.STRONG) - 1).withStyle(ChatFormatting.GOLD));
        if (places.size() > Stoker.STRONG) lines.add(Component.translatable("the_brine.pylon.too_many_hearths", Stoker.STRONG).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.ofBurners(pos, places));
        return lines;
    }

    static void show(Level level) {
        CHOSEN.removeIf(hearth -> level.isLoaded(hearth) && !hearth.equals(Stoker.hearth(level, hearth)));
        CHOSEN.forEach(hearth -> outline(level, hearth));
    }

    /** @param pylon what somebody looks at with a wrench */
    static void show(Level level, BlockPos pylon, List<BlockPos> hearths) {
        for (BlockPos place : hearths) outline(level, pylon.offset(place));
    }

    private static void outline(Level level, BlockPos hearth) {
        ArmChoice.outline(new Frame(hearth), level, hearth, Metal.IRON.flame);
    }
}

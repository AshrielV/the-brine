package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Reactor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Which blaze burners the uranium blaze in the hand of a player should shoot at. */
final class BurnerChoice {
    private static final List<BlockPos> CHOSEN = new ArrayList<>();

    /** What the frame around one of them belongs to. */
    private record Frame(BlockPos pos) {
    }

    private BurnerChoice() {
    }

    /** Returns whether that was one. */
    static boolean click(Player player, Level level, BlockPos pos) {
        if (!BurnerReactor.isBurner(level, pos)) return false;
        if (!CHOSEN.contains(pos) && CHOSEN.size() < Reactor.MOST) CHOSEN.add(pos.immutable());
        Component name = level.getBlockState(pos).getBlock().getName().withStyle(ChatFormatting.WHITE);
        player.displayClientMessage(Component.translatable("the_brine.pylon.burner", name, CHOSEN.size()).withColor(Metal.URANIUM.flame), true);
        return true;
    }

    static boolean drop(BlockPos pos) {
        return CHOSEN.remove(pos);
    }

    static void clear() {
        CHOSEN.clear();
    }

    /** The pylon has been put down here. Returns what there is to say about that. */
    static List<Component> settle(BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        int all = CHOSEN.size();
        List<BlockPos> places = CHOSEN.stream().map(burner -> burner.subtract(pos)).filter(Reactor::isWithinReach).toList();
        if (!places.isEmpty()) lines.add(Component.translatable("the_brine.pylon.burners", places.size()));
        if (all > places.size()) lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", all - places.size()).withStyle(ChatFormatting.RED));
        if (places.size() > Reactor.RELIABLE) lines.add(Component.translatable("the_brine.pylon.too_many_burners", Reactor.RELIABLE).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.ofBurners(pos, places));
        return lines;
    }

    static void show(Level level) {
        CHOSEN.removeIf(burner -> level.isLoaded(burner) && !BurnerReactor.isBurner(level, burner));
        CHOSEN.forEach(burner -> outline(level, burner));
    }

    /** @param pylon what somebody looks at with a wrench */
    static void show(Level level, BlockPos pylon, List<BlockPos> burners) {
        for (BlockPos place : burners) outline(level, pylon.offset(place));
    }

    private static void outline(Level level, BlockPos burner) {
        ArmChoice.outline(new Frame(burner), level, burner, Metal.URANIUM.flame);
    }
}

package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.Mode;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Where the tin blaze in the hand of a player should bring what it finds. There is only one such place, so the last click counts. */
final class ChestChoice {
    /** What the frame around it belongs to. */
    private static final Object FRAME = new Object();
    @Nullable
    private static BlockPos chosen;

    private ChestChoice() {
    }

    /** Returns whether that was one. */
    static boolean click(Player player, Level level, BlockPos pos) {
        if (!TinGatherer.isChest(level, pos)) return false;
        chosen = pos.immutable();
        player.displayClientMessage(Component.translatable("the_brine.pylon.chest", name(level, pos)).withColor(Mode.DEPOSIT.getColor()), true);
        return true;
    }

    private static Component name(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock().getName().withStyle(ChatFormatting.WHITE);
    }

    static boolean drop(BlockPos pos) {
        if (!pos.equals(chosen)) return false;
        chosen = null;
        return true;
    }

    static void clear() {
        chosen = null;
    }

    /** The pylon has been put down here. Returns what there is to say about that. */
    static List<Component> settle(BlockPos pos) {
        Level level = Minecraft.getInstance().level;
        BlockPos place = chosen == null ? null : chosen.subtract(pos);
        List<Component> lines = new ArrayList<>();
        if (place == null || level == null) return lines;
        if (!Cupbearers.isWithin(level, pos, place, TinGatherer.FAR)) {
            lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", 1).withStyle(ChatFormatting.RED));
            return lines;
        }
        lines.add(Component.translatable("the_brine.pylon.brings", name(level, chosen)));
        if (!Cupbearers.isWithin(level, pos, place, TinGatherer.NEAR)) lines.add(Component.translatable("the_brine.pylon.points_need_fuel", 1).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.of(pos, place));
        return lines;
    }

    static void show(Level level) {
        if (chosen != null && level.isLoaded(chosen) && !TinGatherer.isChest(level, chosen)) chosen = null;
        show(level, chosen);
    }

    static void show(Level level, @Nullable BlockPos pos) {
        if (pos != null) ArmChoice.outline(FRAME, level, pos, Mode.DEPOSIT.getColor());
    }
}

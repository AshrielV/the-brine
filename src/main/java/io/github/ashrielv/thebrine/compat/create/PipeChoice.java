package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.Mode;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.Pipework;
import io.github.ashrielv.thebrine.metal.Vessel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Which containers a player has chosen for the copper blaze in their hand, and how they belong together. {@link ArmChoice} asks this whenever there is one. */
final class PipeChoice {
    /** Where they are in the world. */
    private static final Pipework CHOSEN = new Pipework();

    /** What a frame belongs to. */
    private record Frame(BlockPos pos) {
    }

    private PipeChoice() {
    }

    /** Returns whether that was one. */
    static boolean click(Player player, Level level, BlockPos pos) {
        if (!Vessel.isOne(level, pos)) return false;
        Component block = level.getBlockState(pos).getBlock().getName().withStyle(ChatFormatting.WHITE);
        Pipework.Click click = CHOSEN.click(pos);
        // Those get what they burn, no matter which input they belong to.
        if (click != Pipework.Click.INPUT && Cupbearers.isPylon(level, pos)) player.displayClientMessage(Component.translatable("the_brine.pylon.pylon_output", block).withColor(Mode.DEPOSIT.getColor()), true);
        else player.displayClientMessage(switch (click) {
            case INPUT -> Component.translatable("the_brine.pylon.input", block).withColor(Mode.TAKE.getColor());
            case OUTPUT -> Component.translatable("the_brine.pylon.output", block).withColor(Mode.DEPOSIT.getColor());
            case SHARED -> Component.translatable("the_brine.pylon.shared_output", block).withColor(Mode.DEPOSIT.getColor());
            case FULL -> Component.translatable("the_brine.pylon.too_many_inputs", Pipework.INPUTS, block).withStyle(ChatFormatting.RED);
        }, true);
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
        Level level = Minecraft.getInstance().level;
        Pipework pipes = CHOSEN.map(place -> place.subtract(pos));
        int outside = (int) pipes.places().stream().filter(place -> !Cupbearers.isWithin(level, pos, place, Cupbearers.FAR)).count();
        pipes.removeIf(place -> !Cupbearers.isWithin(level, pos, place, Cupbearers.FAR));
        pipes.tidy(place -> Cupbearers.isPylon(level, pos.offset(place)));
        int inputs = pipes.routes().size(), outputs = pipes.places().size() - inputs, far = (int) pipes.places().stream().filter(place -> !Cupbearers.isWithin(level, pos, place, Cupbearers.NEAR)).count();
        List<Component> lines = new ArrayList<>();
        if (inputs > 0) lines.add(Component.translatable("the_brine.pylon.pipes", inputs, outputs));
        if (outside > 0) lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", outside).withStyle(ChatFormatting.RED));
        if (inputs > 1) lines.add(Component.translatable("the_brine.pylon.first_input_only").withStyle(ChatFormatting.GOLD));
        if (far > 0) lines.add(Component.translatable("the_brine.pylon.points_need_fuel", far).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.of(pos, pipes));
        return lines;
    }

    /** Frames around all that somebody has chosen so far. Those that have nothing to do with the last input are darker, but pylons have to do with all of them. */
    static void show(Level level) {
        CHOSEN.removeIf(pos -> level.isLoaded(pos) && !Vessel.isOne(level, pos));
        for (BlockPos pos : CHOSEN.places()) outline(level, pos, CHOSEN.isInput(pos), CHOSEN.isCurrent(pos) || !CHOSEN.isInput(pos) && Cupbearers.isPylon(level, pos) ? 1 : 0.45F);
    }

    /** The same for one that has been put down already. */
    static void show(Level level, BlockPos pylon, Pipework pipes) {
        for (BlockPos place : pipes.places()) outline(level, pylon.offset(place), pipes.isInput(place), 1);
    }

    private static void outline(Level level, BlockPos pos, boolean input, float shade) {
        int color = (input ? Mode.TAKE : Mode.DEPOSIT).getColor();
        ArmChoice.outline(new Frame(pos), level, pos, FastColor.ARGB32.color((int) (FastColor.ARGB32.red(color) * shade), (int) (FastColor.ARGB32.green(color) * shade), (int) (FastColor.ARGB32.blue(color) * shade)));
    }
}

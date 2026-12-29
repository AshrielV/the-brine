package io.github.ashrielv.thebrine.compat.create;

import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Route;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The route that a player plans for the guards of the bronze blaze in their hand. */
final class PatrolChoice {
    private static final int BRONZE = Metal.BRONZE.flame, RED = 0xFF5D6C;
    private static final double ABOVE = 0.12;
    /** How far below a click the ground may be. */
    private static final int DEEP = 3;
    /** The free places above the ground. */
    private static final List<BlockPos> CHOSEN = new ArrayList<>();

    /** What a line or a frame belongs to. */
    private record Mark(int point, boolean line) {
    }

    private PatrolChoice() {
    }

    /** That was always for the route, whatever comes of it. */
    static boolean click(Player player, Level level, BlockPos pos, Direction side) {
        BlockPos point = ground(level, pos, side);
        if (point == null) say(player, RED, "the_brine.patrol.no_ground");
        else if (CHOSEN.contains(point)) say(player, BRONZE, "the_brine.patrol." + (Route.isRound(CHOSEN) ? "round" : "point"), CHOSEN.indexOf(point) + 1);
        else if (CHOSEN.size() >= Route.MOST) say(player, RED, "the_brine.patrol.full", Route.MOST);
        else if (!CHOSEN.isEmpty() && !Route.isStep(CHOSEN.getLast(), point)) say(player, RED, "the_brine.patrol.too_far", Route.STEP);
        else {
            CHOSEN.add(point);
            say(player, BRONZE, "the_brine.patrol." + (Route.isRound(CHOSEN) ? "round" : "point"), CHOSEN.size());
        }
        return true;
    }

    private static void say(Player player, int color, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withColor(color), true);
    }

    private static BlockPos ground(Level level, BlockPos pos, Direction side) {
        BlockPos point = isFree(level, pos) || side == null ? pos : pos.relative(side);
        for (int i = 0; i <= DEEP; i++, point = point.below()) {
            if (!isFree(level, point)) return null;
            if (!isFree(level, point.below())) return point.immutable();
        }
        return null;
    }

    private static boolean isFree(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** A click on the ground below a point, or on what grows there. */
    static boolean drop(BlockPos pos) {
        return CHOSEN.remove(pos.above()) || CHOSEN.remove(pos);
    }

    static void clear() {
        CHOSEN.clear();
    }

    /** The pylon has been put down here. Returns what there is to say about that. */
    static List<Component> settle(BlockPos pos) {
        if (CHOSEN.isEmpty()) return List.of();
        List<Component> lines = new ArrayList<>();
        List<BlockPos> places = CHOSEN.stream().map(point -> point.subtract(pos)).toList();
        if (!Route.isRound(places)) lines.add(Component.translatable("the_brine.patrol.open").withStyle(ChatFormatting.RED));
        else if (!places.stream().allMatch(place -> place.closerThan(BlockPos.ZERO, Route.FAR))) lines.add(Component.translatable("the_brine.patrol.away").withStyle(ChatFormatting.RED));
        else {
            lines.add(Component.translatable("the_brine.patrol.planned", places.size()));
            lines.add(Component.translatable("the_brine.patrol.needs_fuel").withStyle(ChatFormatting.GOLD));
            PacketDistributor.sendToServer(ArmPlacement.Reply.ofBurners(pos, places));
        }
        return lines;
    }

    static void show(Level level) {
        show(level, CHOSEN);
    }

    /** The way back to the first point is red if it is too long. */
    static void show(Level level, List<BlockPos> points) {
        for (int i = 0; i < points.size(); i++) {
            BlockPos from = points.get(i), to = points.get((i + 1) % points.size());
            Outliner.getInstance().showAABB(new Mark(i, false), new AABB(from.getX() + 0.25, from.getY(), from.getZ() + 0.25, from.getX() + 0.75, from.getY() + ABOVE, from.getZ() + 0.75)).colored(BRONZE).lineWidth(1 / 16F);
            if (points.size() < 2 || points.size() == 2 && i == 1) continue;
            Outliner.getInstance().showLine(new Mark(i, true), middle(from), middle(to)).colored(Route.isStep(from, to) ? BRONZE : RED).lineWidth(1 / 16F);
        }
    }

    private static Vec3 middle(BlockPos point) {
        return Vec3.atBottomCenterOf(point).add(0, ABOVE, 0);
    }
}

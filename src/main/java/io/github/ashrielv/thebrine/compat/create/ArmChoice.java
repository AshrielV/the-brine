package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllItems;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.Mode;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsClient;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.create.ArmPlacement.Kind;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.metal.LinkedBlaze;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Which inputs and outputs a player has chosen for the nickel blaze in their hand. Clicks, outlines and messages are those of a mechanical arm. If it is a copper one, {@link PipeChoice} knows about them, {@link ChestChoice} if it is one of tin, {@link BurnerChoice} if it is one of uranium, {@link HearthChoice} if it is one of iron, {@link LinkChoice} for those of dawnstone and electrum, and {@link PatrolChoice} if it is one of bronze. */
public final class ArmChoice {
    private static final List<ArmInteractionPoint> CHOSEN = new ArrayList<>();
    private static ItemStack held = ItemStack.EMPTY;
    /** The pylon that somebody looks at with a wrench, and what it reaches for. */
    @Nullable
    private static BlockPos inspected;
    private static List<ArmInteractionPoint> shown = List.of();
    /** What has come of it, for a moment after they have put it down. There can be more to say than fits into one line. */
    private static final int NOTES = 80;
    private static List<Component> notes = List.of();
    private static int noteTicks;

    private ArmChoice() {
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        modBus.addListener((RegisterGuiLayersEvent event) -> {
            event.registerAboveAll(TheBrine.id("pylon_notes"), ArmChoice::render);
            GreenFire.load();
        });
        bus.addListener(ArmChoice::click);
        bus.addListener(ArmChoice::drop);
        bus.addListener((ClientTickEvent.Post event) -> tick());
    }

    private static void click(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Kind kind = Kind.of(held);
        if (kind == null || !event.getLevel().isClientSide || player.isSpectator()) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (kind != Kind.ITEMS) {
            if (!switch (kind) {
                case FLUIDS -> PipeChoice.click(player, event.getLevel(), pos);
                case CHEST -> ChestChoice.click(player, event.getLevel(), pos);
                case BURNERS -> BurnerChoice.click(player, event.getLevel(), pos);
                case HEARTHS -> HearthChoice.click(player, event.getLevel(), pos);
                case RECEIVERS, BATTERIES -> LinkChoice.click(kind, player, event.getLevel(), pos);
                case PATROL -> ArmPlacement.isPlanning(player, held, event.getLevel(), pos) && PatrolChoice.click(player, event.getLevel(), pos, event.getFace());
                case ITEMS -> false;
            }) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        ArmInteractionPoint point = at(pos);
        if (point == null) {
            point = ArmInteractionPoint.create(event.getLevel(), pos, state);
            if (point == null) return;
            CHOSEN.add(point);
        }
        point.cycleMode();
        Mode mode = point.getMode();
        CreateLang.builder().translate(mode.getTranslationKey(), CreateLang.blockName(state).style(ChatFormatting.WHITE)).color(mode.getColor()).sendStatus(player);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void drop(PlayerInteractEvent.LeftClickBlock event) {
        Kind kind = Kind.of(held);
        if (kind == null || !event.getLevel().isClientSide) return;
        if (switch (kind) {
            case ITEMS -> CHOSEN.remove(at(event.getPos()));
            case FLUIDS -> PipeChoice.drop(event.getPos());
            case CHEST -> ChestChoice.drop(event.getPos());
            case BURNERS -> BurnerChoice.drop(event.getPos());
            case HEARTHS -> HearthChoice.drop(event.getLevel(), event.getPos());
            case RECEIVERS, BATTERIES -> LinkChoice.drop(event.getPos());
            case PATROL -> PatrolChoice.drop(event.getPos());
        }) event.setCanceled(true);
    }

    @Nullable
    private static ArmInteractionPoint at(BlockPos pos) {
        for (ArmInteractionPoint point : CHOSEN) if (point.getPos().equals(pos)) return point;
        return null;
    }

    /** The pylon has been put down here. */
    static void settle(BlockPos pos, Kind kind) {
        List<Component> lines = switch (kind) {
            case ITEMS -> settle(pos);
            case FLUIDS -> PipeChoice.settle(pos);
            case CHEST -> ChestChoice.settle(pos);
            case BURNERS -> BurnerChoice.settle(pos);
            case HEARTHS -> HearthChoice.settle(pos);
            case RECEIVERS, BATTERIES -> LinkChoice.settle(kind, pos);
            case PATROL -> PatrolChoice.settle(pos);
        };
        notes = lines;
        noteTicks = lines.isEmpty() ? 0 : NOTES;
        // The last click may still be there.
        if (!lines.isEmpty()) Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
        clear();
    }

    private static void clear() {
        CHOSEN.clear();
        PipeChoice.clear();
        ChestChoice.clear();
        BurnerChoice.clear();
        HearthChoice.clear();
        LinkChoice.clear();
        PatrolChoice.clear();
        held = ItemStack.EMPTY;
    }

    private static List<Component> settle(BlockPos pos) {
        int all = CHOSEN.size();
        CHOSEN.removeIf(point -> !point.getPos().closerThan(pos, NickelArm.FAR));
        int inputs = 0, outputs = 0, far = 0;
        for (ArmInteractionPoint point : CHOSEN) {
            if (point.getMode() == Mode.TAKE) inputs++;
            else outputs++;
            if (!point.getPos().closerThan(pos, NickelArm.near())) far++;
        }
        List<Component> lines = new ArrayList<>();
        if (inputs + outputs > 0) lines.add(CreateLang.translateDirect("mechanical_arm.summary", inputs, outputs).withStyle(ChatFormatting.WHITE));
        if (all > CHOSEN.size()) lines.add(CreateLang.translateDirect("mechanical_arm.points_outside_range", all - CHOSEN.size()).withStyle(ChatFormatting.RED));
        if (far > 0) lines.add(Component.translatable("the_brine.pylon.points_need_fuel", far).withStyle(ChatFormatting.GOLD));
        PacketDistributor.sendToServer(ArmPlacement.Reply.of(pos, CHOSEN));
        return lines;
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (noteTicks > 0 && !minecraft.isPaused()) noteTicks--;
        if (player == null || minecraft.level == null) {
            clear();
            inspected = null;
            noteTicks = 0;
            return;
        }
        ItemStack hand = player.getMainHandItem();
        Kind kind = Kind.of(hand);
        if (kind == null) held = ItemStack.EMPTY;
        else {
            if (!ItemStack.isSameItemSameComponents(hand, held)) clear();
            held = hand;
            if (kind == Kind.FLUIDS) PipeChoice.show(minecraft.level);
            if (kind == Kind.CHEST) ChestChoice.show(minecraft.level);
            if (kind == Kind.BURNERS) BurnerChoice.show(minecraft.level);
            if (kind == Kind.HEARTHS) HearthChoice.show(minecraft.level);
            if (kind == Kind.RECEIVERS || kind == Kind.BATTERIES) LinkChoice.show(kind, minecraft.level);
            if (kind == Kind.PATROL) PatrolChoice.show(minecraft.level);
            CHOSEN.removeIf(point -> point.getLevel() != minecraft.level || !point.isValid());
            CHOSEN.forEach(ArmChoice::outline);
        }
        inspect(minecraft, hand);
    }

    private static void inspect(Minecraft minecraft, ItemStack hand) {
        BlockPos pos = AllItems.WRENCH.isIn(hand) && minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null;
        Pylon pylon = pos == null ? null : Pylon.at(minecraft.level, pos);
        if (pylon != null && pylon.job() instanceof Cupbearers bearers) PipeChoice.show(minecraft.level, pos, bearers.pipes());
        if (pylon != null && pylon.job() instanceof TinGatherer gatherer) ChestChoice.show(minecraft.level, gatherer.target());
        if (pylon != null && pylon.job() instanceof BurnerReactor reactor) BurnerChoice.show(minecraft.level, pos, reactor.burners());
        if (pylon != null && pylon.job() instanceof Stoker stoker) HearthChoice.show(minecraft.level, pos, stoker.hearths());
        if (pylon != null && pylon.job() instanceof LinkedBlaze linked) LinkChoice.show(minecraft.level, pos, linked);
        if (pylon != null && pylon.job() instanceof Patrol patrol) PatrolChoice.show(minecraft.level, patrol.route().points().stream().map(pos::offset).toList());
        if (pylon == null || !(pylon.job() instanceof NickelArm arm)) {
            inspected = null;
            return;
        }
        if (!pos.equals(inspected)) {
            inspected = pos.immutable();
            shown = arm.points(minecraft.level);
        }
        for (ArmInteractionPoint point : shown) if (point.isValid()) outline(point);
    }

    private static void outline(ArmInteractionPoint point) {
        outline(point, point.getLevel(), point.getPos(), point.getMode().getColor());
    }

    /** @param key what the frame belongs to, so that there is only one of it */
    static void outline(Object key, Level level, BlockPos pos, int color) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        if (!shape.isEmpty()) Outliner.getInstance().showAABB(key, shape.bounds().move(pos)).colored(color).lineWidth(1 / 16F);
    }

    /** Where the game puts its own message, but upwards from there. */
    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (noteTicks <= 0 || minecraft.options.hideGui) return;
        int alpha = (int) Mth.clamp((noteTicks - delta.getGameTimeDeltaPartialTick(false)) * 255 / 20, 0, 255);
        if (alpha <= 8) return;
        // Create has its own hint for the plaque in the same place.
        ValueSettingsClient hint = CreateClient.VALUE_SETTINGS_HANDLER;
        int taken = hint.hoverTicks > 0 && hint.lastHoverTip != null ? 12 * hint.lastHoverTip.size() + 15 : 0;
        int y = graphics.guiHeight() - 72 - taken - 11 * (notes.size() - 1);
        for (Component line : notes) {
            graphics.drawCenteredString(minecraft.font, line, graphics.guiWidth() / 2, y, alpha << 24 | 0xFFFFFF);
            y += 11;
        }
    }
}

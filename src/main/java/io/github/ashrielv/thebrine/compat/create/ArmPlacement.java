package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonItem;
import io.github.ashrielv.thebrine.pet.Soul;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Whoever holds a pylon with a nickel blaze chooses its inputs and outputs by clicking on them, and then puts it down, like a mechanical arm.
 * The choice is only known to their game until then, so the server asks for it.
 */
public final class ArmPlacement {
    private static final String POINTS = "Points";
    /** Where players have just put down a pylon, whose points are still on their way. */
    private static final Map<UUID, BlockPos> ASKED = new HashMap<>();

    private ArmPlacement() {
    }

    /** From the server: that is where the pylon is. */
    public record Request(BlockPos pos) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(TheBrine.id("pylon_points_request"));
        static final StreamCodec<ByteBuf, Request> STREAM_CODEC = BlockPos.STREAM_CODEC.map(Request::new, Request::pos);

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    /** To the server: that is what it should reach for. */
    public record Reply(BlockPos pos, CompoundTag points) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(TheBrine.id("pylon_points"));
        static final StreamCodec<ByteBuf, Reply> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Reply::pos, ByteBufCodecs.COMPOUND_TAG, Reply::points, Reply::new);

        static Reply of(BlockPos pos, Iterable<ArmInteractionPoint> points) {
            ListTag list = new ListTag();
            for (ArmInteractionPoint point : points) list.add(point.serialize(pos));
            CompoundTag tag = new CompoundTag();
            tag.put(POINTS, list);
            return new Reply(pos, tag);
        }

        @Override
        public Type<Reply> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Request.TYPE, Request.STREAM_CODEC, (request, context) -> ArmChoice.settle(request.pos()));
        registrar.playToServer(Reply.TYPE, Reply.STREAM_CODEC, (reply, context) -> assign(context.player(), reply));
    }

    public static void listen(IEventBus bus) {
        // The other half of this is in ArmChoice. Without it a depot, for example, would hand over what is on it.
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getLevel().isClientSide || event.getEntity().isSpectator() || !isArm(event.getEntity().getMainHandItem()) || !isInteractable(event.getLevel(), event.getPos())) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> ASKED.remove(event.getEntity().getUUID()));
    }

    /** Whether this is a pylon with a nickel blaze in it. */
    public static boolean isArm(ItemStack stack) {
        if (!(stack.getItem() instanceof PylonItem)) return false;
        Soul soul = stack.get(Content.SOUL.get());
        return soul != null && soul.metal() == Metal.NICKEL;
    }

    public static boolean isInteractable(Level level, BlockPos pos) {
        return ArmInteractionPoint.isInteractable(level, pos, level.getBlockState(pos));
    }

    public static void ask(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer placer) || !placer.connection.hasChannel(Request.TYPE)) return;
        ASKED.put(player.getUUID(), pos.immutable());
        PacketDistributor.sendToPlayer(placer, new Request(pos.immutable()));
    }

    private static void assign(Player player, Reply reply) {
        if (!reply.pos().equals(ASKED.remove(player.getUUID())) || !player.level().isLoaded(reply.pos())) return;
        assign(player.level(), reply.pos(), reply.points());
    }

    static void assign(Level level, BlockPos pos, CompoundTag points) {
        Pylon pylon = Pylon.at(level, pos);
        if (pylon != null && pylon.job() instanceof NickelArm arm) arm.setPoints(points.getList(POINTS, Tag.TAG_COMPOUND));
    }

    /** What the game of a player would do with these points. */
    public static void assign(Level level, BlockPos pos, Iterable<ArmInteractionPoint> points) {
        assign(level, pos, Reply.of(pos, points).points());
    }
}

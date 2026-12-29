package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Cupbearers;
import io.github.ashrielv.thebrine.compat.EmberLinks;
import io.github.ashrielv.thebrine.metal.Dynamo;
import io.github.ashrielv.thebrine.metal.LinkedBlaze;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.metal.Patrol;
import io.github.ashrielv.thebrine.metal.Pipework;
import io.github.ashrielv.thebrine.metal.Stoker;
import io.github.ashrielv.thebrine.metal.Vessel;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonItem;
import io.github.ashrielv.thebrine.pet.Soul;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Whoever holds a pylon with a nickel or copper blaze chooses its inputs and outputs by clicking on them, and then puts it down, like a mechanical arm. For tin it is one chest, for uranium any number of blaze burners, for iron anything that makes heat, for dawnstone whatever receives ember, for electrum whatever takes energy, and for bronze the route of a patrol, see {@link PatrolChoice}.
 * The choice is only known to their game until then, so the server asks for it.
 */
public final class ArmPlacement {
    private static final String POINTS = "Points", CHEST = "Chest", BURNERS = "Burners";
    /** Where players have just put down a pylon, whose points are still on their way. */
    private static final Map<UUID, BlockPos> ASKED = new HashMap<>();

    private ArmPlacement() {
    }

    /** What the blaze in a pylon reaches for. */
    public enum Kind {
        ITEMS, FLUIDS, CHEST, BURNERS, HEARTHS, RECEIVERS, BATTERIES, PATROL;

        static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Kind::ordinal);

        /** What there is to choose with this in the hand, or null if there is nothing. */
        @Nullable
        static Kind of(ItemStack stack) {
            Soul soul = stack.getItem() instanceof PylonItem ? stack.get(Content.SOUL.get()) : null;
            Metal metal = soul == null ? null : soul.metal();
            return metal == null ? null : switch (metal) {
                case NICKEL -> ITEMS;
                case COPPER -> FLUIDS;
                case TIN -> CHEST;
                case URANIUM -> BURNERS;
                case IRON -> HEARTHS;
                case DAWNSTONE -> RECEIVERS;
                case ELECTRUM -> BATTERIES;
                case BRONZE -> PATROL;
                default -> null;
            };
        }

        boolean takes(Level level, BlockPos pos) {
            return switch (this) {
                case ITEMS -> ArmInteractionPoint.isInteractable(level, pos, level.getBlockState(pos));
                case FLUIDS -> Vessel.isOne(level, pos);
                case CHEST -> TinGatherer.isChest(level, pos);
                case BURNERS -> BurnerReactor.isBurner(level, pos);
                case HEARTHS -> Stoker.hearth(level, pos) != null;
                case RECEIVERS -> EmberLinks.isReceiver(level, pos);
                case BATTERIES -> Dynamo.isCell(level, pos);
                // Any ground will do, but not whenever somebody clicks on it.
                case PATROL -> false;
            };
        }
    }

    /** From the server: that is where the pylon is. */
    public record Request(BlockPos pos, Kind kind) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(TheBrine.id("pylon_points_request"));
        static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Request::pos, Kind.STREAM_CODEC, Request::kind, Request::new);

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
            return of(pos, list);
        }

        /** @param pipes with all places seen from the pylon */
        static Reply of(BlockPos pos, Pipework pipes) {
            return of(pos, pipes.save());
        }

        /** @param chest seen from the pylon */
        static Reply of(BlockPos pos, BlockPos chest) {
            CompoundTag place = new CompoundTag();
            place.put(CHEST, NbtUtils.writeBlockPos(chest));
            ListTag list = new ListTag();
            list.add(place);
            return of(pos, list);
        }

        /** @param burners seen from the pylon */
        static Reply ofBurners(BlockPos pos, List<BlockPos> burners) {
            CompoundTag tag = new CompoundTag();
            tag.putLongArray(BURNERS, burners.stream().mapToLong(BlockPos::asLong).toArray());
            return new Reply(pos, tag);
        }

        private static Reply of(BlockPos pos, ListTag list) {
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
        registrar.playToClient(Request.TYPE, Request.STREAM_CODEC, (request, context) -> ArmChoice.settle(request.pos(), request.kind()));
        registrar.playToServer(Reply.TYPE, Reply.STREAM_CODEC, (reply, context) -> assign(context.player(), reply));
    }

    public static void listen(IEventBus bus) {
        // The other half of this is in ArmChoice. Without it a depot, for example, would hand over what is on it.
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getLevel().isClientSide || event.getEntity().isSpectator() || !isChoosing(event.getEntity().getMainHandItem(), event.getLevel(), event.getPos()) && !isPlanning(event.getEntity(), event.getEntity().getMainHandItem(), event.getLevel(), event.getPos())) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> ASKED.remove(event.getEntity().getUUID()));
    }

    /** Whether a click there with this in the hand is about what the blaze in it reaches for. */
    public static boolean isChoosing(ItemStack stack, Level level, BlockPos pos) {
        Kind kind = Kind.of(stack);
        return kind != null && kind.takes(level, pos);
    }

    /** Whether a click there chooses a point of a patrol. Whoever sneaks puts the pylon down instead, and machines never plan anything. */
    static boolean isPlanning(Player player, ItemStack stack, Level level, BlockPos pos) {
        return Kind.of(stack) == Kind.PATROL && !player.isSecondaryUseActive() && !(player instanceof FakePlayer) && level.getBlockState(pos).getMenuProvider(level, pos) == null;
    }

    /** Whether sneaking is the way to put this one down, and not to let the blaze out. */
    public static boolean isPlaced(ItemStack stack) {
        return Kind.of(stack) == Kind.PATROL;
    }

    /** Only if there is something to ask for. */
    public static void ask(ItemStack stack, Player player, BlockPos pos) {
        Kind kind = Kind.of(stack);
        if (kind == null || !(player instanceof ServerPlayer placer) || !placer.connection.hasChannel(Request.TYPE)) return;
        ASKED.put(player.getUUID(), pos.immutable());
        PacketDistributor.sendToPlayer(placer, new Request(pos.immutable(), kind));
    }

    private static void assign(Player player, Reply reply) {
        if (!reply.pos().equals(ASKED.remove(player.getUUID())) || !player.level().isLoaded(reply.pos())) return;
        assign(player.level(), reply.pos(), reply.points());
    }

    static void assign(Level level, BlockPos pos, CompoundTag points) {
        Pylon pylon = Pylon.at(level, pos);
        if (pylon == null) return;
        ListTag list = points.getList(POINTS, Tag.TAG_COMPOUND);
        if (pylon.job() instanceof NickelArm arm) arm.setPoints(list);
        else if (pylon.job() instanceof Cupbearers bearers) bearers.setPipes(Pipework.load(list));
        else if (pylon.job() instanceof TinGatherer gatherer) gatherer.setChest(NbtUtils.readBlockPos(list.getCompound(0), CHEST).orElse(null));
        else if (pylon.job() instanceof BurnerReactor reactor) reactor.setBurners(Arrays.stream(points.getLongArray(BURNERS)).mapToObj(BlockPos::of).toList());
        else if (pylon.job() instanceof Stoker stoker) stoker.setHearths(Arrays.stream(points.getLongArray(BURNERS)).mapToObj(BlockPos::of).toList());
        else if (pylon.job() instanceof Patrol patrol) patrol.setRoute(Arrays.stream(points.getLongArray(BURNERS)).mapToObj(BlockPos::of).toList());
        else if (pylon.job() instanceof LinkedBlaze linked) linked.setLinks(Arrays.stream(points.getLongArray(BURNERS)).mapToObj(BlockPos::of).toList());
        // So that whoever looks at it with a wrench sees them.
        if (level.getBlockEntity(pos) instanceof WorkingPylon working) working.notifyUpdate();
    }

    /** What the game of a player would do with these points. */
    public static void assign(Level level, BlockPos pos, Iterable<ArmInteractionPoint> points) {
        assign(level, pos, Reply.of(pos, points).points());
    }

    /** @param chest where it is in the world */
    public static void assign(Level level, BlockPos pos, BlockPos chest) {
        assign(level, pos, Reply.of(pos, chest.subtract(pos)).points());
    }

    /** @param burners where they are in the world, or the furnaces for iron */
    public static void assignBurners(Level level, BlockPos pos, List<BlockPos> burners) {
        assign(level, pos, Reply.ofBurners(pos, burners.stream().map(burner -> burner.subtract(pos)).toList()).points());
    }

    /** @param pipes with all places where they are in the world */
    public static void assign(Level level, BlockPos pos, Pipework pipes) {
        assign(level, pos, Reply.of(pos, pipes.map(place -> place.subtract(pos))).points());
    }
}

package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** What a hood knows: its network, and with that the prism that its blaze belongs to. */
public class HoodEntity extends BlockEntity {
    private static final String ID = "Id", NETWORK = "Network", KIND = "Kind", STATUS = "Status", SIZE = "Size";
    /** Ticks between two looks at its pylon, and at where its pipe leads if nothing seems to have changed. */
    private static final int PACE = 5, AGAIN = 40;

    /** What there is to say about it. */
    public enum Status {
        /** There is no pylon below it, or nobody in that. */
        NO_PYLON, NOBODY,
        /** Its pipe does not lead to any prism. */
        NO_OUTPUT,
        /** Nobody has linked its network to a prism. */
        UNLINKED,
        /** It is linked to one, but its pipe leads to others only. */
        UNREACHABLE,
        /** All is well. */
        LINKED;

        public boolean isGood() {
            return this == LINKED;
        }
    }

    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID network;
    /** Who has been below it the last time, or empty for nobody. */
    private String kind = "";
    private Status status = Status.NOBODY;
    /** How many hoods there are in its network. */
    private int size;
    // Only on servers: where its pipe leads.
    private List<BlockPos> ends = List.of();
    private int seen = -1;
    private long looked;

    public HoodEntity(BlockPos pos, BlockState state) {
        super(Content.HOOD_ENTITY.get(), pos, state);
    }

    /** The name of what is in a pylon. All blazes of the same metal are of one kind, and so are all without any. */
    public static String kind(Soul soul) {
        return soul.metal() == null ? "blaze" : soul.metal().name();
    }

    private Direction top() {
        return BlazeHood.top(this.getBlockState());
    }

    /** The one below it, if it points the same way, or null. */
    @Nullable
    public Pylon pylon() {
        if (this.level == null) return null;
        Pylon pylon = Pylon.at(this.level, this.worldPosition.relative(this.top(), -1));
        return pylon != null && pylon.mount().top() == this.top() ? pylon : null;
    }

    /** Null as long as there is no blaze below it. */
    @Nullable
    public UUID network() {
        return this.network;
    }

    public Status status() {
        return this.status;
    }

    /** On both sides. */
    public int size() {
        return this.size;
    }

    void tick(ServerLevel level) {
        if ((level.getGameTime() + this.worldPosition.hashCode()) % PACE != 0) return;
        this.settle(level);
        this.route(level);
    }

    /** A blaze that is gone, or is another one now, is out of the network. A new one begins with one of its own. */
    private void settle(ServerLevel level) {
        if (!level.isLoaded(this.worldPosition.relative(this.top(), -1))) return;
        Pylon pylon = this.pylon();
        String kind = pylon == null || pylon.soul() == null ? "" : kind(pylon.soul());
        if (!kind.equals(this.kind)) {
            this.leave(level);
            this.kind = kind;
        }
        if (kind.isEmpty()) return;
        if (this.network == null) this.network = UUID.randomUUID();
        // It may also be a copy of one with another blaze.
        while (!HoodNetworks.of(level).join(this.network, this.id, kind)) this.network = UUID.randomUUID();
        this.setChanged();
    }

    void leave(ServerLevel level) {
        if (this.network != null) HoodNetworks.of(level).leave(this.network, this.id);
        this.network = null;
        this.setChanged();
    }

    /** Right after somebody has put it down, maybe with one that knows a network already. */
    void greet(ServerLevel level, @Nullable ServerPlayer player, @Nullable UUID network) {
        Pylon pylon = this.pylon();
        if (pylon != null && pylon.soul() != null) {
            this.kind = kind(pylon.soul());
            this.network = network;
        }
        this.settle(level);
        this.route(level);
        if (player == null) return;
        boolean nobody = this.network == null;
        player.displayClientMessage(Component.translatable(nobody ? "the_brine.hood.nobody_below" : network != null && network.equals(this.network) ? "the_brine.hood.connected" : "the_brine.hood.new_network").withStyle(nobody ? ChatFormatting.GOLD : ChatFormatting.WHITE), true);
    }

    /** What its network has agreed on, or null if it has none. */
    @Nullable
    public HoodNetworks.Network agreement(ServerLevel level) {
        return HoodNetworks.of(level).get(this.network);
    }

    /** The prism that its blaze goes to, or null if there is no way. */
    @Nullable
    public PrismEntity route(ServerLevel level) {
        long now = level.getGameTime();
        if (this.seen != Pipes.changes() || now >= this.looked + AGAIN || now < this.looked) {
            this.seen = Pipes.changes();
            this.looked = now;
            this.ends = Pipes.prisms(level, new Pipes.Step(this.worldPosition.relative(this.top()), this.top()));
        }
        HoodNetworks.Network network = this.agreement(level);
        PrismEntity goal = null;
        if (network != null && network.prism() != null) for (BlockPos end : this.ends) {
            if (level.isLoaded(end) && level.getBlockEntity(end) instanceof PrismEntity prism && prism.id().equals(network.prism())) goal = prism;
        }
        Status status = this.kind.isEmpty() ? this.pylon() == null ? Status.NO_PYLON : Status.NOBODY : this.ends.isEmpty() ? Status.NO_OUTPUT : network == null || network.prism() == null ? Status.UNLINKED : goal == null ? Status.UNREACHABLE : Status.LINKED;
        int size = network == null ? 0 : network.size();
        if (status != this.status || size != this.size) {
            this.status = status;
            this.size = size;
            level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
        this.light(level, status.isGood());
        return goal;
    }

    /** Something smolders in there if all is well. */
    private void light(ServerLevel level, boolean lit) {
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeHood.LIT) != lit) level.setBlock(this.worldPosition, state.setValue(BlazeHood.LIT, lit), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** For goggles, on clients. The first one is the title. */
    public List<Component> lines() {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable("the_brine.hood.title").withStyle(ChatFormatting.WHITE)));
        lines.add(Component.translatable("the_brine.hood." + this.status.name().toLowerCase(Locale.ROOT) + (this.status == Status.UNLINKED && !Tethers.isLoaded() ? ".no_sable" : "")).withStyle(this.status.isGood() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (this.size > 0) lines.add(Component.translatable(this.size == 1 ? "the_brine.hood.alone" : "the_brine.hood.size", this.size).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    public Mount mount() {
        return Mount.of(this.top());
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(ID, this.id);
        if (this.network != null) tag.putUUID(NETWORK, this.network);
        tag.putString(KIND, this.kind);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
        this.network = tag.hasUUID(NETWORK) ? tag.getUUID(NETWORK) : null;
        this.kind = tag.getString(KIND);
        if (!tag.contains(STATUS)) return;
        this.status = Status.values()[Math.clamp(tag.getInt(STATUS), 0, Status.values().length - 1)];
        this.size = tag.getInt(SIZE);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = this.saveCustomOnly(registries);
        tag.putInt(STATUS, this.status.ordinal());
        tag.putInt(SIZE, this.size);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

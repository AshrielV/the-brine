package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Sends all blazes that come in on to the prism that it is linked to. There they are not faster than a single one, but as strong as all of them. It is a network of its own, which has the same id. */
public class CombineratorEntity extends BlockEntity implements Member, Port {
    private static final String ID = "Id", STATUS = "Status", INSIDE = "Inside", COLOR = "Color";
    private static final int PACE = 5;

    private UUID id = UUID.randomUUID();
    private HoodEntity.Status status = HoodEntity.Status.UNLINKED;
    /** How many blazes it makes into one, and their color. */
    private int inside, color = Soul.FLAME;
    // Only on servers.
    private final Outlet outlet = new Outlet();
    /** When each pylon with a signal has been heard of for the last time. */
    private final Map<Pylon, Long> feeders = new HashMap<>();

    public CombineratorEntity(BlockPos pos, BlockState state) {
        super(Content.COMBINERATOR_ENTITY.get(), pos, state);
    }

    @Override
    public UUID id() {
        return this.id;
    }

    @Override
    public UUID network() {
        return this.id;
    }

    public HoodEntity.Status status() {
        return this.status;
    }

    /** How many blazes it makes into one at the moment. On both sides. */
    public int inside() {
        return this.inside;
    }

    /** On both sides. */
    public int color() {
        return this.color;
    }

    /** As soon as one of them burns something, only those that do count. */
    private int strength() {
        int burning = (int) this.feeders.keySet().stream().filter(Pylon::hasFire).count();
        return Math.min(burning > 0 ? burning : this.feeders.size(), Config.COMBINERATOR.get());
    }

    /** From then on hoods may be linked to it. */
    void settle(ServerLevel level) {
        HoodNetworks.of(level).host(this.id);
    }

    void leave(ServerLevel level) {
        HoodNetworks.of(level).leave(this.id, this.id);
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        if ((now + this.worldPosition.hashCode()) % PACE != 0) return;
        this.settle(level);
        this.feeders.values().removeIf(last -> now > last + PACE || now < last);
        Port goal = this.goal(level);
        HoodNetworks.Network network = this.agreement(level);
        HoodEntity.Status status = this.outlet.isEmpty() ? HoodEntity.Status.NO_OUTPUT : network == null || network.prism() == null ? HoodEntity.Status.UNLINKED : goal == null ? HoodEntity.Status.UNREACHABLE : goal.isOpen(level, 1) ? HoodEntity.Status.LINKED : HoodEntity.Status.BEYOND;
        int inside = status.isGood() ? this.strength() : 0, color = this.feeders.keySet().stream().filter(one -> one.soul() != null).findFirst().map(one -> one.soul().flame()).orElse(this.color);
        if (status != this.status || inside != this.inside || color != this.color) {
            this.status = status;
            this.inside = inside;
            this.color = color;
            level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeCombinerator.LIT) != inside > 0) level.setBlock(this.worldPosition, state.setValue(BlazeCombinerator.LIT, inside > 0), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Where its own pipe leads, if that is where it should. */
    @Nullable
    private Port goal(ServerLevel level) {
        Direction top = BlazeCombinerator.top(this.getBlockState());
        this.outlet.look(level, new Pipes.Step(this.worldPosition.relative(top), top));
        HoodNetworks.Network network = this.agreement(level);
        return network == null ? null : this.outlet.find(level, network.prism());
    }

    // For the blazes

    @Override
    public boolean isOpen(ServerLevel level, int depth) {
        Port goal = depth < DEPTH ? this.goal(level) : null;
        return goal != null && goal.isOpen(level, depth + 1);
    }

    @Override
    public boolean wants(ServerLevel level, int depth) {
        Port goal = depth < DEPTH ? this.goal(level) : null;
        return goal != null && goal.wants(level, depth + 1);
    }

    @Override
    public void support(ServerLevel level, Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined, int depth) {
        if (signal > 0) this.feeders.put(pylon, level.getGameTime());
        Port goal = depth < DEPTH ? this.goal(level) : null;
        if (goal != null) goal.support(level, pylon, value, signal, active, fueled, true, depth + 1);
    }

    /** For goggles, on clients. The first one is the title. */
    public List<Component> lines() {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable("block.the_brine.blaze_combinerator").withStyle(ChatFormatting.WHITE)));
        String key = switch (this.status) {
            // The same as for a hood.
            case NO_OUTPUT, LINKED -> "the_brine.hood.";
            default -> "the_brine.combinerator.";
        };
        lines.add(Component.translatable(key + this.status.name().toLowerCase(Locale.ROOT) + (this.status == HoodEntity.Status.UNLINKED && !Tethers.isLoaded() ? ".no_sable" : "")).withStyle(this.status.isGood() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (this.status.isGood()) lines.add(Component.translatable(this.inside == 0 ? "the_brine.combinerator.idle" : this.inside == 1 ? "the_brine.combinerator.single" : "the_brine.combinerator.inside", this.inside).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(ID, this.id);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
        if (!tag.contains(STATUS)) return;
        this.status = HoodEntity.Status.values()[Math.clamp(tag.getInt(STATUS), 0, HoodEntity.Status.values().length - 1)];
        this.inside = tag.getInt(INSIDE);
        boolean news = this.color != tag.getInt(COLOR);
        this.color = tag.getInt(COLOR);
        // What glows in there is a part of the block itself.
        if (news && this.level != null && this.level.isClientSide) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = this.saveCustomOnly(registries);
        tag.putInt(STATUS, this.status.ordinal());
        tag.putInt(INSIDE, this.inside);
        tag.putInt(COLOR, this.color);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

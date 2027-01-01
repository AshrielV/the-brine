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
import java.util.Set;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.prism.PrismEntity;

/** Sends all blazes that come in on to the prism that it is linked to. There they are not faster than a single one, but as strong as all of them. It is a network of its own, which has the same id. */
public class CombineratorEntity extends BlockEntity implements Member, Port {
    private static final String ID = "Id", STATUS = "Status", INSIDE = "Inside", COLOR = "Color", KIND = "Kind";
    /** Ticks between two looks at its pipes, and how long a kind of blaze has it to itself after the last one of them. */
    private static final int PACE = 5, MEMORY = 10;
    /** How strong the explosion is if two of them get into the same pipes. That is enough for the pipes around it. */
    private static final float BLAST = 3;

    private UUID id = UUID.randomUUID();
    private HoodEntity.Status status = HoodEntity.Status.UNLINKED;
    /** How many blazes it makes into one, and their color. */
    /** Whether a coiled pipe begins at its output. That one only leads to others like it, and an ordinary one only to prisms. */
    private boolean coiled;
    private int inside, color = Soul.FLAME;
    /** The only kind of blaze that gets into it at the moment, see {@link HoodEntity#kind}, or empty for any. */
    private String kind = "";
    // Only on servers.
    private final Outlet outlet = new Outlet();
    /** When each pylon with a signal has been heard of for the last time. */
    private final Map<Pylon, Long> feeders = new HashMap<>();
    /** When somebody of its kind has been there for the last time. */
    private long heard;
    /** The pipes that it has had to itself. */
    private Set<BlockPos> coil = Set.of();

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
        if (!this.kind.isEmpty() && this.isForgotten(now)) this.setKind("");
        Port goal = this.goal(level);
        HoodNetworks.Network network = this.agreement(level);
        HoodEntity.Status status = this.outlet.isEmpty() ? HoodEntity.Status.NO_OUTPUT : goal == null && this.coiled ? HoodEntity.Status.NO_OUTPUT : goal == null && (network == null || network.prism() == null) ? HoodEntity.Status.UNLINKED : goal == null ? HoodEntity.Status.UNREACHABLE : this.leads(level, goal, 0) ? HoodEntity.Status.LINKED : HoodEntity.Status.BEYOND;
        int inside = status.isGood() ? this.strength() : 0, color = this.feeders.keySet().stream().filter(one -> one.soul() != null).findFirst().map(one -> one.soul().flame()).orElse(this.color);
        if (status != this.status || inside != this.inside || color != this.color) {
            this.status = status;
            this.inside = inside;
            this.color = color;
            level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeCombinerator.LIT) != inside > 0) level.setBlock(this.worldPosition, state.setValue(BlazeCombinerator.LIT, inside > 0), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        this.clash(level);
    }

    private boolean isForgotten(long now) {
        return now > this.heard + MEMORY || now < this.heard;
    }

    private void setKind(String kind) {
        this.kind = kind;
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The only kind of blaze that gets into it at the moment, or empty for any. On both sides. */
    public String kind() {
        return this.kind;
    }

    /** Whether a blaze of this kind would be let in. */
    public boolean accepts(String kind) {
        return this.kind.isEmpty() || this.kind.equals(kind) || this.level != null && !this.level.isClientSide && this.isForgotten(this.level.getGameTime());
    }

    /** Two of them in the same coiled pipes are too much for these, as soon as there is a blaze in one of them. Ordinary ones can share, since each blaze in there knows its own prism. */
    private void clash(ServerLevel level) {
        if (!this.coiled) {
            this.coil = Set.of();
            return;
        }
        Pipes.Reach reach = this.outlet.reach();
        for (Map.Entry<BlockPos, BlockPos> entry : reach.outputs().entrySet()) {
            if (entry.getKey().equals(this.worldPosition)) continue;
            if (this.inside > 0 || level.getBlockEntity(entry.getKey()) instanceof CombineratorEntity other && other.inside > 0) this.burst(level, reach, entry.getValue());
            return;
        }
        this.coil = Set.copyOf(reach.pipes().keySet());
    }

    /** @param last the pipe at the other one */
    private void burst(ServerLevel level, Pipes.Reach reach, BlockPos last) {
        List<BlockPos> way = new ArrayList<>();
        for (BlockPos pos = last; pos != null; pos = reach.pipes().get(pos)) way.addFirst(pos);
        // Wherever they have met, or somewhere in between if nobody knows.
        BlockPos place = this.coil.isEmpty() ? way.get(way.size() / 2) : way.stream().filter(pos -> !this.coil.contains(pos)).findFirst().orElse(way.get(way.size() / 2));
        Vec3 at = SubLevels.outside(level, place, Vec3.atCenterOf(place));
        level.destroyBlock(place, true);
        level.sendParticles(Glint.flame(Metal.BRASS, 1), at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.2);
        level.explode(null, at.x, at.y, at.z, BLAST, Level.ExplosionInteraction.BLOCK);
    }

    /** Where its own pipe leads: an ordinary one to the prism that it is linked to, and a coiled one to any other combinerator. The last one of them is the only one that needs a link. */
    @Nullable
    private Port goal(ServerLevel level) {
        Direction top = BlazeCombinerator.top(this.getBlockState());
        this.coiled = level.getBlockState(this.worldPosition.relative(top)).is(Content.COILED_PIPE);
        this.outlet.look(level, new Pipes.Step(this.worldPosition.relative(top), top), this.coiled ? Content.COILED_PIPE.get() : Content.CAGED_PIPE.get());
        if (!this.coiled) {
            HoodNetworks.Network network = this.agreement(level);
            return network == null ? null : this.outlet.find(level, network.prism());
        }
        for (BlockPos end : this.outlet.reach().ends()) if (!end.equals(this.worldPosition) && level.isLoaded(end) && level.getBlockEntity(end) instanceof CombineratorEntity next) return next;
        return null;
    }

    /** Whether there is a way from there to a prism, for the kind of blaze that it has. */
    private boolean leads(ServerLevel level, Port goal, int depth) {
        return (!(goal instanceof CombineratorEntity next) || this.kind.isEmpty() || next.accepts(this.kind)) && goal.isOpen(level, depth + 1);
    }

    /** What all pylons that lead to the same prism agree on. The last combinerator on the way knows it. */
    @Nullable
    public CombineratorEntity council(ServerLevel level, int depth) {
        Port goal = depth < DEPTH ? this.goal(level) : null;
        CombineratorEntity next = goal instanceof CombineratorEntity one ? one : goal instanceof PrismEntity prism ? prism.sink() : null;
        return next == null ? this : next.council(level, depth + 1);
    }

    // For the blazes

    @Override
    public boolean isOpen(ServerLevel level, int depth) {
        Port goal = depth < DEPTH ? this.goal(level) : null;
        return goal != null && this.leads(level, goal, depth);
    }

    @Override
    public boolean wants(ServerLevel level, int depth) {
        Port goal = depth < DEPTH ? this.goal(level) : null;
        return goal != null && this.leads(level, goal, depth) && goal.wants(level, depth + 1);
    }

    @Override
    public void support(ServerLevel level, Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined, int depth) {
        if (pylon.soul() == null) return;
        String kind = HoodEntity.kind(pylon.soul());
        if (!this.accepts(kind)) return;
        this.heard = level.getGameTime();
        if (!this.kind.equals(kind)) this.setKind(kind);
        if (this.agreement(level) instanceof HoodNetworks.Network network) network.setKind(kind);
        // Each of them only counts once, no matter how often it gets here.
        if (signal > 0) this.feeders.put(pylon, this.heard);
        Port goal = depth < DEPTH ? this.goal(level) : null;
        if (goal != null) goal.support(level, pylon, value, signal, active, fueled, true, depth + 1);
    }

    /** For goggles, on clients. The first one is the title. */
    public List<Component> lines() {
        List<Component> lines = new ArrayList<>(List.of(Component.translatable("block.the_brine.blaze_combinerator").withStyle(ChatFormatting.WHITE)));
        String key = switch (this.status) {
            // The same as for a hood.
            case LINKED -> "the_brine.hood.";
            default -> "the_brine.combinerator.";
        };
        lines.add(Component.translatable(key + this.status.name().toLowerCase(Locale.ROOT) + (this.status == HoodEntity.Status.UNLINKED && !Tethers.isLoaded() ? ".no_sable" : "")).withStyle(this.status.isGood() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (this.status.isGood()) lines.add(Component.translatable(this.inside == 0 ? "the_brine.combinerator.idle" : this.inside == 1 ? "the_brine.combinerator.single" : "the_brine.combinerator.inside", this.inside).withStyle(ChatFormatting.GRAY));
        int wasted = 0;
        for (Direction side : Direction.values()) {
            if (this.level == null || !BlazeCombinerator.isInput(this.getBlockState(), side)) continue;
            PrismEntity prism = PrismEntity.at(this.level, this.worldPosition.relative(side));
            if (prism != null && prism.sink() == this) wasted += Math.max(prism.guest().crowd() - 1, 0);
        }
        if (wasted > 0) lines.add(Component.translatable(wasted == 1 ? "the_brine.combinerator.wasted.one" : "the_brine.combinerator.wasted", wasted).withStyle(ChatFormatting.GOLD));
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
        this.kind = tag.getString(KIND);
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
        tag.putString(KIND, this.kind);
        tag.putInt(COLOR, this.color);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

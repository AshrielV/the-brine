package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.Prism;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.metal.Bulwark;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import io.github.ashrielv.thebrine.hood.Port;
import io.github.ashrielv.thebrine.hood.BlazeCombinerator;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import io.github.ashrielv.thebrine.hood.Cased;

/** The chamber of a prism. It only holds what the blaze puts in there, and what that is comes out of the ports on its sides. */
public class PrismEntity extends BlockEntity implements Clearable, Tunable.Holder, Prism, Port, Cased {
    private static final String TANK = "Tank", ITEMS = "Items", POOLS = "Pools", ID = "Id", GUEST = "Guest", CASING = "Casing", HELD_BACK = "HeldBack";
    public static final int BUCKET = 1000, CAPACITY = 27 * BUCKET;
    /** Ticks between two messages about how much there is in it, and between two looks at whether the pylon is still there. */
    private static final int NEWS = 4, LOOK = 10;

    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            PrismEntity.this.tell();
        }
    };
    private final PrismStore store = new PrismStore(this);
    private final PrismPools pools = new PrismPools(this);
    private final IFluidHandler ports = new Ports(this.tank, this.pools);
    /** Which one it is, for the networks of hoods. */
    private UUID id = UUID.randomUUID();
    /** Whoever comes through a pipe instead of a pylon. */
    private final Guest guest = new Guest(this);
    /** What somebody has cased it in, or null for only glass and steel. The other half looks here as well. */
    @Nullable
    private Block casing;
    /** Another mod wants an iron one to wait without building up any pressure. */
    private boolean heldBack;
    private boolean news;
    /** What comparators have heard last, or less than nothing if they have not heard anything yet. */
    private int reading = -1;
    // Only on clients: how high it looks as if it was filled, from 0 to 1, and with what.
    private float height, heightO;
    private FluidStack shown = FluidStack.EMPTY;

    /** All that are loaded. */
    private static final Map<Level, Map<UUID, PrismEntity>> ALL = new WeakHashMap<>();

    public PrismEntity(BlockPos pos, BlockState state) {
        super(Content.PRISM_ENTITY.get(), pos, state);
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.PRISM_ENTITY.get(), (entity, side) -> side == null || entity.isPort(side) ? entity.ports : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Content.PRISM_ENTITY.get(), (entity, side) -> side == null || entity.isPort(side) ? entity.store : null);
    }

    /** The one that this half of a prism belongs to, or null if there is none. */
    @Nullable
    public static PrismEntity at(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BlazePrism)) return null;
        return level.getBlockEntity(state.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER ? pos : BlazePrism.other(pos, state)) instanceof PrismEntity prism ? prism : null;
    }

    @Override
    public UUID id() {
        return this.id;
    }

    @Override
    public boolean isOpen(ServerLevel level, int depth) {
        CombineratorEntity sink = this.sink();
        return sink == null || depth < DEPTH && sink.isOpen(level, depth + 1);
    }

    @Override
    public boolean wants(ServerLevel level, int depth) {
        CombineratorEntity sink = this.sink();
        return sink != null ? depth < DEPTH && sink.wants(level, depth + 1) : !this.guest.isThere() || this.guest.isReady();
    }

    @Override
    public void support(ServerLevel level, Pylon pylon, int value, int signal, boolean active, boolean fueled, boolean combined, int depth) {
        this.guest.support(pylon, value, signal, active, fueled, combined);
    }

    /** The combinerator that it points into, or null. Then that gets all of its power, and nothing else happens in front of it. */
    @Nullable
    public CombineratorEntity sink() {
        if (this.level == null || !(this.getBlockState().getBlock() instanceof BlazePrism)) return null;
        Direction way = this.getBlockState().getValue(BlazePrism.FACING);
        BlockPos pos = this.worldPosition.relative(way, 2);
        return this.level.isLoaded(pos) && this.level.getBlockEntity(pos) instanceof CombineratorEntity combinerator && BlazeCombinerator.isInput(combinerator.getBlockState(), way) ? combinerator : null;
    }

    /** Somebody who makes a copy of a prism gets another one. */
    private void register(ServerLevel level) {
        Map<UUID, PrismEntity> all = ALL.computeIfAbsent(level, one -> new HashMap<>());
        PrismEntity other = all.get(this.id);
        if (other == this) return;
        if (other != null && !other.isRemoved() && level.isLoaded(other.worldPosition) && level.getBlockEntity(other.worldPosition) == other) {
            this.id = UUID.randomUUID();
            this.setChanged();
        }
        all.values().removeIf(PrismEntity::isRemoved);
        all.put(this.id, this);
    }

    public Guest guest() {
        return this.guest;
    }

    @Override
    @Nullable
    public Block casing() {
        return this.casing;
    }

    public void setCasing(@Nullable Block casing) {
        this.casing = casing;
        this.tell();
    }

    /** What redstone does at the prism itself. All that comes into its pylon is there. */
    @Override
    public List<Tunable> tunables() {
        Pylon pylon = this.pylon();
        if (pylon == null || !(pylon.power() instanceof PrismPower power)) return List.of();
        if (power instanceof Bulwark) return List.of(new Dial(TheBrine.id("prism_shield"), 0, Tunable.STRONGEST, () -> Tunable.STRONGEST, null, power.input(), power::signal, " m"));
        return List.of(Dial.signal("prism_signal", power.input()));
    }

    // For other mods

    @Nullable
    private PrismPower power() {
        return this.pylon() instanceof Pylon pylon && pylon.power() instanceof PrismPower power ? power : null;
    }

    @Override
    public boolean fire(int strength, Direction... sides) {
        PrismPower power = this.power();
        if (power != null) power.fire(strength, sides);
        return power != null;
    }

    @Override
    public void release() {
        PrismPower power = this.power();
        if (power != null) power.release();
    }

    @Override
    public int strength() {
        PrismPower power = this.power();
        return power == null ? 0 : power.signal();
    }

    @Override
    public int magnitude() {
        return this.pylon() instanceof Pylon pylon ? pylon.magnitude() : 1;
    }

    @Override
    public Set<Direction> sides() {
        PrismPower power = this.power();
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        if (power != null) for (Direction side : Direction.values()) if (power.isSignaledFrom(side)) sides.add(side);
        return sides;
    }

    @Override
    public boolean isReady() {
        PrismPower power = this.power();
        return power != null && power.pylon().ascent().isThere() && power.canFire();
    }

    @Override
    public boolean isFullyCharged() {
        return this.isReady() && this.power() instanceof PrismPower power && power.isCharged(false);
    }

    @Override
    public int reloading() {
        PrismPower power = this.power();
        return power == null ? 0 : power.left();
    }

    @Override
    public boolean isHeldBack() {
        return this.heldBack;
    }

    @Override
    public void setHeldBack(boolean heldBack) {
        this.heldBack = heldBack;
        this.setChanged();
    }

    @Override
    public FluidStack fetched() {
        return this.tank.getFluid().copy();
    }

    @Override
    public int fetchedCapacity() {
        return CAPACITY;
    }

    public Mount mount() {
        return BlazePrism.mount(this.getBlockState());
    }

    /** Whether something can go in and out there. */
    public boolean isPort(Direction side) {
        Vec3 way = this.mount().way(new Vec3(1, 0, 0));
        return side.getAxis() == Direction.getNearest(way.x, way.y, way.z).getAxis();
    }

    /** For the blaze. Everybody else only gets something out of it. */
    public FluidTank tank() {
        return this.tank;
    }

    /** The items that somebody has put in there for the blaze. */
    public PrismStore store() {
        return this.store;
    }

    /** The same for fluids that it wants to have, unlike those in the tank, which it has brought there for others. */
    public PrismPools pools() {
        return this.pools;
    }

    /** What is in there has changed. */
    void tell() {
        this.setChanged();
        this.news = true;
    }

    /** The pylon that it is on, or whoever comes through a pipe, or null if there is neither. */
    @Nullable
    public Pylon pylon() {
        Pylon below = this.below();
        return below != null ? below : this.level != null && this.guest.isThere() ? this.guest.pylon() : null;
    }

    @Nullable
    private Pylon below() {
        if (this.level == null) return null;
        BlockPos pos = this.worldPosition.relative(this.getBlockState().getValue(BlazePrism.FACING), -1);
        Pylon pylon = Pylon.at(this.level, pos);
        return pylon != null && this.worldPosition.equals(BlazePrism.on(this.level, pos, this.level.getBlockState(pos))) ? pylon : null;
    }

    void tick(Level level) {
        if (level instanceof ServerLevel server) {
            long now = level.getGameTime();
            this.register(server);
            this.guest.tick();
            if (this.news && now % NEWS == 0) {
                this.news = false;
                level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            }
            // Comparators take that long themselves.
            if (now % 2 == 0) this.measure(server);
            // The pylon says so itself, unless it is gone.
            if (now % LOOK == 0 && this.pylon() == null) BlazePrism.light(server, this.worldPosition, false);
            return;
        }
        this.guest.tick();
        this.heightO = this.height;
        if (!this.tank.isEmpty()) this.shown = this.tank.getFluid().copy();
        float full = this.tank.getFluidAmount() / (float) CAPACITY;
        this.height += Mth.clamp(full - this.height, -0.05F, 0.05F) * 0.5F;
        if (Math.abs(full - this.height) < 0.002F) this.height = full;
        if (this.height == 0) this.shown = FluidStack.EMPTY;
    }

    private void measure(ServerLevel level) {
        Pylon pylon = this.pylon();
        int reading = pylon != null && pylon.power() instanceof PrismPower power ? power.reading() : 0;
        if (reading == this.reading) return;
        this.reading = reading;
        BlockState state = this.getBlockState();
        for (BlockPos pos : List.of(this.worldPosition, BlazePrism.other(this.worldPosition, state))) level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** For comparators, from 0 to 15. */
    int reading() {
        return Math.max(this.reading, 0);
    }

    /** On clients: how full it looks. */
    public float height(float partialTick) {
        return Mth.lerp(partialTick, this.heightO, this.height);
    }

    public FluidStack shown() {
        return this.shown;
    }

    /** Whoever moves it has a copy already, see {@link io.github.ashrielv.thebrine.compat.create.WorkingPylon#clearContent}. */
    @Override
    public void clearContent() {
        this.tank.setFluid(FluidStack.EMPTY);
        this.store.clear();
        this.pools.clear();
        this.guest.forgetLoads();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TANK, this.tank.writeToNBT(registries, new CompoundTag()));
        tag.put(ITEMS, this.store.save(registries));
        tag.put(POOLS, this.pools.save(registries));
        tag.putUUID(ID, this.id);
        if (this.guest.isThere()) tag.put(GUEST, this.guest.save(registries, false));
        if (this.heldBack) tag.putBoolean(HELD_BACK, true);
        if (this.casing != null) tag.putString(CASING, BuiltInRegistries.BLOCK.getKey(this.casing).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag.getCompound(TANK));
        this.store.load(tag.getList(ITEMS, Tag.TAG_COMPOUND), registries);
        this.pools.load(tag.getList(POOLS, Tag.TAG_COMPOUND), registries);
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
        this.guest.load(tag.getCompound(GUEST), registries);
        this.heldBack = tag.getBoolean(HELD_BACK);
        Block before = this.casing;
        this.casing = tag.contains(CASING) ? BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(tag.getString(CASING))).orElse(null) : null;
        if (before != this.casing && this.level != null && this.level.isClientSide) {
            // Both halves look different now.
            for (BlockPos pos : List.of(this.worldPosition, BlazePrism.other(this.worldPosition, this.getBlockState()))) this.level.sendBlockUpdated(pos, this.level.getBlockState(pos), this.level.getBlockState(pos), Block.UPDATE_IMMEDIATE);
        }
        if (this.level != null || this.tank.isEmpty()) return;
        // Whoever sees it for the first time does not see it fill up, and there may never be any ticks.
        this.shown = this.tank.getFluid().copy();
        this.height = this.heightO = this.tank.getFluidAmount() / (float) CAPACITY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = this.saveCustomOnly(registries);
        if (this.guest.isThere()) tag.put(GUEST, this.guest.save(registries, true));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What is in the tank only comes out, and what is in the pools only goes in. */
    private record Ports(FluidTank tank, PrismPools pools) implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1 + this.pools.all().size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? this.tank.getFluid() : tank <= this.pools.all().size() ? this.pools.all().get(tank - 1) : FluidStack.EMPTY;
        }

        /** There is as much room as the blaze says, which depends on the fluid. */
        @Override
        public int getTankCapacity(int tank) {
            if (tank == 0) return this.tank.getCapacity();
            FluidStack pool = this.getFluidInTank(tank);
            return pool.getAmount() + this.pools.fill(pool.copyWithAmount(Integer.MAX_VALUE / 2), true);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return this.pools.fill(stack, true) > 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return this.pools.fill(resource, action.simulate());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return this.tank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return this.tank.drain(maxDrain, action);
        }
    }
}

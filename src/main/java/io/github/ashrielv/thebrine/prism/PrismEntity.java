package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The chamber of a prism. It only holds what the blaze puts in there, and what that is comes out of the ports on its sides. */
public class PrismEntity extends BlockEntity implements Clearable {
    private static final String TANK = "Tank", ITEMS = "Items", POOLS = "Pools";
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
    private boolean news;
    /** What comparators have heard last, or less than nothing if they have not heard anything yet. */
    private int reading = -1;
    // Only on clients: how high it looks as if it was filled, from 0 to 1, and with what.
    private float height, heightO;
    private FluidStack shown = FluidStack.EMPTY;

    public PrismEntity(BlockPos pos, BlockState state) {
        super(Content.PRISM_ENTITY.get(), pos, state);
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.PRISM_ENTITY.get(), (entity, side) -> side == null || entity.isPort(side) ? entity.ports : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Content.PRISM_ENTITY.get(), (entity, side) -> side == null || entity.isPort(side) ? entity.store : null);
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

    /** The pylon that it is on, or null if it is on none. */
    @Nullable
    public Pylon pylon() {
        if (this.level == null) return null;
        BlockPos pos = this.worldPosition.relative(this.getBlockState().getValue(BlazePrism.FACING), -1);
        Pylon pylon = Pylon.at(this.level, pos);
        return pylon != null && this.worldPosition.equals(BlazePrism.on(this.level, pos, this.level.getBlockState(pos))) ? pylon : null;
    }

    void tick(Level level) {
        if (level instanceof ServerLevel server) {
            long now = level.getGameTime();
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
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TANK, this.tank.writeToNBT(registries, new CompoundTag()));
        tag.put(ITEMS, this.store.save(registries));
        tag.put(POOLS, this.pools.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag.getCompound(TANK));
        this.store.load(tag.getList(ITEMS, Tag.TAG_COMPOUND), registries);
        this.pools.load(tag.getList(POOLS, Tag.TAG_COMPOUND), registries);
        if (this.level != null || this.tank.isEmpty()) return;
        // Whoever sees it for the first time does not see it fill up, and there may never be any ticks.
        this.shown = this.tank.getFluid().copy();
        this.height = this.heightO = this.tank.getFluidAmount() / (float) CAPACITY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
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

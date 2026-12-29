package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** An electrum blaze in a pylon is a battery. If it is fueled, it also makes energy, and sends its rods out to other blocks to feed them through lightning. That does not hurt anybody. */
public final class Dynamo extends LinkedBlaze implements IEnergyStorage {
    private static final String ENERGY = "Energy";
    public static final int REACH = 15, MOST = 16;
    public static final int CAPACITY = 54_000_000, MAKES = 360, FEEDS = 10_000;
    /** How often it looks which of them are there, in ticks. */
    private static final int LOOK = 20;
    /** How long a rod needs for its way. */
    private static final float FLIGHT = 14;

    /** One of the blocks that it feeds, and through which side. */
    private record Cell(BlockPos place, @Nullable Direction side) {
    }

    private int energy;
    private List<Cell> cells = List.of();
    private int turn;
    private boolean stale = true;
    /** Seen from the pylon. */
    private List<BlockPos> tied = List.of();
    // Only on clients. Those that it had before are still known while their rods come home.
    private final List<Tie> ties = new ArrayList<>();

    /** A rod and where it goes. */
    public static final class Tie {
        private final BlockPos place;
        private final Direction face;
        private final Fade out = new Fade(1 / FLIGHT, 0);
        private boolean holds;

        private Tie(BlockPos place, Direction face) {
            this.place = place;
            this.face = face;
        }

        /** The block that it sticks in, seen from the pylon. */
        public BlockPos place() {
            return this.place;
        }

        /** The side that it sticks in. */
        public Direction face() {
            return this.face;
        }

        /** How far out it is, from 0 to 1. */
        public float out(float partialTick) {
            return this.out.get(partialTick);
        }
    }

    public Dynamo(Pylon pylon) {
        super(pylon);
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Content.PYLON_ENTITY.get(), (entity, side) -> entity instanceof Pylon.Holder holder && holder.pylon().job() instanceof Dynamo dynamo ? dynamo : null);
    }

    /** Whether energy can go in there. */
    public static boolean isCell(Level level, BlockPos pos) {
        return level.isLoaded(pos) && !level.getBlockState(pos).isAir() && cell(level, pos, BlockPos.ZERO) != null;
    }

    @Nullable
    private static Cell cell(Level level, BlockPos pos, BlockPos place) {
        for (int i = -1; i < 6; i++) {
            Direction side = i < 0 ? null : Direction.from3DDataValue(i);
            IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
            if (storage != null && storage.canReceive()) return new Cell(place, side);
        }
        return null;
    }

    @Override
    protected int most() {
        return MOST;
    }

    @Override
    protected int reach() {
        return REACH;
    }

    @Override
    public void setLinks(List<BlockPos> links) {
        super.setLinks(links);
        this.stale = true;
    }

    // The battery

    @Override
    public int receiveEnergy(int most, boolean simulate) {
        int taken = Math.clamp(most, 0, CAPACITY - this.energy);
        if (!simulate && taken > 0) this.set(this.energy + taken);
        return taken;
    }

    @Override
    public int extractEnergy(int most, boolean simulate) {
        int given = Math.clamp(most, 0, this.energy);
        if (!simulate && given > 0) this.set(this.energy - given);
        return given;
    }

    @Override
    public int getEnergyStored() {
        return this.energy;
    }

    @Override
    public int getMaxEnergyStored() {
        return CAPACITY;
    }

    @Override
    public boolean canExtract() {
        return true;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    private void set(int energy) {
        this.energy = energy;
        this.pylon().setChanged();
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (!fueled) {
            this.tie(level, List.of());
            return false;
        }
        this.receiveEnergy(MAKES, false);
        if (this.stale || (level.getGameTime() + this.pos().hashCode()) % LOOK == 0) {
            this.stale = false;
            List<Cell> cells = new ArrayList<>();
            for (BlockPos place : this.links()) {
                BlockPos pos = this.pos().offset(place);
                Cell cell = level.isLoaded(pos) ? cell(level, pos, place) : null;
                if (cell != null) cells.add(cell);
            }
            this.tie(level, cells);
        }
        this.feed(level);
        if (!this.cells.isEmpty() && this.energy > 0 && level.random.nextInt(90) == 0) play(level, this.outside(level, this.place(new Vec3(0.5, 1, 0.5))), Content.ELECTRUM_CRACKLE.get(), 0.35F, 0.9F + level.random.nextFloat() * 0.2F);
        return !this.cells.isEmpty();
    }

    /** The same for each of them. What one has no room for is for the others. */
    private void feed(ServerLevel level) {
        int left = Math.min(FEEDS, this.energy), before = left;
        List<IEnergyStorage> hungry = new ArrayList<>();
        for (Cell cell : this.cells) {
            BlockPos pos = this.pos().offset(cell.place);
            IEnergyStorage storage = level.isLoaded(pos) ? level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, cell.side) : null;
            if (storage != null) hungry.add(storage);
        }
        // Whoever comes first gets what cannot be split.
        if (!hungry.isEmpty()) java.util.Collections.rotate(hungry, this.turn++ % hungry.size());
        while (left > 0 && !hungry.isEmpty()) {
            int share = Math.max(left / hungry.size(), 1), taken = 0;
            List<IEnergyStorage> more = new ArrayList<>();
            for (IEnergyStorage storage : hungry) {
                int offer = Math.min(share, left - taken), took = offer <= 0 ? 0 : Math.clamp(storage.receiveEnergy(offer, false), 0, offer);
                taken += took;
                if (offer > 0 && took == offer) more.add(storage);
            }
            left -= taken;
            if (taken == 0) break;
            hungry = more;
        }
        if (left < before) this.set(this.energy - (before - left));
    }

    private void tie(ServerLevel level, List<Cell> cells) {
        this.cells = cells;
        List<BlockPos> tied = cells.stream().map(Cell::place).toList();
        if (tied.equals(this.tied)) return;
        Vec3 heart = this.outside(level, this.place(new Vec3(0.5, 1, 0.5)));
        for (BlockPos place : tied) if (!this.tied.contains(place)) {
            play(level, heart, Content.ELECTRUM_SHOOT.get(), 0.8F, 0.95F + level.random.nextFloat() * 0.1F);
            play(level, this.outside(level, Vec3.atCenterOf(place)), Content.ELECTRUM_LODGE.get(), 0.7F, 1);
        }
        if (tied.size() < this.tied.size()) play(level, heart, Content.ELECTRUM_RETURN.get(), 0.7F, 1);
        this.tied = tied;
        this.spread();
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.tie(level, List.of());
        this.stale = true;
        return false;
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        tag.putInt(ENERGY, this.energy);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.energy = Math.clamp(tag.getInt(ENERGY), 0, CAPACITY);
        this.stale = true;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeCollection(this.tied, (to, place) -> to.writeBlockPos(place));
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        List<BlockPos> tied = buffer.readCollection(ArrayList::new, from -> from.readBlockPos());
        for (Tie tie : this.ties) tie.holds = tied.remove(tie.place);
        Level level = this.pylonLevel();
        for (BlockPos place : tied) {
            Tie tie = new Tie(place, level == null ? Direction.UP : this.face(level, place));
            tie.holds = true;
            this.ties.add(tie);
        }
    }

    /** The top if there is some room above it, or else whatever side looks towards the pylon the most. */
    private Direction face(Level level, BlockPos place) {
        Direction best = Direction.UP;
        double most = Double.NEGATIVE_INFINITY;
        for (Direction side : Direction.values()) {
            BlockPos next = this.pos().offset(place).relative(side);
            if (!level.isLoaded(next) || level.getBlockState(next).isSolidRender(level, next)) continue;
            double worth = side == Direction.UP ? 100 : -Vec3.atLowerCornerOf(place).normalize().dot(Vec3.atLowerCornerOf(side.getNormal()));
            if (worth <= most) continue;
            most = worth;
            best = side;
        }
        return best;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        for (Tie tie : this.ties) tie.out.tick(tie.holds ? 1 : 0);
        this.ties.removeIf(tie -> !tie.holds && tie.out(0) <= 0 && tie.out(1) <= 0);
    }

    public List<Tie> ties() {
        return this.ties;
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-0.5, 0, -0.5, 1.5, 2, 1.5));
        for (Tie tie : this.ties) box = box.minmax(new AABB(tie.place).inflate(1));
        return this.ties.isEmpty() ? box : box.inflate(0, 2, 0);
    }
}

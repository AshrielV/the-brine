package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * An invar blaze in a pylon builds what is on a schematic, like a schematicannon: it lifts one block after the other out of the containers next to it, and puts them where
 * they belong on thin beams of light. If it is fueled, it watches over a place that it is a part of instead, and puts back whatever breaks there. This is what others
 * see and hear of that. What it knows about schematics is up to {@link io.github.ashrielv.thebrine.compat.create.InvarMason}, which is only there with Create.
 */
public abstract class Mason extends CagedBlaze {
    public static final int RODS = 4;
    /** Ticks until its rods have clanged together over a fluid, until the runes flare up, and until they are gone. */
    public static final int CLANG = 9, FLARE = 48, POURED = 62;
    /** Ticks until the rune on a block that is in the way flares up and breaks it. */
    public static final int DOOM = 60;
    /** Ticks until two of its rods have got to the cage of somebody else, and until they are back again. */
    public static final int REACH = 12, RELEASE = REACH + Pylon.FIT + 6, BACK = RELEASE + 12;
    /** For how long there is something to see of a block that has broken, and how many of them there are at once. */
    public static final int SPARK = 12, SPARKS = 96;
    /** Whatever is further away than this is in another space, like on a ship. */
    private static final double FAR = 512;

    /** What it has to say about its work. */
    public enum Status {
        IDLE, EMPTY, UNREADABLE, NOT_PLACED, TOO_FAR, NOT_LOADED, BUILDING, MISSING, POURING, NO_FLUID, DONE, TOO_LARGE, NOT_INSIDE, WATCHING, REPAIRING, LACKING
    }

    /** What flies on a beam from a container, or from the blaze itself, to where it belongs. */
    public static final class Flight {
        final int id;
        /** The rod that holds the beam. */
        public final int rod;
        public final BlockPos from, to;
        /** What it is, or air if there is only the beam. For everything else than blocks there is an item. */
        public final BlockState state;
        public final ItemStack stack;
        public final int length;
        private int ticks;

        private Flight(int id, int rod, BlockPos from, BlockPos to, BlockState state, ItemStack stack, int length, int ticks) {
            this.id = id;
            this.rod = rod;
            this.from = from;
            this.to = to;
            this.state = state;
            this.stack = stack;
            this.length = length;
            this.ticks = ticks;
        }

        /** Since it has begun. */
        public float ticks(float partialTick) {
            return Math.min(this.ticks + partialTick, this.length + 6);
        }

        public boolean hasLanded() {
            return this.ticks >= this.length;
        }
    }

    /** A sign on a block that has to go, or a red one where one is missing. */
    public static final class Rune {
        public final BlockPos pos;
        public final boolean doom;
        private int ticks;

        public Rune(BlockPos pos, boolean doom, int ticks) {
            this.pos = pos;
            this.doom = doom;
            this.ticks = ticks;
        }

        public float ticks(float partialTick) {
            return this.ticks + partialTick;
        }

        /** Always the same one for a place. */
        public int sign() {
            return Math.floorMod(this.pos.hashCode() * 31 + (this.pos.hashCode() >> 7), InvarRune.SIGNS);
        }
    }

    /** All that it watches over. Both sides have worlds of their own, but only servers need this. */
    private static final Map<Level, Set<Mason>> ALL = new ConcurrentHashMap<>();

    protected Status status = Status.IDLE;
    /** What it is out of, and how many places lack something. */
    protected ItemStack wanted = ItemStack.EMPTY;
    protected FluidStack thirst = FluidStack.EMPTY;
    protected int count;
    /** Whether it puts back what breaks. */
    private boolean guarding;
    private final List<Flight> flights = new ArrayList<>();
    private List<Rune> runes = new ArrayList<>();
    private int launched;
    /** Where the fluid comes from and where it goes, while {@link #ticks} counts. */
    @Nullable
    private BlockPos well;
    private List<BlockPos> pools = List.of();
    private int sign;
    /** The pylon that it holds shut. */
    @Nullable
    private BlockPos captive;
    private int grip;
    /** What has broken since the last news, and until then. */
    private List<BlockPos> losses = new ArrayList<>(), sparks = List.of();
    // Only on clients.
    private boolean heard;
    private final Fade guard = new Fade(0.05F, 0), busy = new Fade(0.1F, 0);
    private final Map<BlockPos, Integer> flashes = new ConcurrentHashMap<>();
    private AABB extent = new AABB(-1, 0, -1, 2, 3, 2);

    protected Mason(Pylon pylon) {
        super(pylon);
    }

    // Everybody in a world

    static void listen(IEventBus bus) {
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) ALL.remove(level);
        });
        // Sand and the like is gone from its place already when it begins to fall.
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof FallingBlockEntity falling)) return;
            if (regain(level, falling.getStartPos(), falling.getBlockState())) event.setCanceled(true);
        });
    }

    static Set<Mason> all(Level level) {
        Set<Mason> all = ALL.get(level);
        if (all == null) return Set.of();
        all.removeIf(one -> !one.isThere(level));
        return all;
    }

    private boolean isThere(Level level) {
        if (!this.guarding || this.pylonLevel() != level || !level.isLoaded(this.pos())) return false;
        Pylon pylon = Pylon.at(level, this.pos());
        return pylon != null && pylon.job() == this;
    }

    protected void setGuarding(boolean guarding) {
        if (guarding != this.guarding) this.spread();
        this.guarding = guarding;
        if (guarding && this.pylonLevel() instanceof ServerLevel level) ALL.computeIfAbsent(level, one -> ConcurrentHashMap.newKeySet()).add(this);
    }

    /** Something is about to break this block. Returns whether somebody has taken it away instead, and will put it back. */
    static boolean save(ServerLevel level, BlockPos pos, BlockState state) {
        for (Mason one : all(level)) if (one.absorb(level, pos, state)) return true;
        return false;
    }

    /** This one has gone from here already, but nobody has got it yet. Returns whether somebody keeps it, and will put it back. */
    static boolean regain(ServerLevel level, BlockPos pos, BlockState state) {
        for (Mason one : all(level)) if (one.recover(level, pos, state)) return true;
        return false;
    }

    /** A block has gone from here, no matter why. On a sub-level something has to take its place at once, or whatever hangs on it falls off. */
    public static void bridge(ServerLevel level, BlockPos pos) {
        if (!all(level).isEmpty() && SubLevels.isOn(level, pos) && claimant(level, pos) != null) level.setBlock(pos, Content.STAND_IN.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Whoever wants to fill this hole with something of its own, or null. */
    @Nullable
    static Mason claimant(ServerLevel level, BlockPos pos) {
        for (Mason one : all(level)) if (one.claims(level, pos)) return one;
        return null;
    }

    /** Takes this block away if it is one of those that it watches over, without a trace of it, and remembers to put it back. */
    protected abstract boolean absorb(ServerLevel level, BlockPos pos, BlockState state);

    /** The same for one that has just gone from this place, because it begins to fall or has lost its hold. */
    protected abstract boolean recover(ServerLevel level, BlockPos pos, BlockState state);

    /** Whether something belongs here that is not there. */
    protected abstract boolean claims(ServerLevel level, BlockPos pos);

    // The panel

    /** Whether this goes into its slot. */
    public abstract boolean isSchematic(ItemStack stack);

    public abstract ItemStack schematic();

    /** Only on servers. */
    public abstract void setSchematic(ItemStack stack);

    /** Somebody has pushed one of the buttons: how to replace blocks, or one of those that can be on or off. Only on servers. */
    public abstract void choose(int button);

    /** Whether this button is pushed. */
    public abstract boolean isChosen(int button);

    public void open(ServerPlayer player) {
        BlockPos pos = this.pos();
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new MasonMenu(id, inventory, pos, this), Component.translatable("the_brine.pylon.invar")), buffer -> buffer.writeBlockPos(pos));
    }

    public Status status() {
        return this.status;
    }

    /** What it is out of, for a picture of it. */
    public ItemStack wanted() {
        return this.wanted;
    }

    public Component message() {
        String key = "the_brine.pylon.invar." + this.status.name().toLowerCase(Locale.ROOT);
        return switch (this.status) {
            case MISSING -> Component.translatable(key, this.wanted.getHoverName());
            case NO_FLUID, POURING -> Component.translatable(key, this.thirst.getHoverName());
            case BUILDING, REPAIRING -> Component.translatable(this.count == 1 ? key + ".one" : key, this.count);
            case LACKING -> this.count == 1 ? Component.translatable(key + ".one", this.wanted.getHoverName()) : Component.translatable(key, this.count, this.wanted.getHoverName());
            default -> Component.translatable(key);
        };
    }

    /** Whether there is something wrong that somebody else has to see to. */
    public boolean needsHelp() {
        return switch (this.status) {
            case IDLE, BUILDING, POURING, DONE, WATCHING, REPAIRING -> false;
            default -> true;
        };
    }

    protected void say(Status status) {
        this.say(status, ItemStack.EMPTY, FluidStack.EMPTY, 0);
    }

    protected void say(Status status, ItemStack wanted, FluidStack thirst, int count) {
        if (status == this.status && count == this.count && ItemStack.isSameItemSameComponents(wanted, this.wanted) && FluidStack.isSameFluidSameComponents(thirst, this.thirst)) return;
        this.status = status;
        this.wanted = wanted.copy();
        this.thirst = thirst.copy();
        this.count = count;
        this.spread();
    }

    // Beams

    /** Something goes there from a container next to it, or from the blaze itself. */
    protected Flight launch(ServerLevel level, BlockPos from, BlockPos to, BlockState state, ItemStack stack, int length) {
        int[] load = new int[RODS];
        for (Flight flight : this.flights) load[flight.rod]++;
        // They take turns. While it holds somebody, two of them have their hands full.
        int free = this.captive == null ? RODS : RODS / 2, rod = ++this.launched % free;
        for (int i = 0; i < free; i++) if (load[i] < load[rod]) rod = i;
        Flight flight = new Flight(this.launched, rod, from, to, state, stack, length, 0);
        this.flights.add(flight);
        this.spread();
        return flight;
    }

    public List<Flight> flights() {
        return this.flights;
    }

    /** One tick further. Returns those that have got there. */
    protected List<Flight> fly() {
        if (this.flights.isEmpty()) return List.of();
        List<Flight> landed = new ArrayList<>();
        for (Flight flight : this.flights) if (++flight.ticks >= flight.length) landed.add(flight);
        if (this.flights.removeAll(landed)) this.spread();
        return landed;
    }

    protected void forgetFlights() {
        if (!this.flights.isEmpty()) this.spread();
        this.flights.clear();
    }

    // Runes

    protected void setRunes(List<Rune> runes) {
        boolean same = runes.size() == this.runes.size();
        for (int i = 0; same && i < runes.size(); i++) same = runes.get(i).pos.equals(this.runes.get(i).pos) && runes.get(i).doom == this.runes.get(i).doom;
        if (!same) this.spread();
        this.runes = runes;
    }

    public List<Rune> runes() {
        return this.runes;
    }

    /** The same rune appears where the fluid is and everywhere that it has to go. {@link #ticks} counts from now on. */
    protected void beginPouring(BlockPos well, List<BlockPos> pools, int sign) {
        this.well = well;
        this.pools = pools;
        this.sign = Math.floorMod(sign, InvarRune.SIGNS);
        this.ticks = 0;
        this.spread();
    }

    protected void stopPouring() {
        if (this.ticks < 0) return;
        this.ticks = -1;
        this.well = null;
        this.pools = List.of();
        this.spread();
    }

    @Nullable
    public BlockPos well() {
        return this.well;
    }

    public List<BlockPos> pools() {
        return this.pools;
    }

    public int sign() {
        return this.sign;
    }

    // Losses

    /** Everybody sees that it has got this one. */
    protected void mourn(BlockPos pos) {
        if (this.losses.size() < SPARKS) this.losses.add(pos.immutable());
        this.spread();
    }

    @Override
    public boolean takeNews() {
        if (!super.takeNews()) return false;
        this.sparks = this.losses;
        this.losses = new ArrayList<>();
        if (!this.sparks.isEmpty() && this.pylonLevel() instanceof ServerLevel level) {
            for (int i = 0; i < Math.min(this.sparks.size(), 3); i++) {
                BlockPos pos = this.sparks.get(i * this.sparks.size() / 3 % this.sparks.size());
                play(level, SubLevels.outside(level, pos, Vec3.atCenterOf(pos)), Content.INVAR_SPARK.get(), 0.7F, 1.3F + level.random.nextFloat() * 0.3F);
            }
        }
        return true;
    }

    /** On clients: what has broken a moment ago, and for how many ticks it has been gone. */
    public Map<BlockPos, Integer> flashes() {
        return this.flashes;
    }

    // Keeping others from it

    /** Somebody is about to fill a hole that is not theirs. Returns whether there are two rods left to stop them. */
    boolean restrain(ServerLevel level, BlockPos pylon) {
        if (this.captive != null) return false;
        this.captive = pylon;
        this.grip = 0;
        Vec3 at = this.outside(level, this.place(new Vec3(0.5, 0.8, 0.5)));
        play(level, at, Content.INVAR_CHANGE.get(), 1.6F, 0.8F);
        play(level, at, SoundEvents.CHAIN_FALL, 0.8F, 1.3F);
        this.spread();
        return true;
    }

    /** Every tick on servers, also while there is nothing else to do. Returns whether it still has somebody. */
    protected boolean hold(ServerLevel level) {
        if (this.captive == null) return false;
        Pylon other = level.isLoaded(this.captive) ? Pylon.at(level, this.captive) : null;
        // They may have been taken away in the meantime.
        if (other == null && this.grip < RELEASE) this.grip = RELEASE;
        if (++this.grip == REACH && other != null) other.shut(level, RELEASE - REACH);
        if (this.grip < BACK) return true;
        this.captive = null;
        this.spread();
        return false;
    }

    protected void letGo() {
        if (this.captive == null) return;
        this.captive = null;
        this.spread();
    }

    @Nullable
    public BlockPos captive() {
        return this.captive;
    }

    /** Ticks since its rods have gone there. */
    public float grip(float partialTick) {
        return this.captive == null ? -1 : this.grip + partialTick;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeEnum(this.status);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.wanted);
        FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.thirst);
        buffer.writeVarInt(this.count);
        buffer.writeBoolean(this.guarding);
        buffer.writeVarInt(this.flights.size());
        for (Flight flight : this.flights) {
            buffer.writeVarInt(flight.id);
            buffer.writeByte(flight.rod);
            buffer.writeBlockPos(flight.from);
            buffer.writeBlockPos(flight.to);
            buffer.writeVarInt(Block.getId(flight.state));
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, flight.stack);
            buffer.writeVarInt(flight.length);
            buffer.writeVarInt(flight.ticks);
        }
        buffer.writeVarInt(this.runes.size());
        for (Rune rune : this.runes) {
            buffer.writeBlockPos(rune.pos);
            buffer.writeBoolean(rune.doom);
            buffer.writeVarInt(rune.ticks);
        }
        if (this.ticks >= 0 && this.well != null) {
            buffer.writeBlockPos(this.well);
            buffer.writeByte(this.sign);
            writePlaces(buffer, this.pools);
        }
        buffer.writeBoolean(this.captive != null);
        if (this.captive != null) {
            buffer.writeBlockPos(this.captive);
            buffer.writeVarInt(this.grip);
        }
        writePlaces(buffer, this.sparks);
    }

    /** They are all close to each other. */
    private static void writePlaces(RegistryFriendlyByteBuf buffer, Collection<BlockPos> places) {
        buffer.writeVarInt(places.size());
        BlockPos last = BlockPos.ZERO;
        for (BlockPos pos : places) {
            BlockPos step = pos.subtract(last);
            for (int part : new int[]{step.getX(), step.getY(), step.getZ()}) buffer.writeVarInt(part << 1 ^ part >> 31);
            last = pos;
        }
    }

    private static List<BlockPos> readPlaces(RegistryFriendlyByteBuf buffer) {
        List<BlockPos> places = new ArrayList<>();
        int[] at = new int[3];
        for (int left = buffer.readVarInt(); left > 0; left--) {
            for (int i = 0; i < 3; i++) {
                int part = buffer.readVarInt();
                at[i] += part >>> 1 ^ -(part & 1);
            }
            places.add(new BlockPos(at[0], at[1], at[2]));
        }
        return places;
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.status = buffer.readEnum(Status.class);
        this.wanted = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        this.thirst = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        this.count = buffer.readVarInt();
        this.guarding = buffer.readBoolean();
        List<Flight> flights = new ArrayList<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            Flight flight = new Flight(buffer.readVarInt(), buffer.readByte(), buffer.readBlockPos(), buffer.readBlockPos(), Block.stateById(buffer.readVarInt()), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer), buffer.readVarInt(), buffer.readVarInt());
            // Those that are on their way already go on from where they are.
            for (Flight old : this.flights) if (old.id == flight.id) flight.ticks = old.ticks;
            flights.add(flight);
        }
        // There is still something to see of those that have just landed.
        for (Flight old : this.flights) if (old.ticks < old.length + 6 && flights.stream().noneMatch(flight -> flight.id == old.id)) {
            old.ticks = Math.max(old.ticks, old.length);
            flights.add(old);
        }
        this.flights.clear();
        this.flights.addAll(flights);
        List<Rune> runes = new ArrayList<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            Rune rune = new Rune(buffer.readBlockPos(), buffer.readBoolean(), buffer.readVarInt());
            for (Rune old : this.runes) if (old.doom == rune.doom && old.pos.equals(rune.pos)) rune.ticks = old.ticks;
            runes.add(rune);
        }
        this.runes = runes;
        if (this.ticks >= 0) {
            this.well = buffer.readBlockPos();
            this.sign = buffer.readByte();
            this.pools = readPlaces(buffer);
        }
        this.captive = buffer.readBoolean() ? buffer.readBlockPos() : null;
        if (this.captive != null) this.grip = buffer.readVarInt();
        List<BlockPos> sparks = readPlaces(buffer);
        if (this.heard) for (BlockPos pos : sparks) this.flashes.putIfAbsent(pos, 0);
        if (!this.heard && this.guarding) this.guard.set(1);
        this.heard = true;
        this.measure();
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks >= 0) this.ticks++;
        if (this.captive != null) this.grip++;
        for (Flight flight : this.flights) flight.ticks++;
        for (Rune rune : this.runes) rune.ticks++;
        this.flights.removeIf(flight -> flight.ticks >= flight.length + 6);
        this.flashes.replaceAll((pos, age) -> age + 1);
        this.flashes.values().removeIf(age -> age > SPARK);
        this.guard.tick(this.guarding ? 1 : 0);
        this.busy.tick(this.flights.isEmpty() ? 0 : 1);
        this.measure();
    }

    /** From 0 to 1, whether it watches over something. */
    public float guard(float partialTick) {
        return this.guard.get(partialTick);
    }

    /** From 0 to 1, whether something is on its way. */
    public float busy(float partialTick) {
        return this.busy.get(partialTick);
    }

    /** Where the middle of another block is, seen from the corner of the pylon. It may be on a ship while the pylon is not, or the other way round. */
    public Vec3 seen(BlockPos other, float partialTick) {
        Level level = this.pylonLevel();
        Vec3 middle = Vec3.atCenterOf(other), corner = Vec3.atLowerCornerOf(this.pos());
        if (level == null || other.closerThan(this.pos(), FAR)) return middle.subtract(corner);
        return SubLevels.insideShown(level, this.pos(), SubLevels.outsideShown(level, other, middle, partialTick), partialTick).subtract(corner);
    }

    /** How far away something really is. */
    protected static double distance(Level level, BlockPos one, BlockPos other) {
        return Mth.sqrt((float) SubLevels.outside(level, one, Vec3.atCenterOf(one)).distanceToSqr(SubLevels.outside(level, other, Vec3.atCenterOf(other))));
    }

    /** All that there is to see, once a tick, as there may be a lot of it. */
    private void measure() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        for (Flight flight : this.flights) box = this.stretch(this.stretch(box, flight.from), flight.to);
        for (Rune rune : this.runes) box = this.stretch(box, rune.pos);
        for (BlockPos pos : this.pools) box = this.stretch(box, pos);
        for (BlockPos pos : this.flashes.keySet()) box = this.stretch(box, pos);
        if (this.well != null) box = this.stretch(box, this.well);
        if (this.captive != null) box = this.stretch(box, this.captive);
        this.extent = box;
    }

    private AABB stretch(AABB box, BlockPos pos) {
        return box.minmax(AABB.ofSize(this.seen(pos, 0), 2, 2, 2));
    }

    @Override
    public AABB extent() {
        return this.extent;
    }
}

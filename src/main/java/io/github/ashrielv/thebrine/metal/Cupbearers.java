package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * The rods of a copper blaze that carry fluids for its pylon, a bucket at a time. Each of them stands upright, stirs a cube of the fluid out of its input,
 * and tips it into one of the outputs. What does not fit in there goes back, and if that does not work either, the rod waits with it.
 * Other pylons among the outputs get what they burn out of any input that has some of it.
 * All places are seen from the pylon. Those on another sub-level than that are very far away in this way, but what counts is where they really are, and the rods follow them there.
 */
public final class Cupbearers implements PylonJob {
    public static final int RODS = 3, BUCKET = 1000;
    /** How far it reaches, without fuel and with it. */
    public static final int NEAR = 16, FAR = 32;
    /** How long it takes to draw something and to pour it out, and at which tick of that the fluid changes hands. */
    public static final int SCOOP = 26, SCOOPED = 9, POUR = 24, POURED = 11, SPILL = 12;
    /** Where they belong, and where those wait that cannot get rid of something, if the pylon stands on the ground. */
    private static final Vec3 HOME = new Vec3(0.5, 0.8, 0.5), WAITS = new Vec3(0.5, 1.35, 0.5);
    /** From the middle of a rod to its end, and to the middle of what it carries. */
    public static final double HALF = 0.25, TIP = 0.4;
    /** How far away from a block they float, and how far they keep away from each other. */
    private static final double GAP = 0.6, BESIDE = 0.45, APART = 0.2;
    /** Ticks between two looks around, between two rods that leave, and until one without work goes home. */
    private static final int PAUSE = 4, STAGGER = 5, BORED = 8;
    /** How much further something may drift away while a rod is on its way there, and from where on nobody knows any more where it is. */
    private static final int DRIFT = 2, LOST = 128;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** All of them that there are, for whenever blocks go somewhere else. */
    private static final Set<Cupbearers> ALL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final String PIPES = "Pipes", LOADS = "Loads", FLUID = "Fluid", ROUTE = "Route", REACH = "Far", FROM = "From", HABITS = "Habits", PLACE = "Place", SIDE = "Side";

    /** Which output is next, in the same order as the one of Create. */
    public enum Mode {
        ROUND_ROBIN, FORCED_ROUND_ROBIN, PREFER_FIRST
    }

    public enum Stage {
        HOME, FLY, SCOOP, POUR,
        /** Floats somewhere, next to a full output or above the pylon. */
        HOLD,
        /** Loses what it has. */
        SPILL
    }

    private enum Aim {
        NOTHING, FETCH, DELIVER, RETURN
    }

    /** One of the rods. Everything about how it moves is the same on both sides. */
    public final class Rod {
        private final int index;
        private Stage stage = Stage.HOME;
        private Vec3 from = Cupbearers.this.home(), to = this.from;
        /** Which way its upper end has pointed when it has left. */
        private Vec3 stood = UP;
        /** The block that it goes to, if that moves on its own. Then its goal is seen from the corner of that block. */
        @Nullable
        private BlockPos deck;
        /** Where that goal has been when somebody has last known, seen from the pylon. */
        private Vec3 seen = this.from;
        /** On which side of a block it is when it has arrived. */
        private Direction face = Direction.UP;
        /** Since when it has been at this stage, and how long a flight takes. */
        private int ticks, length;
        /** What it carries, and what it has just poured out. */
        private FluidStack load = FluidStack.EMPTY, poured = FluidStack.EMPTY;
        // Only on servers.
        private Aim aim = Aim.NOTHING;
        /** Where it is heading, and to which output it is going to bring what it fetches. */
        @Nullable
        private BlockPos place, goal;
        private int route, bored;
        private FluidStack plan = FluidStack.EMPTY;
        /** Whether it has gone further than it could without fuel, and whether its input has not taken back what it has. */
        private boolean far, stuck;

        private Rod(int index) {
            this.index = index;
        }

        public Stage stage() {
            return this.stage;
        }

        public FluidStack load() {
            return this.load;
        }

        public FluidStack poured() {
            return this.poured;
        }

        public Direction face() {
            return this.face;
        }

        public boolean isHome() {
            return this.stage == Stage.HOME;
        }

        public float ticks(float partialTick) {
            return this.ticks + partialTick;
        }

        private void begin(Stage stage) {
            this.stage = stage;
            this.ticks = 0;
        }

        private boolean hasArrived() {
            return this.ticks >= this.length;
        }

        /** It starts and ends gently. */
        private float share(float partialTick) {
            float share = this.length == 0 ? 1 : Math.min((this.ticks + partialTick) / this.length, 1);
            return share * share * (3 - 2 * share);
        }

        /** Where it goes to, or where it is, seen from the pylon. */
        private Vec3 goal(float partialTick) {
            if (this.deck == null) return this.to;
            Vec3 now = Cupbearers.this.near(this.deck, this.to, partialTick);
            if (now != null) this.seen = now;
            return this.seen;
        }

        /** The same for a direction. */
        private Vec3 turned(Vec3 way, float partialTick) {
            if (this.deck == null) return way;
            Vec3 here = Cupbearers.this.near(this.deck, this.to, partialTick), there = Cupbearers.this.near(this.deck, this.to.add(way), partialTick);
            return here == null || there == null ? way : there.subtract(here);
        }

        /** Away from the block, on the side that it is on. */
        public Vec3 ahead(float partialTick) {
            return this.turned(Vec3.atLowerCornerOf(this.face.getNormal()), partialTick);
        }

        /** Which way is up for it. That is a bit different on the deck of something that rocks. */
        private Vec3 up(float partialTick) {
            if (this.stage == Stage.HOME) return UP;
            Vec3 there = this.turned(UP, partialTick);
            if (this.stage != Stage.FLY) return there;
            Vec3 up = this.stood.lerp(there, this.share(partialTick));
            return up.lengthSqr() < 0.01 ? there : up.normalize();
        }

        private Vec3 base(float partialTick) {
            // The pylon may have been turned.
            if (this.stage == Stage.HOME) return Cupbearers.this.home();
            Vec3 to = this.goal(partialTick);
            if (this.stage != Stage.FLY) return to;
            float share = this.share(partialTick);
            // Over a hill rather than along a string, away from what the pylon is on.
            Vec3 away = Vec3.atLowerCornerOf(Cupbearers.this.pylon.mount().top().getNormal());
            return this.from.lerp(to, share).add(away.scale(Mth.sin(share * Mth.PI) * Math.min(0.7, this.from.distanceTo(to) * 0.09)));
        }

        /** How much it is stirring, from 0 to 1. */
        private float stir(float partialTick) {
            if (this.stage != Stage.SCOOP) return 0;
            float t = this.ticks + partialTick;
            return smooth(t / 5) * (1 - smooth((t - SCOOP + 7) / 7));
        }

        /** Away from the middle of the circle that it stirs in, by one block. */
        private Vec3 swing(float partialTick) {
            float around = (this.ticks + partialTick) * 0.6F + this.index * 2.1F;
            Vec3 ahead = Vec3.atLowerCornerOf(this.face.getNormal()), side = this.face.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            return this.turned(side.scale(Mth.cos(around)).add(ahead.cross(side).scale(Mth.sin(around))), partialTick);
        }

        /** Where the middle of it is. */
        public Vec3 at(float partialTick) {
            Vec3 at = this.base(partialTick);
            float stir = this.stir(partialTick);
            if (stir > 0) at = at.add(this.swing(partialTick).scale(0.16 * stir)).subtract(this.ahead(partialTick).scale(0.24 * stir));
            if (this.stage == Stage.HOLD) at = at.add(0, Mth.sin((this.ticks + partialTick) * 0.09F) * 0.05, 0);
            return at;
        }

        /** Which way its upper end points, where the fluid is. */
        public Vec3 axis(float partialTick) {
            Vec3 up = this.up(partialTick);
            float t = this.ticks + partialTick, stir = this.stir(partialTick);
            if (stir > 0) return up.subtract(this.swing(partialTick).scale(0.45 * stir)).normalize();
            if (this.stage == Stage.FLY) {
                Vec3 way = this.goal(partialTick).subtract(this.from).multiply(1, 0, 1);
                return way.lengthSqr() < 0.01 ? up : up.add(way.normalize().scale(0.4 * Mth.sin(Mth.clamp(t / Math.max(this.length, 1), 0, 1) * Mth.PI))).normalize();
            }
            if (this.stage != Stage.POUR && this.stage != Stage.SPILL || this.face == Direction.DOWN) return up;
            float tip = this.stage == Stage.SPILL ? 1.2F * smooth(t / 5) * (1 - smooth((t - 7) / 5)) : (this.face == Direction.UP ? 2.2F : 1.9F) * smooth(t / (POURED - 1)) * (1 - smooth((t - POURED - 6) / (POUR - POURED - 6)));
            return up.scale(Mth.cos(tip)).add(this.turned(this.inwards(), partialTick).scale(Mth.sin(tip)));
        }

        /** Which way it tips. */
        private Vec3 inwards() {
            return this.face == Direction.UP ? apart(this.index, this.face).normalize().scale(-1) : Vec3.atLowerCornerOf(this.face.getNormal()).scale(-1);
        }

        /** The middle of what it carries. */
        public Vec3 tip(float partialTick) {
            return this.at(partialTick).add(this.axis(partialTick).scale(TIP));
        }

        /** Where the fluid comes from and goes to. */
        public Vec3 mouth(float partialTick) {
            return this.goal(partialTick).subtract(this.turned(apart(this.index, this.face).add(Vec3.atLowerCornerOf(this.face.getNormal()).scale(this.face == Direction.UP ? GAP : BESIDE)), partialTick));
        }

        /** From 0 if it is where it belongs to 1 if it is anywhere else. */
        public float out(float partialTick) {
            return Mth.clamp((float) this.at(partialTick).distanceTo(Cupbearers.this.home()) / 0.6F, 0, 1);
        }

        private static float smooth(float t) {
            t = Mth.clamp(t, 0, 1);
            return t * t * (3 - 2 * t);
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeEnum(this.stage);
            buffer.writeVector3f(this.from.toVector3f());
            buffer.writeVector3f(this.to.toVector3f());
            buffer.writeVector3f(this.stood.toVector3f());
            buffer.writeNullable(this.deck, BlockPos.STREAM_CODEC);
            buffer.writeEnum(this.face);
            buffer.writeVarInt(this.ticks);
            buffer.writeVarInt(this.length);
            FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.load);
            FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.poured);
        }

        private void read(RegistryFriendlyByteBuf buffer) {
            this.stage = buffer.readEnum(Stage.class);
            this.from = new Vec3(buffer.readVector3f());
            this.to = new Vec3(buffer.readVector3f());
            this.stood = new Vec3(buffer.readVector3f());
            this.deck = buffer.readNullable(BlockPos.STREAM_CODEC);
            if (this.deck == null) this.seen = this.to;
            this.face = buffer.readEnum(Direction.class);
            this.ticks = buffer.readVarInt();
            this.length = buffer.readVarInt();
            this.load = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);
            this.poured = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        }
    }

    /** Through which side of an output one of the fluids goes in there. */
    private record Habit(BlockPos output, FluidStack fluid, Direction side) {
    }

    private final Pylon pylon;
    private final Rod[] rods = new Rod[RODS];
    private Pipework pipes = new Pipework();
    /** Where the pylon has been when these places were seen from it. */
    @Nullable
    private BlockPos origin;
    private Mode mode = Mode.ROUND_ROBIN;
    private final List<Habit> habits = new ArrayList<>();
    /** Which output of an input was the last one. */
    private final Map<BlockPos, Integer> last = new HashMap<>();
    private int pause, turn;
    private boolean fueled, news;

    public Cupbearers(Pylon pylon) {
        this.pylon = pylon;
        for (int i = 0; i < RODS; i++) this.rods[i] = new Rod(i);
        synchronized (ALL) {
            ALL.add(this);
        }
    }

    /** Where they belong, seen from the corner of the block. */
    private Vec3 home() {
        return this.pylon.mount().place(HOME);
    }

    public Rod rod(int i) {
        return this.rods[i];
    }

    public Pipework pipes() {
        this.settleIn();
        return this.pipes;
    }

    /** Leaves out what is too far away in any case. */
    public void setPipes(Pipework pipes) {
        this.origin = this.pylon.pos().immutable();
        pipes.removeIf(place -> !this.isWithin(place, FAR));
        pipes.tidy(place -> isPylon(this.pylon.level(), this.outside(place)));
        this.pipes = pipes;
        this.last.clear();
        this.habits.clear();
        this.pylon.setChanged();
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    /**
     * Whether something is close enough to a pylon. They may be on different sub-levels, and then only that counts how far apart they really are.
     *
     * @param place seen from the pylon
     */
    public static boolean isWithin(@Nullable Level level, BlockPos pylon, BlockPos place, int reach) {
        return level != null && SubLevels.distanceSqr(level, pylon, pylon.offset(place)) <= reach * reach + 0.01;
    }

    private boolean isWithin(BlockPos place, int reach) {
        return isWithin(this.pylon.level(), this.pylon.pos(), place, reach);
    }

    // Other sub-levels

    /** Whether nothing keeps it from moving away from the pylon. */
    private boolean isAdrift(BlockPos place) {
        Level level = this.pylon.level();
        return level != null && !SubLevels.areTogether(level, this.pylon.pos(), this.outside(place));
    }

    /**
     * From what a block sees to what the pylon sees.
     *
     * @param at from the corner of the block
     * @return null if that block is nowhere near, which means that nobody knows where its sub-level is
     */
    @Nullable
    private Vec3 near(BlockPos place, Vec3 at, float partialTick) {
        Level level = this.pylon.level();
        if (level == null) return null;
        BlockPos home = this.pylon.pos(), there = this.outside(place);
        Vec3 real = Vec3.atLowerCornerOf(there).add(at);
        real = level.isClientSide ? SubLevels.outsideShown(level, there, real, partialTick) : SubLevels.outside(level, there, real);
        Vec3 near = (level.isClientSide ? SubLevels.insideShown(level, home, real, partialTick) : SubLevels.inside(level, home, real)).subtract(Vec3.atLowerCornerOf(home));
        return near.lengthSqr() > LOST * LOST ? null : near;
    }

    /** Whether this can only be a place on another sub-level. All others are never that far away. */
    private static boolean isBeyond(BlockPos place) {
        return place.distSqr(BlockPos.ZERO) > FAR * FAR;
    }

    /** If a contraption has carried the pylon to somewhere else, what is on other sub-levels is still where it has been. */
    private void settleIn() {
        BlockPos now = this.pylon.pos(), before = this.origin;
        if (now.equals(before)) return;
        this.origin = now.immutable();
        if (before == null || this.pipes.places().stream().noneMatch(Cupbearers::isBeyond)) return;
        this.pipes = this.pipes.map(place -> isBeyond(place) ? place.offset(before).subtract(now) : place);
        this.last.clear();
        this.habits.clear();
    }

    /**
     * Blocks are about to go to a sub-level, or away from one.
     *
     * @param blocks where they are now
     * @param to     where each of them is going to be
     */
    public static void follow(ServerLevel level, Iterable<BlockPos> blocks, UnaryOperator<BlockPos> to) {
        List<Cupbearers> all;
        synchronized (ALL) {
            all = new ArrayList<>(ALL);
        }
        // Not before it is a list of its own: the level may make another one while somebody looks for a pylon there.
        all.removeIf(one -> one.pylon.level() != level || one.pipes.isEmpty() || Pylon.at(level, one.pylon.pos()) != one.pylon);
        if (all.isEmpty()) return;
        Set<BlockPos> moving = new HashSet<>();
        for (BlockPos block : blocks) moving.add(block.immutable());
        for (Cupbearers one : all) one.follow(level, moving, to);
    }

    private void follow(ServerLevel level, Set<BlockPos> moving, UnaryOperator<BlockPos> to) {
        this.settleIn();
        BlockPos before = this.pylon.pos().immutable(), now = moving.contains(before) ? to.apply(before) : before;
        if (now.equals(before) && this.pipes.places().stream().map(before::offset).noneMatch(moving::contains)) return;
        this.pipes = this.pipes.map(place -> {
            BlockPos there = before.offset(place);
            return (moving.contains(there) ? to.apply(there) : there).subtract(now);
        });
        this.origin = now;
        this.last.clear();
        this.habits.clear();
        // Where they were heading is not there any more.
        for (Rod rod : this.rods) if (rod.place != null || rod.deck != null) this.stop(rod);
        this.pylon.setChanged();
        if (now.equals(before)) level.sendBlockUpdated(before, level.getBlockState(before), level.getBlockState(before), Block.UPDATE_CLIENTS);
    }

    /** It stays in the air right where it is, and has to think of something else to do. */
    private void stop(Rod rod) {
        rod.from = rod.to = rod.seen = rod.base(0);
        rod.stood = rod.up(0);
        rod.deck = null;
        rod.place = rod.goal = null;
        rod.aim = Aim.NOTHING;
        rod.poured = FluidStack.EMPTY;
        this.begin(rod, Stage.HOLD);
        rod.bored = BORED;
    }

    /** Whether it is one that has no use for anything but its own fuel, and gets that from every input. */
    public static boolean isPylon(@Nullable Level level, BlockPos pos) {
        return level != null && level.isLoaded(pos) && Pylon.at(level, pos) != null;
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        this.settleIn();
        this.fueled = fueled;
        if (this.pause > 0) this.pause--;
        boolean busy = false, bored = false;
        List<Rod> ready = new ArrayList<>(RODS);
        for (Rod rod : this.rods) if (this.proceed(level, rod, true)) ready.add(rod);
        // Those that have something already go first, so that nobody fetches what is there.
        for (Rod rod : ready) if (!rod.load.isEmpty()) this.carryOn(level, rod);
        for (Rod rod : ready) if (rod.load.isEmpty()) bored |= !this.fetch(level, rod);
        if (bored && this.pause == 0) this.pause = PAUSE;
        for (Rod rod : this.rods) busy |= !rod.isHome();
        return busy;
    }

    /**
     * Goes on with whatever it is doing. Returns whether it needs something new to do.
     *
     * @param on whether it may still draw something, and wait
     */
    private boolean proceed(ServerLevel level, Rod rod, boolean on) {
        rod.ticks++;
        if (rod.deck != null && rod.place != null && (rod.stage == Stage.FLY || rod.stage == Stage.HOLD) && !this.isWithin(rod.place, (rod.far || this.fueled ? FAR : NEAR) + DRIFT)) {
            this.stop(rod);
            return true;
        }
        switch (rod.stage) {
            case FLY -> {
                // On its way back it can turn around at any time.
                if (!rod.hasArrived()) return rod.place == null && (rod.load.isEmpty() || rod.ticks % PAUSE == 0);
                if (rod.place == null) {
                    this.begin(rod, rod.deck == null && rod.to.equals(this.home()) ? Stage.HOME : Stage.HOLD);
                    return true;
                }
                if (rod.aim != Aim.FETCH) return this.arrive(level, rod, on);
                this.begin(rod, Stage.SCOOP);
                return false;
            }
            case SCOOP -> {
                if (rod.ticks == SCOOPED && on) this.draw(level, rod);
                if (rod.ticks < SCOOP && (rod.ticks < SCOOPED || !rod.load.isEmpty())) return false;
            }
            case POUR -> {
                if (rod.ticks == POURED) this.pour(level, rod);
                if (rod.ticks < POUR) return false;
                rod.poured = FluidStack.EMPTY;
            }
            case SPILL -> {
                if (rod.ticks < SPILL) return false;
                rod.poured = FluidStack.EMPTY;
            }
            case HOLD -> {
                if (rod.place != null) return rod.ticks % PAUSE == 0 && this.arrive(level, rod, on);
                return rod.load.isEmpty() || rod.ticks % PAUSE == 0 || !on;
            }
            case HOME -> {
                return true;
            }
        }
        rod.aim = Aim.NOTHING;
        rod.place = null;
        return true;
    }

    private void begin(Rod rod, Stage stage) {
        rod.begin(stage);
        this.news = true;
    }

    /** Next to somewhere that is supposed to take what it has. Returns whether that is not the case. */
    private boolean arrive(ServerLevel level, Rod rod, boolean on) {
        Vessel.Inlet inlet = this.inlet(level, rod.place, rod.load, List.of());
        boolean patient = on && this.mode == Mode.FORCED_ROUND_ROBIN && rod.aim == Aim.DELIVER;
        // Those that wait there as well do not count, or nobody would ever begin.
        if (inlet != null && inlet.room() > 0 && !(patient && this.isSated(level, rod.place, 0))) {
            this.begin(rod, Stage.POUR);
            return false;
        }
        if (patient && inlet != null) {
            if (rod.stage != Stage.HOLD) this.begin(rod, Stage.HOLD);
            return false;
        }
        rod.aim = Aim.NOTHING;
        rod.place = null;
        return true;
    }

    /** With a load, and nothing to do. */
    private void carryOn(ServerLevel level, Rod rod) {
        if (this.deliver(level, rod)) return;
        if (!rod.stuck && this.giveBack(level, rod)) return;
        // Until one of the outputs needs it.
        rod.stuck = true;
        Vec3 perch = this.pylon.mount().place(WAITS).add(apart(rod.index, Direction.UP).scale(1.7));
        if (rod.deck != null || !rod.to.equals(perch)) this.send(rod, null, null, perch, Direction.UP);
    }

    /** @param deck the block from whose corner the goal is seen, or null if that is the pylon */
    private void send(Rod rod, @Nullable BlockPos place, @Nullable BlockPos deck, Vec3 to, Direction face) {
        Vec3 from = rod.base(0), stood = rod.up(0);
        rod.from = from;
        rod.stood = stood;
        rod.deck = deck;
        rod.to = to;
        rod.seen = deck == null ? to : from;
        rod.face = face;
        rod.place = place;
        if (place == null) rod.aim = Aim.NOTHING;
        rod.length = 6 + (int) (rod.from.distanceTo(rod.goal(0)) * 1.1);
        rod.bored = 0;
        this.begin(rod, Stage.FLY);
    }

    private void goHome(Rod rod) {
        Vec3 home = this.home();
        if (rod.deck != null || !rod.to.equals(home)) this.send(rod, null, null, home, Direction.UP);
    }

    // Where to go

    private BlockPos outside(BlockPos place) {
        return this.pylon.pos().offset(place);
    }

    /** So that they do not get into each other when they are at the same place. */
    private static Vec3 apart(int rod, Direction face) {
        if (face.getAxis().isVertical()) return new Vec3(Mth.cos(rod * Mth.TWO_PI / RODS), 0, Mth.sin(rod * Mth.TWO_PI / RODS)).scale(APART);
        return Vec3.atLowerCornerOf(face.getClockWise().getNormal()).scale((rod - 1) * 1.4 * APART);
    }

    /** Above it if there is nothing but air, and otherwise next to it, on the nearest side that is not walled up. If it has another tank on each side, that is the right one. */
    private void send(ServerLevel level, Rod rod, BlockPos place, @Nullable Vessel.Tap tap) {
        BlockPos pos = this.outside(place);
        Direction face = Direction.UP;
        boolean adrift = this.isAdrift(place);
        if (!level.getBlockState(pos.above()).isAir()) {
            face = tap != null && tap.alone() ? tap.side() : null;
            for (boolean open : new boolean[]{true, false}) {
                if (face != null) break;
                double nearest = Double.MAX_VALUE;
                for (Direction side : Direction.values()) {
                    Vec3 door = Vec3.atLowerCornerOf(side.getNormal()).scale(0.5), there = adrift ? this.near(place, door.add(0.5, 0.5, 0.5), 0) : null;
                    double distance = (there == null ? Vec3.atLowerCornerOf(place).add(door) : there.subtract(0.5, 0.5, 0.5)).lengthSqr();
                    if (distance >= nearest || open && level.getBlockState(pos.relative(side)).isSolidRender(level, pos.relative(side))) continue;
                    nearest = distance;
                    face = side;
                }
            }
        }
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getShape(level, pos);
        AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        Vec3 middle = box.getCenter(), out = Vec3.atLowerCornerOf(face.getNormal());
        double surface = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(face.getAxis()) : box.min(face.getAxis());
        Vec3 on = middle.with(face.getAxis(), surface);
        Vec3 to = on.add(out.scale(face == Direction.UP ? GAP : BESIDE)).add(apart(rod.index, face));
        this.send(rod, place, adrift ? place : null, adrift ? to : Vec3.atLowerCornerOf(place).add(to), face);
    }

    /** @param source where the fluid comes from: whatever is connected to that is no output for it */
    @Nullable
    private Vessel.Inlet inlet(ServerLevel level, BlockPos place, FluidStack fluid, List<Vessel.Tap> source) {
        List<Vessel.Tap> taps = Vessel.taps(level, this.outside(place));
        if (!source.isEmpty()) taps = taps.stream().filter(tap -> source.stream().noneMatch(other -> other.tank() == tap.tank())).toList();
        Direction usual = null;
        for (Habit habit : this.habits) if (habit.output.equals(place) && FluidStack.isSameFluidSameComponents(habit.fluid, fluid)) usual = habit.side;
        return Vessel.inlet(taps, fluid, usual, side -> this.habits.stream().anyMatch(habit -> habit.output.equals(place) && habit.side == side && !FluidStack.isSameFluidSameComponents(habit.fluid, fluid)));
    }

    /** How much of this fluid the others are about to bring there. */
    private int coming(Rod asking, BlockPos output, FluidStack fluid) {
        int coming = 0;
        for (Rod other : this.rods) {
            if (other == asking) continue;
            FluidStack theirs = other.load.isEmpty() ? other.plan : other.load;
            if (output.equals(other.aim == Aim.FETCH ? other.goal : other.aim == Aim.DELIVER ? other.place : null) && FluidStack.isSameFluidSameComponents(theirs, fluid)) coming += theirs.getAmount();
        }
        return coming;
    }

    /** How much of it there is room for in this output on top of that, or -1 if it does not go in there at all. */
    private int room(ServerLevel level, Rod rod, BlockPos output, FluidStack fluid, List<Vessel.Tap> source) {
        int coming = this.coming(rod, output, fluid);
        Vessel.Inlet inlet = this.inlet(level, output, fluid.copyWithAmount(fluid.getAmount() + coming), source);
        return inlet == null ? -1 : Math.max(0, inlet.room() - coming);
    }

    /**
     * Whether that is a pylon that has got enough for now: at least half of what it can hold. Nobody flies there after every sip.
     *
     * @param coming how much the others are about to bring there
     */
    private boolean isSated(ServerLevel level, BlockPos output, int coming) {
        BlockPos pos = this.outside(output);
        if (!isPylon(level, pos)) return false;
        List<Vessel.Tap> taps = Vessel.taps(level, pos);
        return !taps.isEmpty() && (taps.getFirst().tank().getFluidInTank(0).getAmount() + coming) * 2 >= taps.getFirst().tank().getTankCapacity(0);
    }

    /** The same as the room for it, but nothing if it does not have to be filled up yet. */
    private int need(ServerLevel level, Rod rod, BlockPos output, FluidStack fluid, List<Vessel.Tap> source) {
        int room = this.room(level, rod, output, fluid, source);
        return room > 0 && this.isSated(level, output, this.coming(rod, output, fluid)) ? 0 : room;
    }

    /** Where the fluids of this input may go: into its own outputs, and into the pylons that belong to other ones, since those only take what they burn. */
    private List<BlockPos> outputs(ServerLevel level, Pipework.Route route) {
        List<BlockPos> outputs = new ArrayList<>(route.outputs());
        for (Pipework.Route other : this.pipes.routes()) for (BlockPos output : other.outputs()) if (!outputs.contains(output) && isPylon(level, this.outside(output))) outputs.add(output);
        return outputs;
    }

    /** Which output is next. If it has to take turns it waits for a full one, but not for those that do not take this fluid at all. */
    @Nullable
    private BlockPos choose(ServerLevel level, Rod rod, Pipework.Route route, FluidStack fluid, int reach) {
        List<BlockPos> outputs = this.outputs(level, route).stream().filter(place -> this.isWithin(place, reach)).toList();
        List<Vessel.Tap> source = Vessel.taps(level, this.outside(route.input()));
        int count = outputs.size(), start = this.mode == Mode.PREFER_FIRST ? 0 : this.last.getOrDefault(route.input(), -1) + 1, next = -1;
        boolean any = !rod.load.isEmpty();
        for (int i = 0; i < count; i++) {
            int index = (start + i) % count, need = this.need(level, rod, outputs.get(index), fluid, source);
            if (need < 0) continue;
            any |= need > 0;
            if (next < 0 && (need > 0 || this.mode == Mode.FORCED_ROUND_ROBIN)) next = index;
        }
        if (next < 0 || !any) return null;
        this.last.put(route.input(), next);
        return outputs.get(next);
    }

    @Nullable
    private Pipework.Route route(Rod rod) {
        return rod.route < this.pipes.routes().size() ? this.pipes.routes().get(rod.route) : null;
    }

    // Drawing

    private boolean fetch(ServerLevel level, Rod rod) {
        if (this.pause == 0) {
            List<Pipework.Route> routes = this.pipes.routes();
            int[] at = new int[routes.size()];
            for (Rod other : this.rods) if (other != rod && (other.aim != Aim.NOTHING || !other.load.isEmpty()) && other.route < at.length) at[other.route]++;
            // Where the fewest of them are, and then one after the other.
            List<Integer> order = IntStream.range(0, this.fueled ? routes.size() : Math.min(1, routes.size())).boxed().sorted(Comparator.comparingInt(i -> at[i] * 16 + Math.floorMod(i - this.turn, 16))).toList();
            for (int i : order) {
                if (!this.fetch(level, rod, routes.get(i))) continue;
                rod.route = i;
                rod.far = this.fueled;
                rod.stuck = false;
                this.turn = i + 1;
                this.pause = STAGGER;
                return true;
            }
        }
        if (rod.stage == Stage.HOLD && ++rod.bored > BORED) this.goHome(rod);
        else if (rod.stage == Stage.SCOOP || rod.stage == Stage.POUR || rod.stage == Stage.SPILL) this.begin(rod, Stage.HOLD);
        return false;
    }

    private boolean fetch(ServerLevel level, Rod rod, Pipework.Route route) {
        int reach = this.fueled ? FAR : NEAR;
        if (!this.isWithin(route.input(), reach)) return false;
        List<Vessel.Tap> taps = Vessel.taps(level, this.outside(route.input()));
        List<FluidStack> offers = new ArrayList<>();
        for (Vessel.Tap tap : taps) {
            for (int i = 0; i < tap.tank().getTanks(); i++) {
                FluidStack held = tap.tank().getFluidInTank(i);
                if (held.isEmpty() || offers.stream().anyMatch(offer -> FluidStack.isSameFluidSameComponents(offer, held))) continue;
                // The others take some of it as well.
                int taken = 0;
                for (Rod other : this.rods) if (other != rod && other.aim == Aim.FETCH && other.load.isEmpty() && route.input().equals(other.place) && FluidStack.isSameFluidSameComponents(other.plan, held)) taken += other.plan.getAmount();
                FluidStack some = tap.tank().drain(held.copyWithAmount(BUCKET + taken), IFluidHandler.FluidAction.SIMULATE);
                if (some.getAmount() > taken) offers.add(some.copyWithAmount(Math.min(BUCKET, some.getAmount() - taken)));
            }
        }
        if (offers.size() > 1) Collections.rotate(offers, this.turn + rod.index);
        for (FluidStack offer : offers) {
            BlockPos goal = this.choose(level, rod, route, offer, reach);
            if (goal == null) continue;
            rod.plan = offer;
            rod.goal = goal;
            rod.aim = Aim.FETCH;
            this.send(level, rod, route.input(), taps.stream().filter(tap -> !tap.tank().drain(offer, IFluidHandler.FluidAction.SIMULATE).isEmpty()).findFirst().orElse(null));
            return true;
        }
        return false;
    }

    /** A whole bucket, unless the input would not take back what the outputs do not need. Some, like cauldrons, do not give any less. */
    private void draw(ServerLevel level, Rod rod) {
        Pipework.Route route = this.route(rod);
        if (route == null || rod.place == null) return;
        List<Vessel.Tap> source = Vessel.taps(level, this.outside(rod.place));
        FluidStack plan = rod.plan.copyWithAmount(BUCKET);
        // If they have to take turns it waits for its output anyway.
        int needed = this.mode == Mode.FORCED_ROUND_ROBIN ? BUCKET : 0;
        for (BlockPos output : this.outputs(level, route)) if (needed < BUCKET && this.isWithin(output, rod.far ? FAR : NEAR)) needed += Math.max(0, this.need(level, rod, output, plan, source));
        if (needed <= 0) return;
        for (Vessel.Tap tap : source) {
            FluidStack drawn = tap.tank().drain(plan.copyWithAmount(Math.min(needed, BUCKET)), IFluidHandler.FluidAction.EXECUTE);
            if (drawn.isEmpty()) drawn = tap.tank().drain(plan, IFluidHandler.FluidAction.EXECUTE);
            if (drawn.isEmpty()) continue;
            if (needed < BUCKET && tap.tank().fill(drawn, IFluidHandler.FluidAction.SIMULATE) > 0) {
                FluidStack more = tap.tank().drain(plan.copyWithAmount(BUCKET - drawn.getAmount()), IFluidHandler.FluidAction.EXECUTE);
                drawn = drawn.copyWithAmount(drawn.getAmount() + more.getAmount());
            }
            rod.load = drawn;
            this.changed(level, rod, SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL, drawn);
            return;
        }
    }

    private void changed(ServerLevel level, Rod rod, SoundAction action, SoundEvent usual, FluidStack fluid) {
        SoundEvent sound = fluid.getFluidType().getSound(fluid, action);
        Vec3 at = Vec3.atLowerCornerOf(this.pylon.pos()).add(rod.mouth(0));
        level.playSound(null, at.x, at.y, at.z, sound == null ? usual : sound, SoundSource.BLOCKS, 0.35F, 1.1F + level.random.nextFloat() * 0.2F);
        this.pylon.setChanged();
        this.news = true;
    }

    // Pouring

    private boolean deliver(ServerLevel level, Rod rod) {
        Pipework.Route route = this.route(rod);
        if (route == null) return false;
        BlockPos goal = rod.goal;
        rod.goal = null;
        rod.plan = FluidStack.EMPTY;
        if (goal != null) {
            int need = this.isWithin(goal, this.fueled || rod.far ? FAR : NEAR) ? this.need(level, rod, goal, rod.load, List.of()) : -1;
            if (need < 0 || need == 0 && this.mode != Mode.FORCED_ROUND_ROBIN) goal = null;
        }
        if (goal == null) goal = this.choose(level, rod, route, rod.load, this.fueled || rod.far ? FAR : NEAR);
        if (goal == null) return false;
        rod.stuck = false;
        this.bring(level, rod, goal, Aim.DELIVER);
        return true;
    }

    private void bring(ServerLevel level, Rod rod, BlockPos place, Aim aim) {
        Vessel.Inlet inlet = this.inlet(level, place, rod.load, List.of());
        rod.aim = aim;
        this.send(level, rod, place, inlet == null ? null : inlet.tap());
    }

    private boolean giveBack(ServerLevel level, Rod rod) {
        Pipework.Route route = this.route(rod);
        Vessel.Inlet inlet = route == null || !this.isWithin(route.input(), FAR) ? null : this.inlet(level, route.input(), rod.load, List.of());
        if (inlet == null || inlet.room() <= 0) return false;
        this.bring(level, rod, route.input(), Aim.RETURN);
        return true;
    }

    /** Whatever does not fit in stays where it is. */
    private void pour(ServerLevel level, Rod rod) {
        if (rod.place == null) return;
        FluidStack poured = this.fill(level, rod, rod.place);
        if (poured.isEmpty()) return;
        rod.poured = poured;
        this.changed(level, rod, SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY, poured);
    }

    private FluidStack fill(ServerLevel level, Rod rod, BlockPos place) {
        Vessel.Inlet inlet = this.inlet(level, place, rod.load, List.of());
        int filled = inlet == null ? 0 : inlet.fill(rod.load);
        if (filled <= 0) return FluidStack.EMPTY;
        FluidStack poured = rod.load.copyWithAmount(filled);
        rod.load = filled >= rod.load.getAmount() ? FluidStack.EMPTY : rod.load.copyWithAmount(rod.load.getAmount() - filled);
        if (inlet.tap().side() != null) {
            this.habits.removeIf(habit -> habit.output.equals(place) && FluidStack.isSameFluidSameComponents(habit.fluid, poured));
            this.habits.add(new Habit(place, poured.copyWithAmount(1), inlet.tap().side()));
        }
        return poured;
    }

    // Coming to an end

    /** They bring back what they have, or to an output if that is full. Without a redstone signal it is lost if neither of them takes it. */
    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.settleIn();
        boolean busy = false;
        for (Rod rod : this.rods) {
            boolean over = rod.stage == Stage.FLY && rod.aim == Aim.FETCH || rod.aim == Aim.DELIVER && (rod.stage == Stage.FLY || rod.stage == Stage.HOLD);
            if (over) {
                rod.aim = Aim.NOTHING;
                rod.place = rod.goal = null;
            }
            if (over || this.proceed(level, rod, false)) this.settle(level, rod, free);
            busy |= !rod.isHome();
        }
        return busy;
    }

    private void settle(ServerLevel level, Rod rod, boolean free) {
        // In there they can keep it.
        if (rod.load.isEmpty() || !free && rod.isHome()) {
            this.goHome(rod);
            return;
        }
        if (this.giveBack(level, rod)) return;
        Pipework.Route route = this.route(rod);
        if (route != null) {
            for (BlockPos output : this.outputs(level, route)) {
                if (!this.isWithin(output, FAR) || this.room(level, rod, output, rod.load, List.of()) <= 0) continue;
                this.bring(level, rod, output, Aim.RETURN);
                return;
            }
        }
        // Nobody knows about those that are not there right now.
        if (!free || route != null && !(this.isThere(level, route.input()) && route.outputs().stream().allMatch(output -> this.isThere(level, output)))) {
            this.goHome(rod);
            return;
        }
        rod.poured = rod.load;
        rod.load = FluidStack.EMPTY;
        rod.place = null;
        this.changed(level, rod, SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY, rod.poured);
        if (rod.isHome()) {
            rod.poured = FluidStack.EMPTY;
            return;
        }
        rod.stood = rod.up(0);
        rod.from = rod.to = rod.base(0);
        rod.deck = null;
        this.begin(rod, Stage.SPILL);
    }

    private boolean isThere(ServerLevel level, BlockPos place) {
        return level.isLoaded(this.outside(place)) && this.isWithin(place, FAR);
    }

    /** There is no time to bring it anywhere. */
    @Override
    public void end(ServerLevel level) {
        for (Rod rod : this.rods) {
            Pipework.Route route = this.route(rod);
            if (route == null) continue;
            if (!rod.load.isEmpty() && this.isWithin(route.input(), FAR)) this.fill(level, rod, route.input());
            for (BlockPos output : this.outputs(level, route)) if (!rod.load.isEmpty() && this.isWithin(output, FAR)) this.fill(level, rod, output);
        }
        this.forgetLoads();
    }

    @Override
    public void forgetLoads() {
        for (Rod rod : this.rods) rod.load = FluidStack.EMPTY;
    }

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        this.pipes = this.pipes.map(place -> isBeyond(place) ? place : turned.apply(place));
        this.last.clear();
        this.habits.clear();
        this.pylon.setChanged();
    }

    // What clients see

    @Override
    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        for (Rod rod : this.rods) rod.write(buffer);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        for (Rod rod : this.rods) rod.read(buffer);
    }

    @Override
    public void watch(boolean fueled) {
        Level level = this.pylon.level();
        for (Rod rod : this.rods) {
            if (rod.stage != Stage.FLY || !rod.hasArrived()) rod.ticks++;
            if (level != null) this.drip(level, rod);
        }
    }

    private void drip(Level level, Rod rod) {
        boolean drawn = rod.stage == Stage.SCOOP && rod.ticks > SCOOPED && rod.ticks < SCOOP - 6, falls = rod.stage == Stage.POUR && rod.ticks > POURED + 4 && rod.ticks < POURED + 9, spills = rod.stage == Stage.SPILL && rod.ticks < 9;
        FluidStack fluid = drawn ? rod.load : rod.poured;
        if (!(drawn || falls || spills) || fluid.isEmpty() || level.random.nextInt(3) == 0) return;
        Vec3 out = rod.ahead(0), at = Vec3.atLowerCornerOf(this.pylon.pos()).add(spills ? rod.tip(0) : rod.mouth(0).add(out.scale(0.05)));
        level.addParticle(new Droplet(fluid.getFluid()), at.x + (level.random.nextDouble() - 0.5) * 0.3, at.y, at.z + (level.random.nextDouble() - 0.5) * 0.3,
                out.x * 0.06 + (level.random.nextDouble() - 0.5) * 0.08, spills ? 0 : 0.08 + level.random.nextDouble() * 0.06, out.z * 0.06 + (level.random.nextDouble() - 0.5) * 0.08);
    }

    @Override
    public AABB extent() {
        AABB box = new AABB(0, 0, 0, 1, 1, 1);
        for (Rod rod : this.rods) box = box.minmax(new AABB(rod.from, rod.from)).minmax(new AABB(rod.goal(1), rod.goal(1)));
        return box.inflate(1.5);
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(PIPES, this.pipes.save());
        tag.put(FROM, Pipework.save(this.origin == null ? this.pylon.pos() : this.origin));
        ListTag loads = new ListTag(), habits = new ListTag();
        for (Rod rod : this.rods) {
            if (rod.load.isEmpty()) continue;
            CompoundTag load = new CompoundTag();
            load.put(FLUID, rod.load.save(registries));
            load.putInt(ROUTE, rod.route);
            load.putBoolean(REACH, rod.far);
            loads.add(load);
        }
        for (Habit habit : this.habits) {
            CompoundTag one = new CompoundTag();
            one.put(PLACE, Pipework.save(habit.output));
            one.put(FLUID, habit.fluid.save(registries));
            one.putInt(SIDE, habit.side.get3DDataValue());
            habits.add(one);
        }
        tag.put(LOADS, loads);
        tag.put(HABITS, habits);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.pipes = Pipework.load(tag.getList(PIPES, Tag.TAG_COMPOUND));
        this.origin = Pipework.load(tag.getIntArray(FROM));
        Level level = this.pylon.level();
        // Clients see what the rods hold in another way.
        if (level != null && level.isClientSide) return;
        ListTag loads = tag.getList(LOADS, Tag.TAG_COMPOUND), habits = tag.getList(HABITS, Tag.TAG_COMPOUND);
        for (int i = 0; i < RODS; i++) {
            CompoundTag load = loads.getCompound(i);
            this.rods[i].load = FluidStack.parseOptional(registries, load.getCompound(FLUID));
            this.rods[i].route = load.getInt(ROUTE);
            this.rods[i].far = load.getBoolean(REACH);
        }
        this.habits.clear();
        for (int i = 0; i < habits.size(); i++) {
            CompoundTag one = habits.getCompound(i);
            BlockPos place = Pipework.load(one.getIntArray(PLACE));
            FluidStack fluid = FluidStack.parseOptional(registries, one.getCompound(FLUID));
            if (place != null && !fluid.isEmpty()) this.habits.add(new Habit(place, fluid, Direction.from3DDataValue(one.getInt(SIDE))));
        }
    }

    @Override
    public String toString() {
        return "Cupbearers" + Arrays.stream(this.rods).map(rod -> rod.stage + " " + rod.aim + " " + rod.place + " " + rod.load).toList();
    }
}

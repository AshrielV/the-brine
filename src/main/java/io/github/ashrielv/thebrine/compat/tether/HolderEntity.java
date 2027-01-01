package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.api.ShipHolder;
import io.github.ashrielv.thebrine.api.Tunable;
import io.github.ashrielv.thebrine.compat.Dial;
import io.github.ashrielv.thebrine.compat.RedstoneInput;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.hood.CagedPipe;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import io.github.ashrielv.thebrine.compat.create.Goggles;

/** What a tether and a seeker have in common: a Flicker in a cage that holds a sub-level and turns it, and lets fluids through. */
public abstract class HolderEntity extends KineticBlockEntity implements BlockEntitySubLevelActor, IDisplayAssemblyExceptions, Tunable.Holder, ShipHolder {
    private static final String SOUL = "Soul", ID = "Id", RIG = "Rig", LINK = "Link", YAW = "Yaw", PITCH = "Pitch", REST = "Rest", MOOD = "Mood", PREY = "Prey", FLOW = "Flow", RISING = "Rising", WEIGHT = "Weight", HELD = "Held", BURSTS = "Bursts";
    /** What it takes to turn nothing at all, for each rpm. */
    private static final float IMPACT = 4;
    /** If what it holds is pushed away further than this, something is in its way, in radians. */
    private static final double STUCK = Math.toRadians(10);
    /** Ticks until it goes back to where it rests if there is nothing to do, how long one can see that a fluid goes through it, and how often it looks at what is around it. */
    private static final int LINGER = 60, FLOWING = 12, PACE = 20;
    /** How much of the way through it a fluid gets in a tick. */
    private static final float SPEED = 0.14F;
    /** Degrees per tick: for each rpm, and in any case. */
    private static final double PER_RPM = 1 / 24.0, SLOWEST = 0.5, FASTEST = 8;
    private static final Map<Level, Map<UUID, HolderEntity>> ALL = new WeakHashMap<>();

    /** How wide each of its arcs can be, in degrees. */
    private static final int WIDEST = 90;

    /** What it is up to, for those who look at it through goggles. */
    enum Mood implements StringRepresentable {
        EMPTY, BARE, RIGID, LOOSE, STILL, HOMING, FREE, STEERED, SEARCHING, BLOCKED, TURNING, AIMED, JAMMED, LOCKED, SPOILT;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** The signals at its four sides. */
    private final RedstoneInput[] inputs = Direction.Plane.HORIZONTAL.stream().sorted(Comparator.comparingInt(Direction::get2DDataValue)).map(side -> new RedstoneInput(() -> this.signal(side))).toArray(RedstoneInput[]::new);
    @Nullable
    private Soul soul;
    private UUID id = UUID.randomUUID();
    final Rig rig = new Rig();
    /** Where its link is. */
    @Nullable
    private BlockPos link;
    Swivel swivel = Swivel.UPRIGHT;
    Pose pose = Pose.HOME;
    /** The poses that it still has to go through, and where that leads. */
    Deque<Pose> way = new ArrayDeque<>();
    @Nullable
    Pose goal;
    @Nullable
    Clearance clearance;
    private long looked;
    final Hunt hunt = new Hunt();
    /** See {@link #grounds}, and when that was. */
    private Set<UUID> grounds = Set.of();
    private long stood = -1;
    private int lost;
    private float weight;
    /** Whether somebody has clicked it, and whether they want it to put back what it holds, or to take something. */
    private boolean clicked, back;
    /** Why that has not worked, for goggles. */
    @Nullable
    private AssemblyException failure;
    /** What clients know as well: whether it holds something, and how often it has taken something. */
    private boolean held;
    private int bursts;
    private Mood mood = Mood.EMPTY;
    @Nullable
    private Component prey;
    // Fluids.
    private final IFluidHandler up = new Passage(this::above, this::flow), down = new Passage(this::below, (some, there) -> this.flow(some, !there));
    private FluidStack flow = FluidStack.EMPTY;
    private int flowing;
    /** Whether it comes in at the base. */
    private boolean rising = true;
    // Only on clients.
    private float yaw, yawO, pitch, pitchO, reach, reachO;
    /** How far whatever flows through it has got, and how far the last of it has, from 0 to 1. */
    private float front, frontO, tail, tailO;
    private boolean seen, bursting;

    HolderEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // What makes them different

    /** Its sides towards which it may turn something, see {@link FieldOfFire}, or 0 as long as it should not do anything. */
    abstract int sides(ServerLevel level);

    /** What it does in this tick. That may set where it should turn. */
    abstract Mood think(ServerLevel level, ServerSubLevel ship, int sides, double speed);

    /** After it has turned. */
    abstract void finish(ServerLevel level, Mood mood);

    /** There is nothing to do for now. */
    abstract void rest();

    /** It is about to let go of what it holds. */
    abstract void letGo(ServerLevel level);

    /** Whether this link could be the one that belongs to it. */
    abstract boolean owns(ServerLevel level, LinkEntity link);

    /** What is at the end of all that it holds, or null. */
    @Nullable
    abstract Barrel barrel(ServerLevel level);

    /** The pylon of the prism there, or null. */
    @Nullable
    Pylon pylon(ServerLevel level) {
        Barrel barrel = this.barrel(level);
        return barrel == null ? null : barrel.pylon();
    }

    /** How far away from its pivot the nozzle of that can be. */
    abstract double arm(ServerLevel level);

    /** What somebody looks at who aims with that, or null. */
    @Nullable
    abstract Vec3 gaze(ServerLevel level);

    /** Whether that has got hold of something right now. */
    abstract boolean isGripping(ServerLevel level);

    /** How the names of all that it says start. */
    abstract String key();

    // Finding it

    UUID id() {
        return this.id;
    }

    @Nullable
    static HolderEntity find(ServerLevel level, UUID id) {
        HolderEntity tether = ALL.getOrDefault(level, Map.of()).get(id);
        return tether == null || tether.isRemoved() || tether.level != level ? null : tether;
    }

    /** The one that holds this sub-level, or null if it is free. */
    @Nullable
    static HolderEntity holder(ServerLevel level, UUID ship) {
        for (HolderEntity tether : ALL.getOrDefault(level, Map.of()).values()) if (!tether.isRemoved() && tether.level == level && ship.equals(tether.rig.ship())) return tether;
        return null;
    }

    /** The seeker that turns this one, as it stands on what that holds, and as there is a link for it. */
    @Nullable
    SeekerEntity seeker(ServerLevel level) {
        ServerSubLevel home = Rig.home(level, this.worldPosition);
        return home != null && holder(level, home.getUniqueId()) instanceof SeekerEntity seeker && seeker.head(level) == this ? seeker : null;
    }

    /** This sub-level, and all that others hold which are on it. */
    static Set<SubLevel> tower(ServerLevel level, ServerSubLevel ship) {
        Set<SubLevel> all = new LinkedHashSet<>(Set.of(ship));
        for (boolean more = true; more; ) {
            more = false;
            for (HolderEntity tether : ALL.getOrDefault(level, Map.of()).values()) {
                if (tether.isRemoved() || tether.level != level || !tether.rig.holds()) continue;
                ServerSubLevel home = Rig.home(level, tether.worldPosition), held = home == null || !all.contains(home) ? null : tether.rig.ship(level);
                more |= held != null && all.add(held);
            }
        }
        return all;
    }

    /** All that belongs together with this sub-level, also what it stands on, no matter how many tethers there are in between. */
    static Set<SubLevel> fleet(ServerLevel level, ServerSubLevel ship) {
        Set<SubLevel> all = new HashSet<>(), climbed = new HashSet<>();
        for (ServerSubLevel next = ship; next != null && climbed.add(next); ) {
            all.addAll(SubLevelHelper.getConnectedChain(next));
            HolderEntity tether = holder(level, next.getUniqueId());
            next = tether == null ? null : Rig.home(level, tether.worldPosition);
        }
        return all;
    }

    /** The sub-level that this one is on, and if that is held by another one, also whatever that is on, and so on. */
    private Set<UUID> grounds(ServerLevel level) {
        if (this.stood == level.getGameTime()) return this.grounds;
        this.stood = level.getGameTime();
        this.grounds = new HashSet<>();
        for (ServerSubLevel home = Rig.home(level, this.worldPosition); home != null && this.grounds.add(home.getUniqueId()); ) {
            HolderEntity below = holder(level, home.getUniqueId());
            home = below == null ? null : Rig.home(level, below.worldPosition);
        }
        return this.grounds;
    }

    /** What all others on the same sub-level are after. A seeker and the tether that it turns belong together, so they may go for the same, and one follows the other. */
    List<Prey> taken(ServerLevel level) {
        Set<UUID> grounds = this.grounds(level);
        if (grounds.isEmpty()) return List.of();
        List<Prey> all = new ArrayList<>();
        for (HolderEntity other : ALL.getOrDefault(level, Map.of()).values()) {
            Prey prey = other.hunt.prey();
            if (other == this || prey == null || other.isRemoved() || other.level != level || other.soul == null || !other.rig.holds() || prey.isGone(level)) continue;
            Set<UUID> others = other.grounds(level);
            if (Collections.disjoint(grounds, others) || grounds.contains(other.rig.ship()) || others.contains(this.rig.ship())) continue;
            all.add(prey);
        }
        // The seeker has already chosen that for this one, and others have to do without it.
        SeekerEntity seeker = all.isEmpty() ? null : this.seeker(level);
        Prey own = seeker == null ? null : seeker.hunt.prey();
        if (own != null) all.removeIf(own::isSame);
        return all;
    }

    private void register(ServerLevel level) {
        Map<UUID, HolderEntity> all = ALL.computeIfAbsent(level, one -> new HashMap<>());
        HolderEntity other = all.get(this.id);
        if (other == this) return;
        if (other != null && !other.isRemoved() && level.getBlockEntity(other.worldPosition) == other) {
            // Somebody has made a copy of it. What it holds belongs to the other one.
            this.id = UUID.randomUUID();
            this.rig.forget();
            this.link = null;
            this.setChanged();
        }
        all.values().removeIf(HolderEntity::isRemoved);
        all.put(this.id, this);
    }

    /** How it is turned. Everything else in here is as if it was upright. */
    public Mount mount() {
        return BlazeTether.mount(this.getBlockState());
    }

    // Who is in there

    @Nullable
    public Soul soul() {
        return this.soul;
    }

    private void setSoul(@Nullable Soul soul) {
        this.soul = soul;
        if (!(this.level instanceof ServerLevel server)) return;
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeTether.OCCUPIED) != (soul != null)) server.setBlockAndUpdate(this.worldPosition, state.setValue(BlazeTether.OCCUPIED, soul != null));
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel server) {
            this.register(server);
            if (this.flowing > 0 && --this.flowing == 0) this.sendData();
            if (this.getBlockState().getValue(BlazeTether.OCCUPIED) != (this.soul != null)) this.setSoul(this.soul);
            this.work(server);
        } else if (this.level != null) this.watch(this.level);
    }

    private void work(ServerLevel level) {
        boolean clicked = this.clicked;
        this.clicked = false;
        if (this.soul == null) {
            this.tell(Mood.EMPTY, null);
            return;
        }
        if (clicked && this.back == this.rig.holds()) {
            if (this.back) this.giveBack(level);
            else this.take(level);
        }
        if (!this.rig.holds()) {
            this.setActive(level, false);
            this.rest();
            this.setWeight(0);
            this.tell(Mood.BARE, null);
            return;
        }
        // It may only not be loaded yet.
        if (!this.rig.check(level, this.worldPosition)) return;
        ServerSubLevel ship = this.rig.ship(level);
        if (ship == null) return;
        if ((level.getGameTime() + this.worldPosition.hashCode()) % PACE == 0) {
            Plumbing.open(level, this.rig.first(), this.mount().base());
            CagedPipe.look(level, this.rig.first());
        }
        this.weigh(level, ship);
        int sides = this.sides(level);
        double speed = Math.abs(this.getSpeed());
        boolean active = this.getBlockState().getValue(BlazeTether.ACTIVE);
        if (active != sides > 0 && (sides > 0 || this.isHome() || speed == 0)) this.setActive(level, sides > 0);
        this.goal = null;
        if (sides == 0) this.rest();
        Mood mood = this.think(level, ship, sides, speed);
        // After a while without anything to do it goes back to how it has been in the beginning.
        this.lost = this.goal != null ? 0 : this.lost + 1;
        if (this.goal == null && (mood != Mood.SEARCHING && mood != Mood.BLOCKED || this.lost > LINGER)) this.goal = this.swivel.home(this.pose);
        if (speed > 0 && this.getBlockState().getValue(BlazeTether.ACTIVE) && this.goal != null && this.turn(level, ship, speed)) mood = Mood.JAMMED;
        this.rig.hold(level, this.worldPosition, this.turned(this.pose));
        this.finish(level, mood);
    }

    boolean isHome() {
        return this.swivel.isHome(this.pose);
    }

    /** As the blocks around it see that. */
    Quaterniond turned(Pose pose) {
        Quaterniond own = new Quaterniond(this.mount().turn()).normalize();
        return new Quaterniond(own).mul(this.swivel.turn(pose)).mul(own.conjugate());
    }

    /** On both sides. */
    boolean isHolding() {
        return this.level != null && this.level.isClientSide ? this.held : this.rig.holds();
    }

    /** Somebody wants it to take what is on top of it, or to put that back. Returns whether there is anything to do. */
    public boolean click(boolean back) {
        if (this.level == null || this.soul == null) return false;
        if (back != this.isHolding() || !back && !Rig.hasLoad(this.level, this.worldPosition)) return false;
        this.clicked = !this.level.isClientSide;
        this.back = back;
        return true;
    }

    // For other mods

    @Override
    public boolean takeHold() {
        return this.level instanceof ServerLevel && this.click(false);
    }

    @Override
    public boolean letGo() {
        return this.level instanceof ServerLevel && this.click(true);
    }

    @Override
    @Nullable
    public UUID heldShip() {
        return this.rig.ship();
    }

    /** The Flicker needs a deep breath for that, and fire comes out of the cage. */
    private void take(ServerLevel level) {
        try {
            this.failure = null;
            if (!this.rig.take(level, this.worldPosition)) return;
            this.reset();
            this.bursts++;
            this.play(level, Content.FLICKER_AMBIENT.get(), 1, 0.95F + level.random.nextFloat() * 0.1F);
        } catch (AssemblyException e) {
            this.failure = e;
        }
        this.notifyUpdate();
    }

    private void giveBack(ServerLevel level) {
        if (this.rig.ship(level) == null) return;
        this.letGo(level);
        try {
            this.failure = null;
            this.rig.giveBack(level, this.worldPosition);
            this.link = null;
            this.reset();
        } catch (AssemblyException e) {
            this.failure = e;
        }
        this.notifyUpdate();
    }

    /** From now on it points to where it is. */
    private void reset() {
        this.pose = Pose.HOME;
        this.way.clear();
        this.clearance = null;
        this.hunt.clear();
    }

    @Override
    @Nullable
    public AssemblyException getLastAssemblyException() {
        return this.failure;
    }

    /** It is about to be gone. What it has held is a sub-level like any other from now on. */
    void setFree(ServerLevel level) {
        this.letGo(level);
        this.rig.setFree(level);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.rig.letGo();
        if (this.level != null && ALL.containsKey(this.level)) ALL.get(this.level).remove(this.id, this);
    }

    /** All of its four sides from which something powers the block itself, and not only whatever is next to it, and how much. Dust does not count, and neither does anything above or below it. */
    int signals(ServerLevel level) {
        int sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) sides |= FieldOfFire.bits(side, this.inputs[side.get2DDataValue()].get());
        return sides;
    }

    /** What comes in at one of them, as long as nobody else says what that is. */
    private int signal(Direction side) {
        if (this.level == null) return 0;
        Direction real = this.mount().way(side);
        BlockPos near = this.worldPosition.relative(real);
        return this.level.getBlockState(near).getBlock() instanceof RedStoneWireBlock ? 0 : this.level.getDirectSignal(near, real);
    }

    /** How wide it opens at each of its four sides, in degrees, by the names that these have while it stands upright. */
    @Override
    public List<Tunable> tunables() {
        List<Tunable> all = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            RedstoneInput input = this.inputs[side.get2DDataValue()];
            all.add(new Dial(TheBrine.id("tether_arc_" + side.getSerializedName()), 0, WIDEST, () -> WIDEST, null, input, () -> WIDEST * input.get() / (double) Tunable.STRONGEST, "\u00B0"));
        }
        return all;
    }

    private void setActive(ServerLevel level, boolean active) {
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeTether.ACTIVE) == active) return;
        switchToBlockState(level, this.worldPosition, state.setValue(BlazeTether.ACTIVE, active));
        this.play(level, active ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.4F, active ? 1.5F : 1.3F);
        this.play(level, active ? SoundEvents.CHAIN_PLACE : SoundEvents.CHAIN_BREAK, 0.8F, 0.8F);
    }

    void play(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        Vec3 at = SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    void tell(Mood mood, @Nullable Component prey) {
        boolean held = this.rig.holds();
        if (mood == this.mood && held == this.held && (prey == null ? this.prey == null : this.prey != null && prey.getString().equals(this.prey.getString()))) return;
        this.mood = mood;
        this.prey = prey;
        this.held = held;
        this.sendData();
    }

    Mood mood() {
        return this.mood;
    }

    // For display links, only on servers

    @Nullable
    Component target() {
        return this.prey;
    }

    /** How far away its target is, or -1. */
    double range(ServerLevel level) {
        Prey target = this.hunt.prey();
        return target == null ? -1 : target.at(level).distanceTo(SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition)));
    }

    /** What that prism does, or null. */
    @Nullable
    PrismPower power(ServerLevel level) {
        Barrel barrel = this.barrel(level);
        return barrel == null ? null : barrel.power();
    }

    /** In kpg, or 0 if it holds nothing. */
    float weight() {
        return this.weight;
    }

    // Turning

    /** Every now and then, whether anything around it, or on it, is different. */
    void look(ServerLevel level, ServerSubLevel ship) {
        long now = level.getGameTime();
        if (this.clearance != null) this.clearance.rest();
        if (this.clearance != null && now >= this.looked && now - this.looked < Math.max(PACE, this.clearance.size() / 500)) return;
        this.looked = now;
        Clearance fresh = new Clearance(level, this.worldPosition, this.mount(), this.swivel, this.hull(level, ship));
        if (fresh.isSame(this.clearance)) return;
        this.clearance = fresh;
        this.way.clear();
    }

    /** All of its blocks that something could run into, seen from the one right above the tether, and those of whatever others hold on there, as that is turned right now. */
    private List<Vec3> hull(ServerLevel level, ServerSubLevel ship) {
        List<Vec3> all = new ArrayList<>();
        Vec3 first = Vec3.atCenterOf(this.rig.first());
        for (SubLevel one : tower(level, ship)) {
            if (!(one instanceof ServerSubLevel part)) continue;
            for (BlockPos pos : Rig.hull(level, part)) {
                Vec3 at = Vec3.atCenterOf(pos);
                if (part != ship) {
                    at = ship.logicalPose().transformPositionInverse(part.logicalPose().transformPosition(at));
                    // Every little sway would be news otherwise.
                    at = new Vec3(Math.round(at.x * 4) / 4.0, Math.round(at.y * 4) / 4.0, Math.round(at.z * 4) / 4.0);
                }
                all.add(at.subtract(first));
            }
        }
        return all;
    }

    /** One step closer to where it should be. Returns whether something is in its way that it has not known of. */
    private boolean turn(ServerLevel level, ServerSubLevel ship, double speed) {
        if (this.rig.off(level, this.worldPosition, this.turned(this.pose)) > STUCK) return true;
        if (this.clearance == null) this.look(level, ship);
        Pose goal = this.goal;
        if (goal == null || this.clearance == null || this.swivel.distance(this.pose, goal) < 1.0E-5) return false;
        // As long as the end only moves a little, the way there stays the same.
        if (this.way.size() > 1 && this.swivel.distance(this.way.peekLast(), goal) < Math.toRadians(4)) {
            this.way.pollLast();
            this.way.addLast(goal);
        } else {
            Deque<Pose> way = this.clearance.way(this.pose, goal);
            if (way == null) {
                if (this.clearance.isTired()) return false;
                // It gets as close as it can.
                Pose next = this.swivel.step(this.pose, goal, Math.toRadians(5));
                if (!this.clearance.isClear(next)) return false;
                way = new ArrayDeque<>(List.of(goal));
            }
            this.way = way;
        }
        double left = Math.toRadians(Math.clamp(speed * PER_RPM, SLOWEST, FASTEST));
        while (left > 1.0E-6 && !this.way.isEmpty()) {
            Pose next = this.way.peek();
            double far = this.swivel.distance(this.pose, next);
            this.pose = this.swivel.step(this.pose, next, left);
            if (far > left) break;
            left -= far;
            this.way.poll();
        }
        this.setChanged();
        return false;
    }

    /** The heavier it is, the more it takes to turn it. */
    private void weigh(ServerLevel level, ServerSubLevel ship) {
        if ((level.getGameTime() + this.worldPosition.hashCode()) % PACE == 0) this.setWeight((float) tower(level, ship).stream().mapToDouble(Rig::mass).sum());
    }

    private void setWeight(float weight) {
        if (weight == this.weight || weight > 0 && Math.abs(weight - this.weight) <= Math.max(this.weight * 0.01, 0.01)) return;
        this.weight = weight;
        if (this.hasNetwork()) this.getOrCreateNetwork().updateStressFor(this, this.calculateStressApplied());
        this.sendData();
    }

    @Override
    public float calculateStressApplied() {
        this.lastStressApplied = (float) (IMPACT + this.weight * Config.TETHER_WEIGHT.get());
        return this.lastStressApplied;
    }

    // Its link

    /** Whether this block is on what it holds. */
    boolean carries(ServerLevel level, BlockPos pos) {
        return this.rig.isOn(level, pos);
    }

    /** There can only be one of them. Returns whether it is this one. */
    boolean accept(ServerLevel level, LinkEntity link) {
        if (this.link == null || !(level.getBlockEntity(this.link) instanceof LinkEntity other) || !this.owns(level, other)) {
            this.link = link.getBlockPos();
            this.setChanged();
        }
        return this.link.equals(link.getBlockPos());
    }

    @Nullable
    LinkEntity link(ServerLevel level) {
        return this.link != null && level.isLoaded(this.link) && level.getBlockEntity(this.link) instanceof LinkEntity link && link.isReady() && this.owns(level, link) ? link : null;
    }

    // Sub-levels

    @Override
    @Nullable
    public Iterable<SubLevel> sable$getConnectionDependencies() {
        ServerSubLevel ship = this.level instanceof ServerLevel server ? this.rig.ship(server) : null;
        return ship == null ? null : List.of(ship);
    }

    // Fluids

    /** At its bottom, and at its top for as long as it does not carry anything. */
    @Nullable
    IFluidHandler passage(@Nullable Direction side) {
        return side == this.mount().base() ? this.up : side == this.mount().top() ? this.down : null;
    }

    /** Where the block right above it is, no matter whether that is still a part of the same place, or null if that is not loaded. */
    @Nullable
    BlockPos next(ServerLevel level) {
        BlockPos above = this.rig.holds() ? this.rig.first() : BlazeTether.above(level, this.worldPosition);
        return this.rig.holds() && this.rig.ship(level) == null || !level.isLoaded(above) ? null : above;
    }

    /** The one that this block has been right above before it has become a part of a sub-level, or null. */
    @Nullable
    static HolderEntity under(ServerLevel level, BlockPos pos) {
        for (HolderEntity tether : ALL.getOrDefault(level, Map.of()).values()) if (!tether.isRemoved() && tether.level == level && tether.rig.holds() && tether.rig.first().equals(pos)) return tether;
        return null;
    }

    /** What is right above it. */
    @Nullable
    private IFluidHandler above() {
        if (!(this.level instanceof ServerLevel server)) return null;
        BlockPos above = this.next(server);
        if (above == null) return null;
        return Plumbing.at(server, above, this.mount().base());
    }

    @Nullable
    private IFluidHandler below() {
        Mount mount = this.mount();
        BlockPos below = this.worldPosition.relative(mount.base());
        return this.level instanceof ServerLevel server && server.isLoaded(below) ? Plumbing.at(server, below, mount.top()) : null;
    }

    private void flow(FluidStack some, boolean rising) {
        boolean news = this.flowing <= 0 || rising != this.rising || !FluidStack.isSameFluidSameComponents(some, this.flow);
        this.rising = rising;
        this.flowing = FLOWING;
        if (!news) return;
        this.flow = some.copyWithAmount(1);
        this.sendData();
    }

    // Looks

    void watch(Level level) {
        BlockState state = this.getBlockState();
        boolean active = state.getValue(BlazeTether.ACTIVE);
        this.reachO = this.reach;
        this.reach = this.seen ? Mth.approach(this.reach, active ? 1 : 0, 0.12F) : active ? 1 : 0;
        this.stream();
        this.seen = true;
        if (this.bursting) this.burst(level);
        this.yawO = this.yaw;
        this.pitchO = this.pitch;
        if (this.soul == null) return;
        Vec3 middle = SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
        Player near = level.getNearestPlayer(middle.x, middle.y, middle.z, 7, false);
        // Without anybody it looks over its panels.
        float yaw = state.getValue(BlazeTether.PANELS) == Direction.Axis.X ? 90 : 0, pitch = 0;
        if (near != null) {
            Vec3 way = this.mount().wayBack(SubLevels.turnInside(level, this.worldPosition, near.getEyePosition().subtract(middle)));
            yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
            pitch = Mth.clamp((float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -35, 25);
        }
        this.yaw += Mth.wrapDegrees(yaw - this.yaw) * 0.2F;
        this.pitch += (pitch - this.pitch) * 0.2F;
        RandomSource random = level.random;
        if (random.nextInt(active ? 5 : 12) == 0) {
            Vec3 at = this.mount().place(new Vec3(0.25 + random.nextDouble() * 0.5, 0.3 + random.nextDouble() * 0.35, 0.25 + random.nextDouble() * 0.5)).add(Vec3.atLowerCornerOf(this.worldPosition));
            level.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 0, 0.01, 0);
        }
        if (random.nextInt(200) == 0) level.playLocalSound(this.worldPosition, SoundEvents.BLAZE_BURN, SoundSource.BLOCKS, 0.25F, 1.3F + random.nextFloat() * 0.4F, false);
    }

    /** It comes in at one end, fills the cage, and once there is no more of it, the last of it goes out at the other end. */
    private void stream() {
        if (this.tail >= 1) this.front = this.tail = 0;
        if (!this.seen && this.flowing > 0) this.front = 1;
        this.frontO = this.front;
        this.tailO = this.tail;
        if (this.flowing <= 0 && this.front <= 0) return;
        this.front = Mth.approach(this.front, 1, SPEED);
        this.tail = Mth.approach(this.tail, this.flowing > 0 ? 0 : 1, SPEED);
    }

    /** Out of all four sides of the cage at once. */
    private void burst(Level level) {
        this.bursting = false;
        RandomSource random = level.random;
        Mount mount = this.mount();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal()), along = Vec3.atLowerCornerOf(side.getClockWise().getNormal());
            for (int i = 0; i < 10; i++) {
                double apart = random.nextDouble() - 0.5;
                Vec3 at = mount.place(new Vec3(0.5, 0.3 + random.nextDouble() * 0.4, 0.5).add(out.scale(0.36)).add(along.scale(apart * 0.55))).add(Vec3.atLowerCornerOf(this.worldPosition));
                // The fire itself always rises.
                Vec3 way = mount.way(out.scale(0.05 + random.nextDouble() * 0.13).add(along.scale(apart * 0.09))).add(0, random.nextDouble() * 0.05, 0);
                level.addParticle(i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, at.x, at.y, at.z, way.x, way.y, way.z);
            }
        }
    }

    /** How far its rods are out, from 0 to 1. */
    public float reach(float partialTick) {
        return Mth.lerp(partialTick, this.reachO, this.reach);
    }

    public float yaw(float partialTick) {
        return this.yawO + Mth.wrapDegrees(this.yaw - this.yawO) * partialTick;
    }

    public float pitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    /** What goes through it. */
    public FluidStack flow() {
        return this.flow;
    }

    /** Whether that goes from the base to the top. */
    public boolean isRising() {
        return this.rising;
    }

    /** How far that has got, from 0 to 1. */
    public float front(float partialTick) {
        return Mth.lerp(partialTick, this.frontO, this.front);
    }

    /** How far the last of it has got. */
    public float tail(float partialTick) {
        return Mth.lerp(partialTick, this.tailO, this.tail);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(0.25);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int before = tooltip.size();
        boolean good = this.mood == Mood.AIMED || this.mood == Mood.STEERED, bad = this.mood == Mood.JAMMED || this.mood == Mood.BLOCKED || this.mood == Mood.EMPTY || this.mood == Mood.STILL || this.mood == Mood.LOOSE || this.mood == Mood.SPOILT;
        CreateLang.builder().add(Component.translatable(this.key() + "title").withStyle(ChatFormatting.WHITE)).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable(this.key() + this.mood.getSerializedName()).withStyle(good ? ChatFormatting.GREEN : bad ? ChatFormatting.GOLD : ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        if (this.prey != null) CreateLang.builder().add(Component.translatable("the_brine.tether.prey", this.prey.copy().withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        if (this.weight > 0) CreateLang.builder().add(Component.translatable("the_brine.tether.weight", CreateLang.number(this.weight).component().withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        super.addToGoggleTooltip(tooltip, sneaking);
        Goggles.wrap(tooltip, before);
        return true;
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.soul != null) Soul.CODEC.encodeStart(NbtOps.INSTANCE, this.soul).ifSuccess(soul -> tag.put(SOUL, soul));
        tag.putFloat(WEIGHT, this.weight);
        AssemblyException.write(tag, registries, this.failure);
        tag.putUUID(ID, this.id);
        if (clientPacket) {
            tag.putBoolean(HELD, this.held);
            tag.putInt(BURSTS, this.bursts);
            tag.putInt(MOOD, this.mood.ordinal());
            if (this.prey != null) ComponentSerialization.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.prey).ifSuccess(name -> tag.put(PREY, name));
            if (this.flowing > 0) tag.put(FLOW, this.flow.saveOptional(registries));
            tag.putBoolean(RISING, this.rising);
            return;
        }
        CompoundTag rig = new CompoundTag();
        this.rig.save(rig);
        tag.put(RIG, rig);
        if (this.link != null) tag.put(LINK, NbtUtils.writeBlockPos(this.link));
        tag.putDouble(YAW, this.pose.yaw());
        tag.putDouble(PITCH, this.pose.pitch());
        tag.putInt(REST, Direction.getNearest(this.swivel.rest()).ordinal());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.soul = tag.contains(SOUL, Tag.TAG_COMPOUND) ? Soul.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(SOUL)).result().orElse(null) : null;
        this.weight = tag.getFloat(WEIGHT);
        this.failure = AssemblyException.read(tag, registries);
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
        if (clientPacket) {
            this.held = tag.getBoolean(HELD);
            int bursts = tag.getInt(BURSTS);
            if (this.seen && bursts != this.bursts) this.bursting = true;
            this.bursts = bursts;
            this.mood = Mood.values()[Math.clamp(tag.getInt(MOOD), 0, Mood.values().length - 1)];
            this.prey = tag.contains(PREY) ? ComponentSerialization.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get(PREY)).result().orElse(null) : null;
            this.flowing = tag.contains(FLOW) ? FLOWING : 0;
            this.rising = tag.getBoolean(RISING);
            // It is still there while the last of it goes out.
            if (this.flowing > 0) this.flow = FluidStack.parseOptional(registries, tag.getCompound(FLOW));
            return;
        }
        this.rig.load(tag.getCompound(RIG));
        this.link = NbtUtils.readBlockPos(tag, LINK).orElse(null);
        this.pose = new Pose(tag.getDouble(YAW), tag.getDouble(PITCH));
        this.swivel = tag.contains(REST) ? Swivel.of(Direction.values()[Math.clamp(tag.getInt(REST), 0, 5)]) : Swivel.UPRIGHT;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Soul soul = input.get(Content.SOUL.get());
        if (soul != null) this.setSoul(soul);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (this.soul != null) builder.set(Content.SOUL.get(), this.soul);
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        for (String key : new String[]{SOUL, ID, RIG, LINK, YAW, PITCH, REST, WEIGHT}) tag.remove(key);
    }
}

package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** What a tether does: it holds a turret, finds something for the prism on that, turns it there, and sets it off. */
public class TetherEntity extends KineticBlockEntity implements BlockEntitySubLevelActor, IDisplayAssemblyExceptions {
    /** So long the signal of a click lasts at least, in ticks. */
    private static final int CLICK = 2;
    private static final String SOUL = "Soul", ID = "Id", CONTROL = "Control", FIRE = "Fire", RIG = "Rig", LINK = "Link", YAW = "Yaw", PITCH = "Pitch", REST = "Rest", MOOD = "Mood", PREY = "Prey", PILOT = "Pilot", FLOW = "Flow", RISING = "Rising", WEIGHT = "Weight", HELD = "Held", OFFERED = "Offered", BURSTS = "Bursts";
    /** What it takes to turn nothing at all, for each rpm. */
    private static final float IMPACT = 4;
    /** Ticks until it goes back to where it rests if there is nothing to do, how long one can see that a fluid goes through it, and how often it looks at what is around it. */
    private static final int LINGER = 60, FLOWING = 12, PACE = 20;
    /** How much of the way through it a fluid gets in a tick. */
    private static final float SPEED = 0.14F;
    /** How far away somebody can be who aims with it, in blocks, and how far they see. */
    private static final double ARM = 8, VIEW = 128;
    /** Degrees per tick: for each rpm, and in any case. */
    private static final double PER_RPM = 1 / 24.0, SLOWEST = 0.5, FASTEST = 8;
    private static final Map<Level, Map<UUID, TetherEntity>> ALL = new WeakHashMap<>();
    /** Only for clients: what each of them has aimed with last. */
    private static final Map<UUID, WeakReference<TetherEntity>> PILOTS = new HashMap<>();

    /** What it is up to, for those who look at it through goggles. */
    enum Mood implements StringRepresentable {
        EMPTY, BARE, RIGID, LOOSE, STILL, HOMING, FREE, STEERED, SEARCHING, BLOCKED, TURNING, AIMED, JAMMED;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    @Nullable
    private Soul soul;
    private UUID id = UUID.randomUUID();
    private ControlMode control = ControlMode.AUTO;
    private FireMode fire = FireMode.AUTO;
    private final Rig rig = new Rig();
    /** Where the link is that is on the turret. */
    @Nullable
    private BlockPos link;
    private Swivel swivel = Swivel.UPRIGHT;
    private Pose pose = Pose.HOME;
    /** The poses that it still has to go through, and where that leads. */
    private Deque<Pose> way = new ArrayDeque<>();
    @Nullable
    private Pose goal;
    @Nullable
    private Clearance clearance;
    private long looked;
    private final Hunt hunt = new Hunt();
    private int lost;
    private boolean aimed;
    // Somebody who aims with it.
    @Nullable
    private UUID pilot;
    private boolean trigger;
    /** For how many more ticks a click counts, no matter how short it has been, and whether it is a new one. */
    private int pulse;
    private boolean pulled;
    private float weight;
    /** Whether somebody has clicked it, and whether they want it to put back what it holds, or to take something. */
    private boolean clicked, back;
    /** Why that has not worked, for goggles. */
    @Nullable
    private AssemblyException failure;
    /** What clients know as well: whether it holds something, whether it is up to somebody to aim with it right now, and how often it has taken something. */
    private boolean held, offered;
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

    public TetherEntity(BlockPos pos, BlockState state) {
        super(TetherParts.TETHER_ENTITY.get(), pos, state);
    }

    // Finding it

    UUID id() {
        return this.id;
    }

    @Nullable
    static TetherEntity find(ServerLevel level, UUID id) {
        TetherEntity tether = ALL.getOrDefault(level, Map.of()).get(id);
        return tether == null || tether.isRemoved() || tether.level != level ? null : tether;
    }

    /** The one that holds this sub-level, or null if it is free. */
    @Nullable
    static TetherEntity holder(ServerLevel level, UUID ship) {
        for (TetherEntity tether : ALL.getOrDefault(level, Map.of()).values()) if (!tether.isRemoved() && tether.level == level && ship.equals(tether.rig.ship())) return tether;
        return null;
    }

    private void register(ServerLevel level) {
        Map<UUID, TetherEntity> all = ALL.computeIfAbsent(level, one -> new HashMap<>());
        TetherEntity other = all.get(this.id);
        if (other == this) return;
        if (other != null && !other.isRemoved() && level.getBlockEntity(other.worldPosition) == other) {
            // Somebody has made a copy of it. What it holds belongs to the other one.
            this.id = UUID.randomUUID();
            this.rig.forget();
            this.link = null;
            this.setChanged();
        }
        all.values().removeIf(TetherEntity::isRemoved);
        all.put(this.id, this);
    }

    // The panels

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        Choice<ControlMode> control = new Choice<>(ControlMode.class, List.of(ControlMode.values()), Component.translatable("the_brine.tether.control"), this, new TetherSlot(true), false);
        control.withCallback(value -> this.control = control.get());
        behaviours.add(control);
        Choice<FireMode> fire = new Choice<>(FireMode.class, List.of(FireMode.values()), Component.translatable("the_brine.tether.fire"), this, new TetherSlot(false), true);
        fire.withCallback(value -> this.fire = fire.get());
        behaviours.add(fire);
    }

    @SuppressWarnings("unchecked")
    private void showSettings() {
        if (this.getBehaviour(Choice.TYPE) instanceof Choice<?> panel) ((Choice<ControlMode>) panel).set(this.control);
        if (this.getBehaviour(Choice.SECOND) instanceof Choice<?> panel) ((Choice<FireMode>) panel).set(this.fire);
    }

    /** On clients: the one that this player aims with, or null. */
    @Nullable
    public static TetherEntity steeredBy(Player player) {
        WeakReference<TetherEntity> last = PILOTS.get(player.getUUID());
        TetherEntity tether = last == null ? null : last.get();
        return tether == null || tether.isRemoved() || tether.level != player.level() || !player.getUUID().equals(tether.pilot) ? null : tether;
    }

    /** For tests and the like: as if somebody had chosen that. */
    public void choose(ControlMode control, FireMode fire) {
        this.control = control;
        this.fire = fire;
        this.showSettings();
        this.notifyUpdate();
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
            this.tell(Mood.EMPTY, null, false);
            return;
        }
        if (clicked && this.back == this.rig.holds()) {
            if (this.back) this.giveBack(level);
            else this.take(level);
        }
        if (!this.rig.holds()) {
            this.setActive(level, false);
            this.dismiss();
            this.setWeight(0);
            this.tell(Mood.BARE, null, false);
            return;
        }
        // It may only not be loaded yet.
        if (!this.rig.check(level, this.worldPosition)) return;
        ServerSubLevel ship = this.rig.ship(level);
        if (ship == null) return;
        if ((level.getGameTime() + this.worldPosition.hashCode()) % PACE == 0) Plumbing.open(level, this.rig.first(), this.mount().base());
        this.weigh(level);
        int sides = this.signals(level);
        LinkEntity link = this.link(level);
        Pylon pylon = link == null ? null : link.pylon();
        PrismPower power = pylon != null && pylon.power() instanceof PrismPower one ? one : null;
        double speed = Math.abs(this.getSpeed());
        boolean active = this.getBlockState().getValue(BlazeTether.ACTIVE), home = this.swivel.isHome(this.pose);
        if (active != sides > 0 && (sides > 0 || home || speed == 0)) this.setActive(level, sides > 0);
        this.goal = null;
        boolean fire = false, offered = false;
        Mood mood = sides == 0 ? home || speed == 0 ? Mood.RIGID : Mood.HOMING : link == null || power == null ? Mood.LOOSE : speed == 0 ? Mood.STILL : Mood.SEARCHING;
        if (sides == 0) {
            this.dismiss();
            this.hunt.clear();
        }
        Component prey = null;
        if (mood == Mood.SEARCHING) {
            Sight sight = Sight.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), pylon);
            // Another prism, which points somewhere else. It has to be straight for that.
            if (!sight.swivel().equals(this.swivel) && home) {
                this.swivel = sight.swivel();
                this.pose = Pose.HOME;
                this.way.clear();
                this.clearance = null;
            }
            if (!sight.swivel().equals(this.swivel)) mood = Mood.HOMING;
            else {
                this.look(level, ship);
                if (this.isSteered(link)) {
                    this.hunt.clear();
                    offered = true;
                    fire = this.follow(level, sight, ship, sides);
                    if (this.pulled && this.pilot(level) instanceof ServerPlayer player) this.explain(level, player, pylon, power);
                    this.pulled = false;
                    mood = this.pilot != null ? Mood.STEERED : Mood.FREE;
                } else {
                    this.dismiss();
                    fire = this.hunt(level, sight, ship, sides, link, power);
                    Prey target = this.hunt.prey();
                    prey = target == null ? null : target.name();
                    mood = target != null || power.isBusy() && fire ? this.aimed ? Mood.AIMED : Mood.TURNING : this.hunt.isBlocked() ? Mood.BLOCKED : Mood.SEARCHING;
                }
            }
        }
        // After a while without anything to do it goes back to how it has been in the beginning.
        this.lost = this.goal != null ? 0 : this.lost + 1;
        if (this.goal == null && (mood != Mood.SEARCHING && mood != Mood.BLOCKED || this.lost > LINGER)) this.goal = this.swivel.home(this.pose);
        if (speed > 0 && this.getBlockState().getValue(BlazeTether.ACTIVE) && this.goal != null && this.turn(level, ship, speed)) mood = Mood.JAMMED;
        this.rig.hold(level, this.worldPosition, this.turned());
        // The panel is about what it does by itself.
        if (link != null) link.setPowered(fire && (this.pilot != null || this.fire == FireMode.AUTO));
        this.tell(mood, prey, offered);
    }

    /** As the blocks around it see that. */
    private Quaterniond turned() {
        Quaterniond own = new Quaterniond(this.mount().turn()).normalize();
        return new Quaterniond(own).mul(this.swivel.turn(this.pose)).mul(own.conjugate());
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
        LinkEntity link = this.link(level);
        if (link != null) link.setPowered(false);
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
        LinkEntity link = this.link(level);
        if (link != null) link.setPowered(false);
        this.rig.setFree(level);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.rig.letGo();
        if (this.level != null && ALL.containsKey(this.level)) ALL.get(this.level).remove(this.id, this);
    }

    /** All of its four sides from which something powers the block itself, and not only whatever is next to it. Dust does not count, and neither does anything above or below it. */
    private int signals(ServerLevel level) {
        int sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction real = this.mount().way(side);
            BlockPos near = this.worldPosition.relative(real);
            if (level.getDirectSignal(near, real) > 0 && !(level.getBlockState(near).getBlock() instanceof RedStoneWireBlock)) sides |= FieldOfFire.bit(side);
        }
        return sides;
    }

    private void setActive(ServerLevel level, boolean active) {
        BlockState state = this.getBlockState();
        if (state.getValue(BlazeTether.ACTIVE) == active) return;
        switchToBlockState(level, this.worldPosition, state.setValue(BlazeTether.ACTIVE, active));
        this.play(level, active ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.4F, active ? 1.5F : 1.3F);
        this.play(level, active ? SoundEvents.CHAIN_PLACE : SoundEvents.CHAIN_BREAK, 0.8F, 0.8F);
    }

    private void play(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        Vec3 at = SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition));
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void tell(Mood mood, @Nullable Component prey, boolean offered) {
        boolean held = this.rig.holds();
        if (mood == this.mood && held == this.held && offered == this.offered && (prey == null ? this.prey == null : this.prey != null && prey.getString().equals(this.prey.getString()))) return;
        this.mood = mood;
        this.prey = prey;
        this.held = held;
        this.offered = offered;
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

    /** The pylon below the prism that it is tuned to. */
    @Nullable
    Pylon pylon(ServerLevel level) {
        LinkEntity link = this.rig.holds() ? this.link(level) : null;
        return link == null ? null : link.pylon();
    }

    /** Where its nozzle really points, or null without one. */
    @Nullable
    Vec3 bearing(ServerLevel level) {
        Pylon pylon = this.pylon(level);
        ServerSubLevel ship = this.rig.ship(level);
        return pylon == null || ship == null ? null : Sight.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), pylon).bearing(ship);
    }

    /** In kpg, or 0 if it holds nothing. */
    float weight() {
        return this.weight;
    }

    ControlMode control() {
        return this.control;
    }

    FireMode fire() {
        return this.fire;
    }

    // Turning

    /** Every now and then, whether anything around it, or on it, is different. */
    private void look(ServerLevel level, ServerSubLevel ship) {
        long now = level.getGameTime();
        if (this.clearance != null) this.clearance.rest();
        if (this.clearance != null && now >= this.looked && now - this.looked < Math.max(PACE, this.clearance.size() / 500)) return;
        this.looked = now;
        Clearance fresh = new Clearance(level, this.worldPosition, this.mount(), this.swivel, this.rig.hull(level, ship));
        if (fresh.isSame(this.clearance)) return;
        this.clearance = fresh;
        this.way.clear();
    }

    /** One step closer to where it should be. Returns whether something is in its way that it has not known of. */
    private boolean turn(ServerLevel level, ServerSubLevel ship, double speed) {
        if (this.rig.isStuck(level, this.worldPosition, this.turned())) return true;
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
    private void weigh(ServerLevel level) {
        if ((level.getGameTime() + this.worldPosition.hashCode()) % PACE == 0) this.setWeight((float) this.rig.mass(level));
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

    // By itself

    private boolean hunt(ServerLevel level, Sight sight, ServerSubLevel ship, int sides, LinkEntity link, PrismPower power) {
        // Whatever it has got hold of, it does not let go of that, as long as it may still point there.
        if (power.isBusy() && link.getBlockState().getValue(TetherLink.POWERED)) {
            Vec3 grip = power.grip(level);
            Pose pose = grip == null ? this.pose : sight.pose(grip, this.pose);
            if (pose != null && FieldOfFire.contains(sides, sight.aim(pose))) {
                this.goal = pose;
                this.aimed = true;
                return true;
            }
        }
        Quarry quarry = link.quarry();
        if (quarry == null || this.clearance == null) return false;
        Pose pose = this.hunt.tick(level, new Hunt.Look(sight, ship, sides, link.purpose(), quarry, link.sieve(), power, this.clearance, this.pose));
        this.goal = pose;
        Prey prey = this.hunt.prey();
        this.aimed = pose != null && prey != null && this.isAimed(sight, ship, prey, pose, prey.at(level).distanceTo(sight.pivot()));
        return this.aimed && power.isCharged(prey.isBoss());
    }

    /** Whether the turret really points there by now, and is not only on its way. */
    private boolean isAimed(Sight sight, ServerSubLevel ship, Prey prey, Pose pose, double distance) {
        // Once it is there it may be a bit further off.
        double most = Math.clamp(Math.atan2(prey.size(), distance), Math.toRadians(0.6), Math.toRadians(6)) * (this.aimed ? 1.8 : 1);
        return Math.acos(Math.clamp(sight.bearing(ship).dot(sight.real(sight.aim(pose))), -1, 1)) <= most;
    }

    // In somebody's hands

    /** Whether it has everything that it needs, and only waits for somebody who aims with it, or already follows them. */
    public boolean isOffered() {
        return this.offered;
    }

    /** Whether nobody but a player aims with it, either as somebody wants that, or as there is no other way. */
    private boolean isSteered(@Nullable LinkEntity link) {
        return link != null && (this.control == ControlMode.MANUAL || link.purpose().isNothing());
    }

    /** They take it over, or let go of it. */
    void steer(ServerPlayer player) {
        if (player.getUUID().equals(this.pilot)) {
            this.dismiss();
            return;
        }
        if (this.pilot != null && this.pilot(player.serverLevel()) != null) {
            player.displayClientMessage(Component.translatable("the_brine.tether.taken").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!this.offered) return;
        this.pilot = player.getUUID();
        this.trigger = false;
        this.pulse = 0;
        this.play(player.serverLevel(), SoundEvents.LEVER_CLICK, 0.6F, 1.2F);
        player.displayClientMessage(Component.translatable("the_brine.tether.steering"), true);
        this.sendData();
    }

    private void dismiss() {
        if (this.pilot == null) return;
        this.pilot = null;
        this.trigger = false;
        this.pulse = 0;
        this.sendData();
    }

    void setTrigger(Player player, boolean down) {
        if (!player.getUUID().equals(this.pilot)) return;
        if (down && !this.trigger) {
            this.pulse = CLICK;
            this.pulled = true;
        }
        this.trigger = down;
    }

    /** Tells whoever wants to fire why nothing comes out. */
    private void explain(ServerLevel level, ServerPlayer player, Pylon pylon, PrismPower power) {
        String why = !level.hasNeighborSignal(pylon.pos()) ? "asleep" : pylon.ascent().isAway() && !pylon.ascent().isThere() ? "rising" : power.isLoading() ? "loading" : null;
        if (why != null) player.displayClientMessage(Component.translatable("the_brine.tether." + why).withStyle(ChatFormatting.GOLD), true);
    }

    /** Null as soon as they are gone, or too far away, or sneak. */
    @Nullable
    private ServerPlayer pilot(ServerLevel level) {
        if (this.pilot == null || !(level.getPlayerByUUID(this.pilot) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || player.isShiftKeyDown()) return null;
        return player.getEyePosition().distanceTo(SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition))) > ARM ? null : player;
    }

    /** It points at whatever they look at. Returns whether they want to set it off. */
    private boolean follow(ServerLevel level, Sight sight, ServerSubLevel ship, int sides) {
        ServerPlayer player = this.pilot(level);
        if (player == null) {
            this.dismiss();
            return false;
        }
        boolean fire = this.trigger || this.pulse > 0;
        if (this.pulse > 0) this.pulse--;
        Vec3 real = Gaze.of(level, player, ship, VIEW), way = sight.wayTo(real, this.pose);
        if (way.lengthSqr() < 1.0E-4) return fire;
        Pose pose = sight.pose(real, this.pose);
        // Further than it may, it follows along the edge.
        if (pose == null || !FieldOfFire.contains(sides, sight.aim(pose))) pose = this.swivel.towards(FieldOfFire.clamp(sides, pose == null ? way : sight.aim(pose)), this.pose);
        this.goal = pose;
        return fire;
    }

    @Nullable
    UUID pilotId() {
        return this.pilot;
    }

    // Its link

    /** Whether this block is on what it holds. */
    boolean carries(ServerLevel level, BlockPos pos) {
        return this.rig.isOn(level, pos);
    }

    /** There can only be one of them. Returns whether it is this one. */
    boolean accept(ServerLevel level, LinkEntity link) {
        if (this.link == null || !(level.getBlockEntity(this.link) instanceof LinkEntity other) || !this.id.equals(other.tether()) || !this.carries(level, this.link)) {
            this.link = link.getBlockPos();
            this.setChanged();
        }
        return this.link.equals(link.getBlockPos());
    }

    @Nullable
    private LinkEntity link(ServerLevel level) {
        return this.link != null && level.isLoaded(this.link) && level.getBlockEntity(this.link) instanceof LinkEntity link && link.isTuned(this) && this.carries(level, this.link) ? link : null;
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

    /** Whatever is right above it, no matter whether that is still a part of the same place. */
    @Nullable
    private IFluidHandler above() {
        if (!(this.level instanceof ServerLevel server)) return null;
        BlockPos above = this.rig.holds() ? this.rig.first() : BlazeTether.above(server, this.worldPosition);
        if (this.rig.holds() && this.rig.ship(server) == null || !server.isLoaded(above)) return null;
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

    private void watch(Level level) {
        if (this.pilot != null) PILOTS.put(this.pilot, new WeakReference<>(this));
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
        boolean good = this.mood == Mood.AIMED || this.mood == Mood.STEERED, bad = this.mood == Mood.JAMMED || this.mood == Mood.BLOCKED || this.mood == Mood.EMPTY || this.mood == Mood.STILL || this.mood == Mood.LOOSE;
        CreateLang.builder().add(Component.translatable("the_brine.tether.title").withStyle(ChatFormatting.WHITE)).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("the_brine.tether." + this.mood.getSerializedName()).withStyle(good ? ChatFormatting.GREEN : bad ? ChatFormatting.GOLD : ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        if (this.prey != null) CreateLang.builder().add(Component.translatable("the_brine.tether.prey", this.prey.copy().withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        if (this.weight > 0) CreateLang.builder().add(Component.translatable("the_brine.tether.weight", CreateLang.number(this.weight).component().withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY)).forGoggles(tooltip, 1);
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.soul != null) Soul.CODEC.encodeStart(NbtOps.INSTANCE, this.soul).ifSuccess(soul -> tag.put(SOUL, soul));
        this.writeSettings(tag);
        tag.putFloat(WEIGHT, this.weight);
        AssemblyException.write(tag, registries, this.failure);
        if (clientPacket) {
            tag.putBoolean(HELD, this.held);
            tag.putBoolean(OFFERED, this.offered);
            tag.putInt(BURSTS, this.bursts);
            tag.putInt(MOOD, this.mood.ordinal());
            if (this.prey != null) ComponentSerialization.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.prey).ifSuccess(name -> tag.put(PREY, name));
            if (this.pilot != null) tag.putUUID(PILOT, this.pilot);
            if (this.flowing > 0) tag.put(FLOW, this.flow.saveOptional(registries));
            tag.putBoolean(RISING, this.rising);
            return;
        }
        tag.putUUID(ID, this.id);
        CompoundTag rig = new CompoundTag();
        this.rig.save(rig);
        tag.put(RIG, rig);
        if (this.link != null) tag.put(LINK, NbtUtils.writeBlockPos(this.link));
        tag.putDouble(YAW, this.pose.yaw());
        tag.putDouble(PITCH, this.pose.pitch());
        tag.putInt(REST, Direction.getNearest(this.swivel.rest()).ordinal());
    }

    private void writeSettings(CompoundTag tag) {
        tag.putString(CONTROL, this.control.name());
        tag.putString(FIRE, this.fire.name());
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        this.writeSettings(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.soul = tag.contains(SOUL, Tag.TAG_COMPOUND) ? Soul.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(SOUL)).result().orElse(null) : null;
        this.control = ControlMode.MANUAL.name().equals(tag.getString(CONTROL)) ? ControlMode.MANUAL : ControlMode.AUTO;
        this.fire = FireMode.NONE.name().equals(tag.getString(FIRE)) ? FireMode.NONE : FireMode.AUTO;
        this.showSettings();
        this.weight = tag.getFloat(WEIGHT);
        this.failure = AssemblyException.read(tag, registries);
        if (clientPacket) {
            this.held = tag.getBoolean(HELD);
            this.offered = tag.getBoolean(OFFERED);
            int bursts = tag.getInt(BURSTS);
            if (this.seen && bursts != this.bursts) this.bursting = true;
            this.bursts = bursts;
            this.mood = Mood.values()[Math.clamp(tag.getInt(MOOD), 0, Mood.values().length - 1)];
            this.prey = tag.contains(PREY) ? ComponentSerialization.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get(PREY)).result().orElse(null) : null;
            this.pilot = tag.hasUUID(PILOT) ? tag.getUUID(PILOT) : null;
            this.flowing = tag.contains(FLOW) ? FLOWING : 0;
            this.rising = tag.getBoolean(RISING);
            // It is still there while the last of it goes out.
            if (this.flowing > 0) this.flow = FluidStack.parseOptional(registries, tag.getCompound(FLOW));
            return;
        }
        if (tag.hasUUID(ID)) this.id = tag.getUUID(ID);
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

package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Joint;
import io.github.ashrielv.thebrine.compat.Pull;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Its rods become one heavy anchor that flies off until it hits something, and sticks to that. From then on the link between the two pushes and pulls so that they stay just as far away from each other as they should,
 * which matters if one of them is on a sub-level of Sable. The anchor slides along whatever it sticks to, as far as the signals allow:
 * with one from a single side only within the plane through that side and the nozzle, with one from all four sides not at all, and otherwise just as it likes.
 */
public final class NickelTether extends PrismPower {
    private static final String ANCHOR = "Anchor", BLOCK = "Block", AT = "At", NORMAL = "Normal", LOADS = "Loads", RAILS = "Rails", SIDES = "Sides", OWN = "Own", WISH = "Wish";
    public static final int RANGE = 64, FUELED_RANGE = 128;
    /** In ticks: how long the rods need to become one, how long that one needs back, and how long it waits if there was nothing to hold on to. */
    public static final int GATHER = 10, BACK = 12;
    private static final int WAIT = 20;
    /** How many blocks it flies in a tick, how far it slides at most, and how high a step it takes on its way. */
    private static final double FLIGHT = 2.5, SLIDE = 4, STEP = 1.6;
    /** How fast it brings both of them to where they should be, in blocks per second: for each block that is missing, and at most. */
    private static final double HASTE = 3, FASTEST = 6, FUELED_FASTEST = 12;
    /** The same for the angle, in radians, and how many blocks away from the nozzle it can hold up as much as it can lift. */
    private static final double TURN_HASTE = 5, TURN_FASTEST = 2, LEVER = 16;
    /** How far the link may get longer than it can reach before it tears. */
    private static final double SLACK = 8;
    /** From which share of its force on it shows that it cannot take much more, and in how many steps. */
    private static final double WARNING = 0.75, FULL = 0.98;
    private static final int STEPS = 10;

    public enum Phase {
        /** Its rods are at home. */
        REST,
        /** They come together, and fly off. */
        OUT,
        HELD,
        BACK
    }

    private Phase phase = Phase.REST;
    private int wait, distance = RANGE;
    /** How far away from the nozzle it is while it flies. */
    private double reach;
    /** What it sticks to: a block, the place on it as the blocks there see it, and what is up from there. After it has let go, that is where it comes from. */
    private BlockPos block = BlockPos.ZERO;
    private Vec3 at = Vec3.ZERO, normal = new Vec3(0, 1, 0);
    /** It cannot move in any of these directions, as the blocks there see them. */
    private final List<Vec3> rails = new ArrayList<>();
    /** From which sides there was a signal when it got those. */
    private int railed = -1;
    /** A direction on the prism, as the blocks see it, and what it should be on the wall. The link is stiff, so that the prism always looks straight at the wall, except that it may turn the way in which the anchor slides. */
    private Vec3 own = new Vec3(1, 0, 0), wish = new Vec3(1, 0, 0);
    private double force;
    private boolean pulls;
    /** The link itself, then one for each of the two rails that keeps it from going sideways, and one that keeps it from turning. */
    private final Spring[] springs = {new Spring(), new Spring(), new Spring(), new Spring()};
    /** How close it is to giving way, from 0 for not at all to {@link #STEPS}. */
    private int strain;
    /** The same for comparators, but from the first bit of weight on. */
    private int reading;
    // Only on clients.
    private final Fade pull = new Fade(0.12F, 0), link = new Fade(0.15F, 0), strained = new Fade(0.1F, 0);
    private double reachO;

    /** One of the things that hold the prism where it should be. */
    private static final class Spring {
        /** The share of its force that it needs, in either direction, and how far away it has been from where it should be. */
        private double load, gap;
        /** The same share, no matter whether it gets anywhere with it. */
        private double weight;

        /** Whoever is on their way there may need all of it without any trouble. It is a strain only if that does not get them any closer. */
        void feel(double share, double gap) {
            boolean wins = Math.abs(gap) < Math.abs(this.gap) - 0.01;
            this.gap = gap;
            this.weight = Mth.lerp(0.2, this.weight, share);
            this.load = Mth.lerp(0.12, this.load, wins ? 0 : share);
        }

        void relax() {
            this.load = this.gap = this.weight = 0;
        }
    }

    public NickelTether(Pylon pylon) {
        super(pylon);
    }

    /** How far away the anchor may be. */
    private int range(boolean fueled) {
        return (fueled ? FUELED_RANGE : RANGE) * this.might();
    }

    /** How long the link should be, in blocks. */
    public void setDistance(int distance) {
        this.distance = distance;
    }

    @Override
    public boolean isBusy() {
        return this.phase == Phase.OUT || this.phase == Phase.HELD;
    }

    @Override
    @Nullable
    public Vec3 grip(ServerLevel level) {
        return this.phase == Phase.HELD ? SubLevels.outside(level, this.block, this.at) : null;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0);
        if (this.self(level, NickelBlaze.class, mouth) == null) return false;
        if (!this.isSignaled()) this.letGo(level);
        this.ticks++;
        switch (this.phase) {
            case REST -> {
                if (this.wait > 0) this.wait--;
                else if (this.isSignaled()) {
                    this.enter(Phase.OUT);
                    play(level, mouth, Content.NICKEL_CHARGE.get(), 1.2F, 0.7F);
                }
            }
            case OUT -> this.fly(level, mouth, this.range(fueled));
            case HELD -> {
                if (this.follow(level)) this.hold(level, mouth, fueled);
                else this.letGo(level);
            }
            case BACK -> {
                if (this.ticks >= BACK) this.enter(Phase.REST);
            }
        }
        return true;
    }

    private void enter(Phase phase) {
        this.phase = phase;
        this.ticks = 0;
        this.reach = this.reachO = 0;
        this.spread();
    }

    private void letGo(ServerLevel level) {
        if (this.phase == Phase.REST || this.phase == Phase.BACK) return;
        // Halfway there it is nowhere on anything.
        if (this.phase == Phase.OUT) this.stick(this.pos(), this.mouth().add(this.way().scale(this.reach)), this.way().scale(-1));
        play(level, SubLevels.outside(level, this.block, this.at), Content.NICKEL_RETRACT.get(), 1.4F, 0.7F);
        this.wait = this.isSignaled() ? WAIT : 0;
        this.enter(Phase.BACK);
    }

    private void stick(BlockPos block, Vec3 at, Vec3 normal) {
        this.block = block;
        this.at = at;
        this.normal = normal;
        this.railed = -1;
        this.force = 0;
        this.strain = this.reading = 0;
        for (Spring spring : this.springs) spring.relax();
    }

    private void fly(ServerLevel level, Vec3 mouth, int range) {
        if (this.ticks < GATHER) return;
        if (this.reach == 0) play(level, mouth, Content.NICKEL_REACH.get(), 1.6F, 0.6F);
        this.reach = Math.min(this.reach + FLIGHT, range);
        BlockHitResult hit = this.meet(level, mouth, this.reach);
        if (hit.getType() != HitResult.Type.MISS && !hit.isInside()) {
            // What has been hit is where the blocks see it.
            this.stick(hit.getBlockPos(), hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
            this.enter(Phase.HELD);
            play(level, SubLevels.outside(level, this.block, this.at), Content.PRISM_SNAP.get(), 2, 1);
        } else if (this.reach >= range) this.letGo(level);
    }

    // The anchor

    /** On both sides. It slides to where the nozzle points, as far as it may. Returns false if there is nothing to hold on to any more. */
    private boolean follow(Level level) {
        if (!level.isLoaded(this.block)) return false;
        if (!level.isClientSide) this.lay(level);
        Vec3 nozzle = SubLevels.inside(level, this.block, this.nozzle(level)), goal = this.goal(level, nozzle);
        if (goal != null) {
            Vec3 shift = this.slide(goal.subtract(this.at));
            double far = Math.min(shift.length(), SLIDE);
            int steps = Mth.ceil(far);
            if (far > 0.005) for (int i = 0; i < steps; i++) if (!this.seat(level, this.at.add(shift.normalize().scale(far / steps)))) break;
        }
        // Somebody may have taken away what it sticks to.
        return this.seat(level, this.at) || level.isClientSide;
    }

    /** Where the nozzle points on the plane that the anchor sticks to, or null if it does not. */
    @Nullable
    private Vec3 goal(Level level, Vec3 nozzle) {
        Vec3 way = SubLevels.turnInside(level, this.block, this.bearing(level));
        double toward = -way.dot(this.normal);
        return toward < 0.2 ? null : nozzle.add(way.scale(nozzle.subtract(this.at).dot(this.normal) / toward));
    }

    /** What the rails leave of this movement. */
    private Vec3 slide(Vec3 shift) {
        shift = shift.subtract(this.normal.scale(shift.dot(this.normal)));
        // Two of them leave nothing, no matter in which angle they are.
        if (this.rails.size() > 1) return Vec3.ZERO;
        for (Vec3 rail : this.rails) shift = shift.subtract(rail.scale(shift.dot(rail)));
        return shift;
    }

    private boolean seat(Level level, Vec3 at) {
        BlockHitResult hit = touch(level, at.add(this.normal.scale(STEP)), at.subtract(this.normal.scale(STEP)));
        if (hit == null || hit.isInside()) return false;
        this.block = hit.getBlockPos();
        this.at = hit.getLocation();
        return true;
    }

    /** Signals from other sides than before mean other rails. Those stay where they are on the wall, even if the prism turns. */
    private void lay(Level level) {
        List<Direction> sides = new ArrayList<>();
        int bits = 0;
        for (Direction side : Direction.values()) if (this.isSignaledFrom(side)) {
            sides.add(side);
            bits |= 1 << side.ordinal();
        }
        if (bits == this.railed) return;
        this.railed = bits;
        this.rails.clear();
        for (int i = 1; i < this.springs.length; i++) this.springs[i].relax();
        this.spread();
        Vec3 way = this.way();
        Direction side = Stream.concat(sides.stream(), Arrays.stream(Direction.values())).filter(one -> Math.abs(way.dot(Vec3.atLowerCornerOf(one.getNormal()))) < 0.5).findFirst().orElseThrow();
        // It may hang down from the link by now. Halfway between the two is a direction that does not care how far.
        Vec3 link = SubLevels.outside(level, this.block, this.at).subtract(this.nozzle(level)), half = this.bearing(level).add(link.length() < 0.05 ? Vec3.ZERO : link.normalize());
        this.own = way.cross(Vec3.atLowerCornerOf(side.getNormal()));
        this.wish = this.flat(SubLevels.turnInside(level, this.block, half.cross(this.turned(level, Vec3.atLowerCornerOf(side.getNormal())))));
        if (this.wish.length() < 0.1) this.wish = this.flat(SubLevels.turnInside(level, this.block, this.turned(level, this.own)));
        // It looks along the wall.
        if (this.wish.length() < 0.1) this.wish = this.flat(new Vec3(this.normal.y, this.normal.z, this.normal.x));
        this.wish = this.wish.normalize();
        if (sides.size() != 1 && sides.size() != 4 || sides.stream().allMatch(one -> Math.abs(way.dot(Vec3.atLowerCornerOf(one.getNormal()))) > 0.5)) return;
        this.rails.add(this.wish);
        if (sides.size() == 4) this.rails.add(this.other());
    }

    /** What the wall leaves of this direction. */
    private Vec3 flat(Vec3 way) {
        return way.subtract(this.normal.scale(way.dot(this.normal)));
    }

    /** The other direction on the wall. */
    private Vec3 other() {
        return this.normal.scale(-1).cross(this.wish);
    }

    /** Where this direction of the prism really points. */
    private Vec3 turned(Level level, Vec3 way) {
        return SubLevels.outside(level, this.pos(), this.mouth().add(way)).subtract(this.nozzle(level));
    }

    // The link

    private void hold(ServerLevel level, Vec3 mouth, boolean fueled) {
        double most = (fueled ? Config.PRISM_TETHER_FUELED : Config.PRISM_TETHER).get() * this.might(), fastest = fueled ? FUELED_FASTEST : FASTEST;
        Pull.Spot nozzle = new Pull.Spot(this.pos(), this.mouth());
        Vec3 there = SubLevels.outside(level, this.block, this.at), line = mouth.subtract(there);
        double length = line.length();
        double over = (length - this.range(fueled)) / SLACK;
        if (over > 1) {
            this.letGo(level);
            return;
        }
        double torque = most * LEVER;
        Vec3 link = length < 0.05 ? this.aim(level).scale(-1) : line.scale(1 / length), here = SubLevels.inside(level, this.block, mouth);
        List<Joint.Drive> pushes = new ArrayList<>(), turns = new ArrayList<>();
        pushes.add(new Joint.Drive(link, Math.clamp((this.distance - length) * HASTE, -fastest, fastest)));
        // A rail does not let the prism go sideways.
        for (Vec3 rail : this.rails) pushes.add(new Joint.Drive(this.onWall(level, there, rail), Math.clamp(here.subtract(this.at).dot(rail) * -HASTE, -fastest, fastest)));
        // It does not let it turn away either, and it never twists.
        Vec3 one = this.turned(level, this.own), wish = this.onWall(level, there, this.wish);
        Vec3 astray = Joint.astray(one, this.turned(level, this.way().cross(this.own)), wish, this.onWall(level, there, this.other()), this.rails.size());
        Vec3 spin = astray.length() * TURN_HASTE > TURN_FASTEST ? astray.normalize().scale(TURN_FASTEST) : astray.scale(TURN_HASTE);
        Vec3 out = this.onWall(level, there, this.normal);
        List<Vec3> axes = switch (this.rails.size()) {
            case 0 -> List.of(this.bearing(level).subtract(out));
            case 1 -> List.of(out, out.cross(wish));
            default -> List.of(out, wish, out.cross(wish));
        };
        // Exactly backwards nobody knows which way it is twisted.
        for (Vec3 axis : axes) if (axis.length() > 0.2) turns.add(new Joint.Drive(axis.normalize(), spin.dot(axis.normalize())));
        double[] needs = Joint.hold(level, nozzle, new Pull.Spot(this.block, this.at), pushes, turns, most, torque);
        // It trembles a little as soon as it is where it should be.
        this.force = Mth.lerp(0.2, this.force, needs[0] * most);
        this.springs[0].feel(needs[0], this.distance - length);
        if (Math.abs(this.force) > most * 0.01 && this.force < 0 != this.pulls) {
            this.pulls = this.force < 0;
            this.spread();
        }
        for (int i = 1; i < pushes.size(); i++) this.springs[i].feel(needs[i], here.subtract(this.at).dot(this.rails.get(i - 1)));
        double turn = 0;
        for (int i = pushes.size(); i < needs.length; i++) turn += needs[i] * needs[i];
        this.springs[3].feel(Math.sqrt(turn), astray.length());
        this.warn(over);
        this.measure(over);
        // Clients let it slide themselves, but should not get lost.
        if (this.ticks % 20 == 0) this.spread();
    }

    /** Where a direction on the wall really points. */
    private Vec3 onWall(ServerLevel level, Vec3 there, Vec3 way) {
        return SubLevels.outside(level, this.block, this.at.add(way)).subtract(there);
    }

    /** @param over how much longer than it can reach the link is by now, from 0 to 1 */
    private void warn(double over) {
        double load = 0;
        for (Spring spring : this.springs) load = Math.max(load, Math.abs(spring.load));
        // Numbers are not numbers any more if somebody has set the force to 0.
        int strain = (int) Math.round(STEPS * Math.clamp(Double.isFinite(load) ? Math.max((load - WARNING) / (FULL - WARNING), over) : over, 0, 1));
        // It may go back and forth between two of them.
        if (strain == this.strain || Math.abs(strain - this.strain) == 1 && strain != 0 && strain != STEPS) return;
        this.strain = strain;
        this.spread();
    }

    /** Small loads get most of the steps: 4 for a twentieth of what it can take, 12 for half of it, and only three more from there to the end. */
    private void measure(double over) {
        double most = over;
        for (Spring spring : this.springs) most = Math.max(most, Math.abs(spring.weight) / FULL);
        double exact = Double.isFinite(most) ? 3 * Math.log(1 + 31 * Math.clamp(most, 0, 1)) / Math.log(2) : 0;
        // It should not go back and forth between two of them.
        if (exact >= this.reading + 1 || exact < this.reading - 0.2) this.reading = (int) (exact + 1.0E-6);
    }

    @Override
    public int reading() {
        return this.phase == Phase.HELD ? this.reading : 0;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.letGo(level);
        if (this.phase != Phase.BACK) return false;
        if (++this.ticks < BACK && free) return true;
        this.enter(Phase.REST);
        return false;
    }

    // Looks

    @Override
    protected List<Hum> hums(Level level, boolean fueled) {
        if (this.phase != Phase.HELD) return List.of();
        Vec3 from = this.nozzle(level), to = SubLevels.outside(level, this.block, this.at);
        Hum hum = new Hum(Content.PRISM_MAGNET.get(), fueled ? 1.3F : 0.9F, from, to);
        return this.strain == 0 ? List.of(hum) : List.of(hum, new Hum(Content.PRISM_STRAIN.get(), 0.35F + 0.95F * this.strain / STEPS, from, to));
    }

    /** From 0 to 1, how close it is to giving way. */
    public float strain() {
        return this.strain / (float) STEPS;
    }

    public float strain(float partialTick) {
        return this.strained.get(partialTick);
    }

    public Phase phase() {
        return this.phase;
    }

    /** Where the anchor sticks, or null if it does not. */
    @Nullable
    public Pull.Spot anchor() {
        return this.phase == Phase.HELD ? new Pull.Spot(this.block, this.at) : null;
    }

    public boolean pulls() {
        return this.pulls;
    }

    public int rails() {
        return this.rails.size();
    }

    /** From 0 if it pushes to 1 if it pulls. */
    public float pull(float partialTick) {
        return this.pull.get(partialTick);
    }

    /** How strong the link looks, from 0 to 1. */
    public float link(float partialTick) {
        return this.link.get(partialTick);
    }

    /** In ticks, since the phase has begun. */
    public float since(float partialTick) {
        return this.ticks + partialTick;
    }

    /** From a real place, or rather one as the blocks there see it, to the corner of the pylon, in this frame. */
    private Vec3 shown(Level level, BlockPos block, Vec3 at, float partialTick) {
        return SubLevels.insideShown(level, this.pos(), SubLevels.outsideShown(level, block, at, partialTick), partialTick).subtract(Vec3.atLowerCornerOf(this.pos()));
    }

    /** Where the anchor touches something, seen from the corner of the pylon. */
    public Vec3 tip(Level level, float partialTick) {
        Vec3 nozzle = this.place(MUZZLE);
        return switch (this.phase) {
            case REST -> nozzle;
            case OUT -> nozzle.add(this.way().scale(Mth.lerp(partialTick, this.reachO, this.reach)));
            case HELD -> this.shown(level, this.block, this.at, partialTick);
            case BACK -> {
                float back = Math.clamp((this.ticks + partialTick) / (BACK * 0.6F), 0, 1);
                yield this.shown(level, this.block, this.at, partialTick).lerp(nozzle, back * back);
            }
        };
    }

    /** What is up from there. */
    public Vec3 up(Level level, float partialTick) {
        return this.phase == Phase.HELD || this.phase == Phase.BACK ? this.shown(level, this.block, this.at.add(this.normal), partialTick).subtract(this.shown(level, this.block, this.at, partialTick)) : this.way().scale(-1);
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeEnum(this.phase);
        buffer.writeDouble(this.reach);
        buffer.writeBoolean(this.pulls);
        buffer.writeByte(this.strain);
        buffer.writeBlockPos(this.block);
        buffer.writeVec3(this.at);
        buffer.writeVec3(this.normal);
        buffer.writeCollection(this.rails, (to, rail) -> to.writeVec3(rail));
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        Phase phase = buffer.readEnum(Phase.class);
        double reach = buffer.readDouble();
        if (phase != this.phase) this.reachO = reach;
        this.phase = phase;
        this.reach = reach;
        this.pulls = buffer.readBoolean();
        this.strain = buffer.readByte();
        this.block = buffer.readBlockPos();
        this.at = buffer.readVec3();
        this.normal = buffer.readVec3();
        this.rails.clear();
        this.rails.addAll(buffer.readList(from -> from.readVec3()));
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.pull.tick(this.pulls ? 1 : 0);
        this.link.tick(this.phase == Phase.HELD ? 1 : this.phase == Phase.REST ? 0 : 0.6F);
        this.strained.tick(this.phase == Phase.HELD ? this.strain() : 0);
        Level level = this.pylonLevel();
        if (level == null) return;
        this.reachO = this.reach;
        if (this.phase != Phase.REST) this.ticks++;
        if (this.phase == Phase.OUT && this.ticks >= GATHER) {
            Vec3 mouth = this.nozzle(level);
            double far = Math.min(this.reach + FLIGHT, this.range(fueled));
            this.reach = Math.min(far, ray(level, mouth, this.bearing(level), far, ClipContext.Block.COLLIDER).getLocation().distanceTo(mouth));
        }
        if (this.phase == Phase.HELD) this.follow(level);
    }

    @Override
    public AABB extent() {
        return this.phase == Phase.REST ? super.extent() : this.mount().box(new AABB(-4, 0, -4, 5, 4 + this.range(true), 5));
    }

    // Saving

    private static ListTag list(Vec3 of) {
        ListTag list = new ListTag();
        for (double one : new double[]{of.x, of.y, of.z}) list.add(DoubleTag.valueOf(one));
        return list;
    }

    private static Vec3 vector(ListTag list) {
        return new Vec3(list.getDouble(0), list.getDouble(1), list.getDouble(2));
    }

    /** What hangs on it should not fall down as soon as somebody comes back. */
    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (this.phase != Phase.HELD) return;
        CompoundTag anchor = new CompoundTag();
        anchor.putLong(BLOCK, this.block.asLong());
        anchor.put(AT, list(this.at));
        anchor.put(NORMAL, list(this.normal));
        ListTag loads = new ListTag();
        for (Spring spring : this.springs) loads.add(DoubleTag.valueOf(spring.weight));
        anchor.put(LOADS, loads);
        ListTag rails = new ListTag();
        for (Vec3 rail : this.rails) rails.add(list(rail));
        anchor.put(RAILS, rails);
        anchor.putInt(SIDES, this.railed);
        anchor.put(OWN, list(this.own));
        anchor.put(WISH, list(this.wish));
        tag.put(ANCHOR, anchor);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(ANCHOR)) return;
        CompoundTag anchor = tag.getCompound(ANCHOR);
        this.stick(BlockPos.of(anchor.getLong(BLOCK)), vector(anchor.getList(AT, Tag.TAG_DOUBLE)), vector(anchor.getList(NORMAL, Tag.TAG_DOUBLE)));
        ListTag loads = anchor.getList(LOADS, Tag.TAG_DOUBLE);
        for (int i = 0; i < Math.min(loads.size(), this.springs.length); i++) this.springs[i].weight = loads.getDouble(i);
        this.measure(0);
        this.rails.clear();
        ListTag rails = anchor.getList(RAILS, Tag.TAG_LIST);
        for (int i = 0; i < rails.size(); i++) this.rails.add(vector(rails.getList(i)));
        // One from an older version does not know how it should be turned, and looks for that again.
        if (anchor.contains(WISH)) {
            this.railed = anchor.getInt(SIDES);
            this.own = vector(anchor.getList(OWN, Tag.TAG_DOUBLE));
            this.wish = vector(anchor.getList(WISH, Tag.TAG_DOUBLE));
        }
        this.phase = Phase.HELD;
        this.ticks = 0;
    }
}

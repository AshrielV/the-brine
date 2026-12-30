package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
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
import java.util.List;

/**
 * Its rods become one heavy anchor that flies off until it hits something, and sticks to that. From then on the link between the two pushes and pulls so that they stay just as far away from each other as they should,
 * which matters if one of them is on a sub-level of Sable. The anchor slides along whatever it sticks to, as far as the signals allow:
 * with one from a single side only within the plane through that side and the nozzle, with one from all four sides not at all, and otherwise just as it likes.
 */
public final class NickelTether extends PrismPower {
    private static final String ANCHOR = "Anchor", BLOCK = "Block", AT = "At", NORMAL = "Normal", RAILS = "Rails", SIDES = "Sides";
    public static final int RANGE = 64, FUELED_RANGE = 128;
    /** In ticks: how long the rods need to become one, how long that one needs back, and how long it waits if there was nothing to hold on to. */
    public static final int GATHER = 10, BACK = 12;
    private static final int WAIT = 20;
    /** How many blocks it flies in a tick, how far it slides at most, and how high a step it takes on its way. */
    private static final double FLIGHT = 2.5, SLIDE = 4, STEP = 1.6;
    /** How fast it brings both of them to where they should be, in blocks per second: for each block that is missing, and at most. */
    private static final double HASTE = 3, FASTEST = 6, FUELED_FASTEST = 12;
    /** How far the link may get longer than it can reach before it tears. */
    private static final double SLACK = 8;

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
    private double force;
    private boolean pulls;
    // Only on clients.
    private final Fade pull = new Fade(0.12F, 0), link = new Fade(0.15F, 0);
    private double reachO;

    public NickelTether(Pylon pylon) {
        super(pylon);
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
            case OUT -> this.fly(level, mouth, fueled ? FUELED_RANGE : RANGE);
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
        this.spread();
        if (sides.size() != 1 && sides.size() != 4) return;
        for (Direction side : sides) {
            Vec3 across = this.way().cross(Vec3.atLowerCornerOf(side.getNormal())), real = SubLevels.outside(level, this.pos(), this.mouth().add(across)).subtract(this.nozzle(level));
            Vec3 rail = SubLevels.turnInside(level, this.block, real);
            rail = rail.subtract(this.normal.scale(rail.dot(this.normal)));
            if (rail.length() < 0.1) continue;
            Vec3 one = rail.normalize();
            // The two of the same axis are one.
            if (this.rails.stream().noneMatch(other -> Math.abs(other.dot(one)) > 0.9)) this.rails.add(one);
        }
    }

    // The link

    private void hold(ServerLevel level, Vec3 mouth, boolean fueled) {
        double most = (fueled ? Config.PRISM_TETHER_FUELED : Config.PRISM_TETHER).get(), fastest = fueled ? FUELED_FASTEST : FASTEST;
        Pull.Spot nozzle = new Pull.Spot(this.pos(), this.mouth()), anchor = new Pull.Spot(this.block, this.at);
        Vec3 there = anchor.real(level), line = mouth.subtract(there);
        double length = line.length();
        if (length > (fueled ? FUELED_RANGE : RANGE) + SLACK) {
            this.letGo(level);
            return;
        }
        double push = Pull.hold(level, nozzle, anchor, length < 0.05 ? this.aim(level).scale(-1) : line.scale(1 / length), Math.clamp((this.distance - length) * HASTE, -fastest, fastest), most);
        // It trembles a little as soon as it is where it should be.
        this.force = Mth.lerp(0.2, this.force, push);
        if (Math.abs(this.force) > most * 0.01 && this.force < 0 != this.pulls) {
            this.pulls = this.force < 0;
            this.spread();
        }
        // A rail does not let the prism go sideways, and does not let it turn away either: both ends of the link stay on it.
        Vec3 here = SubLevels.inside(level, this.block, mouth), goal = this.goal(level, here);
        for (Vec3 rail : List.copyOf(this.rails)) {
            Vec3 side = SubLevels.outside(level, this.block, this.at.add(rail)).subtract(there);
            Pull.hold(level, nozzle, anchor, side, Math.clamp(here.subtract(this.at).dot(rail) * -HASTE, -fastest, fastest), most);
            if (goal == null) continue;
            Vec3 tip = SubLevels.inside(level, this.pos(), SubLevels.outside(level, this.block, goal));
            Pull.hold(level, new Pull.Spot(this.pos(), tip), anchor, side, Math.clamp(goal.subtract(this.at).dot(rail) * -HASTE, -fastest, fastest), most);
        }
        // Clients let it slide themselves, but should not get lost.
        if (this.ticks % 20 == 0) this.spread();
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
    protected Hum hum(Level level, boolean fueled) {
        return this.phase == Phase.HELD ? new Hum(Content.PRISM_MAGNET.get(), fueled ? 1.3F : 0.9F, this.nozzle(level), SubLevels.outside(level, this.block, this.at)) : null;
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
        Level level = this.pylonLevel();
        if (level == null) return;
        this.reachO = this.reach;
        if (this.phase != Phase.REST) this.ticks++;
        if (this.phase == Phase.OUT && this.ticks >= GATHER) {
            Vec3 mouth = this.nozzle(level);
            double far = Math.min(this.reach + FLIGHT, fueled ? FUELED_RANGE : RANGE);
            this.reach = Math.min(far, ray(level, mouth, this.bearing(level), far, ClipContext.Block.COLLIDER).getLocation().distanceTo(mouth));
        }
        if (this.phase == Phase.HELD) this.follow(level);
    }

    @Override
    public AABB extent() {
        return this.phase == Phase.REST ? super.extent() : this.mount().box(new AABB(-4, 0, -4, 5, 4 + FUELED_RANGE, 5));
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
        ListTag rails = new ListTag();
        for (Vec3 rail : this.rails) rails.add(list(rail));
        anchor.put(RAILS, rails);
        anchor.putInt(SIDES, this.railed);
        tag.put(ANCHOR, anchor);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(ANCHOR)) return;
        CompoundTag anchor = tag.getCompound(ANCHOR);
        this.stick(BlockPos.of(anchor.getLong(BLOCK)), vector(anchor.getList(AT, Tag.TAG_DOUBLE)), vector(anchor.getList(NORMAL, Tag.TAG_DOUBLE)));
        this.rails.clear();
        ListTag rails = anchor.getList(RAILS, Tag.TAG_LIST);
        for (int i = 0; i < rails.size(); i++) this.rails.add(vector(rails.getList(i)));
        this.railed = anchor.getInt(SIDES);
        this.phase = Phase.HELD;
        this.ticks = 0;
    }
}

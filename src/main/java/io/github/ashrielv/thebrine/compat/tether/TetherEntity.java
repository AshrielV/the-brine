package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.api.Turret;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What a tether does: it holds a turret, finds something for the prism on that, turns it there, and sets it off. */
public class TetherEntity extends HolderEntity implements Turret {
    /** So long the signal of a click lasts at least, in ticks. */
    private static final int CLICK = 2;
    private static final String CONTROL = "Control", FIRE = "Fire", PILOT = "Pilot", OFFERED = "Offered";
    /** How far away somebody can be who aims with it, in blocks, and how far they see. */
    private static final double ARM = 8, VIEW = 128;
    /** Only for clients: what each of them has aimed with last. */
    private static final Map<UUID, WeakReference<TetherEntity>> PILOTS = new HashMap<>();

    private ControlMode control = ControlMode.AUTO;
    private FireMode fire = FireMode.AUTO;
    /** Whether it is on target, and whether it would set off its prism now. */
    private boolean aimed, fires;
    // Somebody who aims with it.
    @Nullable
    private UUID pilot;
    private boolean trigger;
    /** For how many more ticks a click counts, no matter how short it has been, and whether it is a new one. */
    private int pulse;
    private boolean pulled;
    /** What they look at. */
    @Nullable
    private Vec3 gaze;
    /** Where another mod wants it to point, and whether it should fire there. */
    @Nullable
    private Vec3 order;
    private boolean orderedFire;
    /** What clients know as well: whether it is up to somebody to aim with it right now. */
    private boolean offered, offers;
    /** The one that a link at one of its sides belongs to, or null. */
    @Nullable
    private HelmEntity helm;

    public TetherEntity(BlockPos pos, BlockState state) {
        super(TetherParts.TETHER_ENTITY.get(), pos, state);
    }

    // The panels

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        Choice<ControlMode> control = new Choice<>(ControlMode.class, List.of(ControlMode.values()), Component.translatable("the_brine.tether.control"), this, new TetherSlot(TetherSlot.LEFT), false);
        control.withCallback(value -> this.control = control.get());
        behaviours.add(control);
        Choice<FireMode> fire = new Choice<>(FireMode.class, List.of(FireMode.values()), Component.translatable("the_brine.tether.fire"), this, new TetherSlot(TetherSlot.RIGHT), true);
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

    // Every tick

    @Override
    int sides(ServerLevel level) {
        int sides = this.signals(level);
        this.helm = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction real = this.mount().way(side);
            if (!(level.getBlockEntity(this.worldPosition.relative(real)) instanceof LinkEntity link) || link.helm() == null || link.getBlockState().getValue(TetherLink.FACING) != real) continue;
            // It counts as the strongest signal there is.
            sides |= FieldOfFire.bit(side);
            if (this.helm == null) this.helm = HelmEntity.find(level, link.helm());
        }
        return sides;
    }

    @Override
    Mood think(ServerLevel level, ServerSubLevel ship, int sides, double speed) {
        this.offers = this.fires = false;
        this.gaze = null;
        LinkEntity link = this.link(level);
        Barrel barrel = this.barrel(level);
        if (sides == 0) return this.isHome() || speed == 0 ? Mood.RIGID : Mood.HOMING;
        if (link == null || barrel == null || !barrel.isReady() || speed == 0) {
            this.hunt.clear();
            return link == null || barrel == null || !barrel.isReady() ? Mood.LOOSE : Mood.STILL;
        }
        PrismPower power = barrel.power();
        Nozzle sight = this.sight(level, barrel);
        // One that is locked to its axis, or not any more, only has to be level for that. For another prism, which points somewhere else, it has to be straight.
        boolean same = sight.swivel().rest().equals(this.swivel.rest()), flat = Math.abs(this.pose.pitch()) < 1.0E-4;
        if (!sight.swivel().equals(this.swivel) && (this.isHome() || same && flat)) {
            if (!same) this.pose = Pose.HOME;
            this.swivel = sight.swivel();
            this.way.clear();
            this.clearance = null;
        }
        if (!sight.swivel().equals(this.swivel)) {
            this.hunt.clear();
            if (same) this.goal = this.swivel.isUpright() ? Pose.HOME : new Pose(this.pose.yaw(), 0);
            return Mood.HOMING;
        }
        // It would have to tip over for anything.
        if (sight.rail() != null && this.swivel.isUpright()) {
            this.hunt.clear();
            return Mood.LOCKED;
        }
        this.look(level, ship);
        if (this.order != null) {
            this.hunt.clear();
            this.dismiss();
            this.gaze = this.order;
            this.point(sight, sides, this.order);
            this.fires = this.orderedFire;
            return Mood.STEERED;
        }
        if (this.isSteered(link)) {
            this.hunt.clear();
            this.offers = true;
            this.fires = this.follow(level, sight, ship, sides);
            if (this.pulled && power != null && this.pilot(level) instanceof ServerPlayer player) this.explain(level, player, power.pylon(), power);
            this.pulled = false;
            return this.gaze != null ? Mood.STEERED : Mood.FREE;
        }
        this.dismiss();
        this.fires = this.hunt(level, sight, ship, sides, link, barrel);
        return this.hunt.prey() != null || power != null && power.isBusy() && this.fires ? this.aimed ? Mood.AIMED : Mood.TURNING : this.hunt.isBlocked() ? Mood.BLOCKED : Mood.SEARCHING;
    }

    /** The panel of a seeker below it may lock it to its axis. */
    private Nozzle sight(ServerLevel level, Barrel barrel) {
        SeekerEntity seeker = this.seeker(level);
        Rail rail = seeker == null || !seeker.lock().holdsTether() ? null : seeker.isLocked(level) && seeker.mount().top().getAxis() == this.mount().top().getAxis() ? Rail.ALONE : Rail.LED;
        return Nozzle.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), barrel, rail);
    }

    /** What it points with, or null if there is nothing. */
    @Nullable
    Nozzle nozzle(ServerLevel level) {
        Barrel barrel = this.barrel(level);
        return barrel == null ? null : this.sight(level, barrel);
    }

    @Override
    void finish(ServerLevel level, Mood mood) {
        // The panel is about what it does by itself.
        LinkEntity link = this.link(level);
        if (link != null) link.setPowered(this.fires && (this.gaze != null || this.fire == FireMode.AUTO));
        Prey target = this.hunt.prey();
        this.tell(mood, target == null ? null : target.name());
        this.offer(this.offers);
    }

    private void offer(boolean offered) {
        if (offered == this.offered) return;
        this.offered = offered;
        this.sendData();
    }

    @Override
    void rest() {
        this.dismiss();
        this.gaze = null;
        this.hunt.clear();
        this.offer(false);
    }

    @Override
    void letGo(ServerLevel level) {
        LinkEntity link = this.link(level);
        if (link != null) link.setPowered(false);
    }

    /** It is on what this one holds. */
    @Override
    boolean owns(ServerLevel level, LinkEntity link) {
        return this.id().equals(link.tether()) && this.carries(level, link.getBlockPos());
    }

    @Override
    @Nullable
    Barrel barrel(ServerLevel level) {
        LinkEntity link = this.rig.holds() ? this.link(level) : null;
        return link == null ? null : link.barrel();
    }

    @Override
    double arm(ServerLevel level) {
        Barrel barrel = this.barrel(level);
        return barrel == null ? 0 : Nozzle.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), barrel).length();
    }

    @Override
    @Nullable
    Vec3 gaze(ServerLevel level) {
        return this.gaze;
    }

    @Override
    boolean isGripping(ServerLevel level) {
        LinkEntity link = this.link(level);
        PrismPower power = this.power(level);
        return link != null && power != null && power.isBusy() && link.getBlockState().getValue(TetherLink.POWERED);
    }

    @Override
    String key() {
        return "the_brine.tether.";
    }

    // For display links, only on servers

    /** Where its nozzle really points, or null without one. */
    @Nullable
    Vec3 bearing(ServerLevel level) {
        Barrel barrel = this.barrel(level);
        ServerSubLevel ship = this.rig.ship(level);
        return barrel == null || ship == null ? null : Nozzle.of(this.worldPosition, this.mount(), Rig.home(level, this.worldPosition), this.rig.first(), barrel).bearing(ship);
    }

    ControlMode control() {
        return this.control;
    }

    FireMode fire() {
        return this.fire;
    }

    // By itself

    private boolean hunt(ServerLevel level, Nozzle sight, ServerSubLevel ship, int sides, LinkEntity link, Barrel barrel) {
        PrismPower power = barrel.power();
        // Whatever it has got hold of, it does not let go of that, as long as it may still point there.
        if (power != null && power.isBusy() && link.getBlockState().getValue(TetherLink.POWERED)) {
            Vec3 grip = power.grip(level);
            Pose pose = grip == null ? this.pose : sight.pose(grip, this.pose);
            if (pose != null && (grip == null ? FieldOfFire.contains(sides, sight.aim(pose)) : sight.mayAim(sides, pose, grip))) {
                this.goal = pose;
                this.aimed = true;
                return true;
            }
        }
        Quarry quarry = link.quarry();
        if (quarry == null || this.clearance == null) return false;
        // Otherwise it would not hurt whoever has put it there, even with their own head in the link.
        if (power != null) power.mark(level, link.sieve().marked(level));
        Pose pose = this.hunt.tick(level, new Hunt.Look(sight, ship, tower(level, ship), sides, link.purpose(), quarry, link.sieve(), power, barrel.speed(), barrel.owner(), this.clearance, this.pose, this.taken(level), link.bans()));
        this.goal = pose;
        Prey prey = this.hunt.prey();
        this.aimed = pose != null && prey != null && this.isAimed(sight, ship, prey, pose, prey.at(level).distanceTo(sight.pivot()));
        return this.aimed && (power == null || power.isCharged(prey.isBoss()));
    }

    /** Whether the turret really points there by now, and is not only on its way. */
    private boolean isAimed(Nozzle sight, ServerSubLevel ship, Prey prey, Pose pose, double distance) {
        // Once it is there it may be a bit further off.
        double most = Math.clamp(Math.atan2(prey.size(), distance), Math.toRadians(0.6), Math.toRadians(6)) * (this.aimed ? 1.8 : 1);
        // If it has to stay level, it may be as close as it gets, and still have to wait for the seeker.
        Vec3 way = sight.rail() == null ? sight.aim(pose) : sight.wayTo(this.hunt.spot(), pose).normalize();
        return Math.acos(Math.clamp(sight.bearing(ship).dot(sight.real(way)), -1, 1)) <= most;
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
        String why = (pylon.isGuest() ? !pylon.ascent().isAway() : !level.hasNeighborSignal(pylon.pos())) ? "asleep" : pylon.ascent().isAway() && !pylon.ascent().isThere() ? "rising" : power.isLoading() ? "loading" : null;
        if (why != null) player.displayClientMessage(Component.translatable("the_brine.tether." + why).withStyle(ChatFormatting.GOLD), true);
    }

    /** Null as soon as they are gone, or too far away, or sneak. */
    @Nullable
    private ServerPlayer pilot(ServerLevel level) {
        if (this.pilot == null || !(level.getPlayerByUUID(this.pilot) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || player.isShiftKeyDown()) return null;
        return player.getEyePosition().distanceTo(SubLevels.outside(level, this.worldPosition, Vec3.atCenterOf(this.worldPosition))) > ARM ? null : player;
    }

    /** It points at whatever they look at. Returns whether they want to set it off. */
    private boolean follow(ServerLevel level, Nozzle sight, ServerSubLevel ship, int sides) {
        ServerPlayer player = this.pilot(level);
        boolean fire = this.trigger || this.pulse > 0;
        if (player == null) {
            this.dismiss();
            player = this.helm == null ? null : this.helm.ask(level);
            if (player == null) return false;
            fire = this.helm.fires();
        }
        if (this.pulse > 0) this.pulse--;
        Chase.crew(player, ship);
        this.gaze = Gaze.of(level, player, one -> one == ship || this.helm != null && holder(level, one.getUniqueId()) instanceof TetherEntity other && other.helm == this.helm, VIEW);
        this.point(sight, sides, this.gaze);
        return fire;
    }

    /** As far towards this real place as it may turn. */
    private void point(Nozzle sight, int sides, Vec3 real) {
        Vec3 way = sight.wayTo(real, this.pose);
        if (way.lengthSqr() < 1.0E-4) return;
        Pose pose = sight.pose(real, this.pose);
        // Further than it may, it follows along the edge.
        if (pose == null || !FieldOfFire.contains(sides, sight.aim(pose))) pose = this.swivel.towards(sight.clamp(sides, pose == null ? way : sight.aim(pose)), this.pose);
        this.goal = pose;
    }

    // For other mods

    @Override
    @Nullable
    public Vec3 aim() {
        return this.level instanceof ServerLevel server ? this.bearing(server) : null;
    }

    @Override
    public void aimAt(Vec3 place, boolean fire) {
        this.order = place;
        this.orderedFire = fire;
    }

    @Override
    public void aimFreely() {
        this.order = null;
        this.orderedFire = false;
    }

    @Override
    @Nullable
    public Vec3 aimedAt() {
        return this.order;
    }

    @Nullable
    UUID pilotId() {
        return this.pilot;
    }

    // Looks

    @Override
    void watch(Level level) {
        if (this.pilot != null) PILOTS.put(this.pilot, new WeakReference<>(this));
        super.watch(level);
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.writeSettings(tag);
        if (!clientPacket) return;
        tag.putBoolean(OFFERED, this.offered);
        if (this.pilot != null) tag.putUUID(PILOT, this.pilot);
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
        this.control = ControlMode.MANUAL.name().equals(tag.getString(CONTROL)) ? ControlMode.MANUAL : ControlMode.AUTO;
        this.fire = FireMode.NONE.name().equals(tag.getString(FIRE)) ? FireMode.NONE : FireMode.AUTO;
        this.showSettings();
        if (!clientPacket) return;
        this.offered = tag.getBoolean(OFFERED);
        this.pilot = tag.hasUUID(PILOT) ? tag.getUUID(PILOT) : null;
    }
}

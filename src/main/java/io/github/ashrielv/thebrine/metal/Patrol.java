package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Golems;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** A blaze of bronze. Mobs stay away from it, and if it is fueled, ten blazes of bone walk the route that somebody has chosen before they have put down its pylon. */
public final class Patrol extends CagedBlaze {
    /** How far away they are afraid of it. */
    public static final double RANGE = 24;
    public static final int GUARDS = 10;
    /** Ticks from one stroke of its rods to the next one, and when they meet. */
    public static final int PERIOD = 100, STRIKE = 14;
    /** How fast the whole patrol moves, in blocks per tick. */
    static final double PACE = 0.09;
    private static final Vec3 HEART = new Vec3(0.5, 0.9, 0.5);
    private static final String ROUTE = "Route", SHOWN = "Shown", FLAW = "Flaw", REPORT = "Report";
    private static final int SCARE = 10, FRIGHT = 30, RAISE = 8, REPLACE = 100, ASLEEP = 40;

    /** Why there is no patrol at all. What is wrong with the route comes first, since nothing else matters then. */
    public enum Trouble {NONE, NO_ROUTE, OPEN, AWAY, COVERED, NO_SIGNAL, NO_FUEL, PEACEFUL}

    /**
     * For whoever wants to know why some are missing.
     *
     * @param cramped where one has no room: after which point of the route, counted from 1, or 0
     * @param asleep  how many should be where nothing moves, as no player is near
     * @param fallen  how many will be back in a moment
     */
    public record Report(Trouble trouble, int guards, int blocked, int cramped, int asleep, int fallen) {
        static final Report NONE = new Report(Trouble.NO_ROUTE, 0, 0, 0, 0, 0);

        private int[] pack() {
            return new int[]{this.trouble.ordinal(), this.guards, this.blocked, this.cramped, this.asleep, this.fallen};
        }

        private static Report of(int[] packed) {
            if (packed.length != 6) return NONE;
            return new Report(Trouble.values()[Mth.clamp(packed[0], 0, Trouble.values().length - 1)], packed[1], packed[2], packed[3], packed[4], packed[5]);
        }
    }

    private enum Want {NOTHING, ROOM, PLAYERS}

    private Route route = Route.NONE;
    /** What is wrong with the route that somebody has chosen, if there is none now. */
    private Trouble flaw = Trouble.NO_ROUTE;
    private Report report = Report.NONE;
    private boolean active, everyone, raises;
    // Only on servers.
    private final BoneBlaze[] guards = new BoneBlaze[GUARDS];
    private final long[] vacant = new long[GUARDS];
    private final Want[] wants = new Want[GUARDS];
    private double walked;
    private long worked;
    // Only on clients.
    private float menace, menaceO, command, commandO;

    public Patrol(Pylon pylon) {
        super(pylon);
    }

    /** @param everyone whether animals and villagers are afraid as well, and not only monsters */
    public void setEveryone(boolean everyone) {
        this.everyone = everyone;
    }

    /** @param points seen from the pylon. If they do not lead back to where they begin, there is no route. */
    public void setRoute(List<BlockPos> points) {
        this.flaw = points.isEmpty() ? Trouble.NO_ROUTE : !Route.isRound(points) ? Trouble.OPEN : !points.stream().allMatch(point -> point.closerThan(BlockPos.ZERO, Route.FAR)) ? Trouble.AWAY : Trouble.NONE;
        this.route = this.flaw == Trouble.NONE ? new Route(List.copyOf(points)) : Route.NONE;
        this.pylon().setChanged();
    }

    public Route route() {
        return this.route;
    }

    /** Known on both sides. */
    public Report report() {
        return this.report;
    }

    private void tell(Trouble trouble) {
        Report report;
        if (!this.route.isEmpty() && trouble == Trouble.NONE) {
            int guards = 0, blocked = 0, cramped = 0, asleep = 0, fallen = 0;
            for (int i = 0; i < GUARDS; i++) {
                if (this.guards[i] != null) guards++;
                else if (this.wants[i] == Want.ROOM) {
                    if (blocked++ == 0) cramped = this.route.point(this.place(i));
                } else if (this.wants[i] == Want.PLAYERS) asleep++;
                else if (this.vacant[i] > 0) fallen++;
            }
            report = new Report(trouble, guards, blocked, cramped, asleep, fallen);
        } else report = new Report(this.route.isEmpty() ? this.flaw : trouble, 0, 0, 0, 0, 0);
        if (report.equals(this.report)) return;
        this.report = report;
        this.spread();
    }

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        this.route = new Route(this.route.points().stream().map(turned).toList());
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 heart = this.outside(level, this.place(HEART));
        Blaze self = this.self(level, Blaze.class, heart);
        if (self == null) return false;
        // They would be gone again at once.
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL, raises = fueled && !this.route.isEmpty() && !peaceful;
        if (!this.active || this.raises != raises) {
            if (!this.active) this.ticks = 0;
            else if (raises) play(level, heart, Content.BRONZE_CALL.get(), 1.4F, 1);
            this.active = true;
            this.raises = raises;
            this.spread();
        } else if (++this.ticks >= PERIOD) {
            this.ticks = 0;
            this.spread();
        }
        if (this.ticks == STRIKE) play(level, heart, Content.BRONZE_TOLL.get(), 0.5F, 1);
        this.worked = level.getGameTime();
        if ((this.worked + this.pos().hashCode()) % SCARE == 0) this.scare(level, self, heart);
        if (raises) this.lead(level);
        else this.dismiss();
        if (!raises || level.getGameTime() % RAISE == 0) this.tell(!fueled ? Trouble.NO_FUEL : peaceful ? Trouble.PEACEFUL : Trouble.NONE);
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.dismiss();
        if (this.active) {
            this.active = this.raises = false;
            this.ticks = -1;
            this.spread();
        }
        this.tell(free ? Trouble.NO_SIGNAL : Trouble.COVERED);
        return false;
    }

    @Override
    public void end(ServerLevel level) {
        this.dismiss();
    }

    private void scare(ServerLevel level, Blaze self, Vec3 heart) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(heart, heart).inflate(RANGE), mob -> mob.isAlive() && mob.distanceToSqr(heart) < RANGE * RANGE)) {
            if (Bond.protects(self, mob) || !this.everyone && !Turret.isHostile(mob) || mob.getControllingPassenger() instanceof Player) continue;
            Fear.shun(level, mob, heart, FRIGHT);
        }
    }

    /** The card of a golem takes the route along. */
    @Override
    public boolean use(Player player, InteractionHand hand) {
        return Golems.isCard(player.getItemInHand(hand)) && Golems.hand(player, player.getItemInHand(hand), this.route.points().stream().map(this.pos()::offset).toList());
    }

    // Its guards

    private void lead(ServerLevel level) {
        this.walked = Mth.positiveModulo(this.walked + PACE, this.route.length());
        for (int i = 0; i < GUARDS; i++) {
            if (this.guards[i] == null || this.guards[i].isAlive() && !this.guards[i].isRemoved() && this.guards[i].level() == level) continue;
            this.guards[i] = null;
            this.vacant[i] = level.getGameTime() + REPLACE;
        }
        if (level.getGameTime() % RAISE != 0) return;
        for (int i = 0; i < GUARDS; i++) {
            // It got to where nothing moves, and does not know that its place is somewhere else by now. Another one takes that.
            if (this.guards[i] == null || level.isPositionEntityTicking(this.guards[i].blockPosition()) || !level.isPositionEntityTicking(BlockPos.containing(this.spot(level, this.place(i))))) continue;
            this.guards[i].discard();
        }
        for (int i = 0; i < GUARDS; i++) if (this.guards[i] == null && this.vacant[i] <= level.getGameTime() && this.raise(level, i)) return;
    }

    /** Where this one should be by now, in blocks since the first point. */
    double place(BoneBlaze guard) {
        return this.place(Arrays.asList(this.guards).indexOf(guard));
    }

    private double place(int guard) {
        return Mth.positiveModulo(this.walked + this.route.length() * guard / GUARDS, this.route.length());
    }

    /** Whether the route is on a sub-level of Sable. */
    boolean isAboard(ServerLevel level) {
        return SubLevels.isOn(level, this.pos());
    }

    Vec3 aboard(ServerLevel level, Vec3 at) {
        return this.inside(level, at);
    }

    Vec3 ashore(ServerLevel level, Vec3 at) {
        return this.outside(level, at);
    }

    /** Where that is in the world. */
    Vec3 spot(ServerLevel level, double along) {
        return this.outside(level, this.route.spot(along));
    }

    double nearest(ServerLevel level, Vec3 at) {
        return this.route.nearest(this.inside(level, at));
    }

    /** Whether this one still has something to do here. Pylons that are not loaded any more have no guards either. */
    boolean commands(BoneBlaze guard) {
        return !this.route.isEmpty() && Math.abs(guard.level().getGameTime() - this.worked) < ASLEEP && Arrays.asList(this.guards).contains(guard);
    }

    public List<BoneBlaze> guards() {
        return Arrays.stream(this.guards).filter(guard -> guard != null).toList();
    }

    private boolean raise(ServerLevel level, int guard) {
        double along = this.place(guard);
        Vec3 at = this.spot(level, along);
        BlockPos pos = BlockPos.containing(at);
        this.wants[guard] = !level.isPositionEntityTicking(pos) ? Want.PLAYERS : !level.noCollision(AABB.ofSize(at.add(0, 1.05, 0), 0.6, 1.8, 0.6)) ? Want.ROOM : Want.NOTHING;
        if (this.wants[guard] != Want.NOTHING) return false;
        BoneBlaze mob = Content.BONE_BLAZE.get().create(level);
        if (mob == null) return false;
        mob.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null);
        // If nobody has put the pylon there, it is on nobody's side, but not a wild one.
        mob.setData(Content.BOND, new Bond(this.placer() == null ? Util.NIL_UUID : this.placer(), Bond.Order.STAY, pos, 0, Optional.empty()));
        mob.setPersistenceRequired();
        mob.join(this, along);
        Raised.begin(level, mob);
        if (!level.addFreshEntity(mob)) return false;
        this.guards[guard] = mob;
        level.sendParticles(Glint.flame(Metal.BRONZE, 0.9F), at.x, at.y + 0.1, at.z, 12, 0.3, 0.1, 0.3, 0.05);
        play(level, at, Content.BRONZE_PLANT.get(), 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
        return true;
    }

    private void dismiss() {
        for (int i = 0; i < GUARDS; i++) {
            if (this.guards[i] != null) Raised.crumble(this.guards[i]);
            this.guards[i] = null;
            this.vacant[i] = 0;
            this.wants[i] = Want.NOTHING;
        }
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeByte((this.active ? 1 : 0) | (this.raises ? 2 : 0));
        this.writeTicks(buffer);
        buffer.writeVarIntArray(this.report.pack());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readShown(buffer.readByte());
        this.readTicks(buffer);
        this.report = Report.of(buffer.readVarIntArray());
    }

    private void readShown(int state) {
        this.active = (state & 1) != 0;
        this.raises = (state & 2) != 0;
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.route.isEmpty()) tag.put(ROUTE, new LongArrayTag(this.route.points().stream().mapToLong(BlockPos::asLong).toArray()));
        else if (this.flaw != Trouble.NO_ROUTE) tag.putString(FLAW, this.flaw.name());
    }

    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveShown(tag, registries);
        tag.putByte(SHOWN, (byte) ((this.active ? 1 : 0) | (this.raises ? 2 : 0)));
        tag.putIntArray(REPORT, this.report.pack());
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        List<BlockPos> points = Arrays.stream(tag.getLongArray(ROUTE)).mapToObj(BlockPos::of).toList();
        this.route = Route.isRound(points) ? new Route(points) : Route.NONE;
        this.flaw = !this.route.isEmpty() ? Trouble.NONE : tag.getString(FLAW).equals(Trouble.OPEN.name()) ? Trouble.OPEN : tag.getString(FLAW).equals(Trouble.AWAY.name()) ? Trouble.AWAY : Trouble.NO_ROUTE;
        if (tag.contains(SHOWN)) this.readShown(tag.getByte(SHOWN));
        if (tag.contains(REPORT)) this.report = Report.of(tag.getIntArray(REPORT));
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.menaceO = this.menace;
        this.menace = Mth.approach(this.menace, this.active ? 1 : 0, 0.08F);
        this.commandO = this.command;
        this.command = Mth.approach(this.command, this.raises ? 1 : 0, 0.05F);
        if (this.ticks >= 0 && this.ticks < PERIOD) this.ticks++;
    }

    /** From 0 to 1 while it scares everybody. */
    public float menace(float partialTick) {
        return Mth.lerp(partialTick, this.menaceO, this.menace);
    }

    /** From 0 to 1 while it has guards to lead. */
    public float command(float partialTick) {
        return Mth.lerp(partialTick, this.commandO, this.command);
    }

    @Override
    public AABB extent() {
        return new AABB(0, 0, 0, 1, 1, 1).inflate(6);
    }
}

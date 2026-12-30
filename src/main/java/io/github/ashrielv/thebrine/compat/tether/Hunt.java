package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.EmberLinks;
import io.github.ashrielv.thebrine.compat.Pull;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.compat.tether.Swivel.Pose;
import io.github.ashrielv.thebrine.metal.CopperSiphon;
import io.github.ashrielv.thebrine.metal.EmberBeam;
import io.github.ashrielv.thebrine.metal.Lookout;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.metal.Turret;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Finds the nearest thing that a turret can point at, and stays with that. It never does all of that work in one tick. */
final class Hunt {
    /** From here on it is cheaper to go through everybody there is. */
    private static final double FAR = 32;
    /** What it does in one tick: sections of blocks, rays, and things that it checks. */
    private static final int SECTIONS = 400, RAYS = 24, LOOKS = 16;
    /** How many blocks it remembers, and how many of each ship. */
    private static final int MOST = 128, MOST_OF_SHIP = 32;
    /** Ticks until it starts over, and until it gives up on something that it can not see any more. */
    private static final int AGAIN = 10, BLIND = 15;
    /** Degrees between the rays that look for the ground, and for blocks of some kind. */
    private static final double SPREAD = 9, DENSE = 6;
    private static final BoundingBox EVERYWHERE = new BoundingBox(-30_000_000, -4096, -30_000_000, 30_000_000, 4096, 30_000_000);

    /**
     * All that matters for it.
     *
     * @param ship  what it turns
     * @param tower that, and all that others hold which are on it
     * @param sides where it may aim, see {@link FieldOfFire}
     * @param power what the prism does that is pointed at it in the end, or null if there is none
     * @param owner whose side it is on
     * @param now   how it is turned at the moment
     */
    record Look(Sight sight, ServerSubLevel ship, Set<SubLevel> tower, int sides, Purpose purpose, Quarry quarry, Sieve sieve, @Nullable PrismPower power, @Nullable UUID owner, Clearance clearance, Pose now) {
    }

    private record Key(Purpose purpose, Quarry quarry, Sieve sieve, int sides) {
    }

    /** One of the things that it still has to do. Returns whether that is done. */
    private interface Task {
        boolean go(ServerLevel level, Look look);
    }

    @Nullable
    private Key key;
    @Nullable
    private Prey prey;
    @Nullable
    private Pose pose;
    /** What that points at, which is a bit ahead of somebody who runs. */
    private Vec3 spot = Vec3.ZERO;
    private final Deque<Task> tasks = new ArrayDeque<>();
    private final List<Prey> found = new ArrayList<>();
    private final Deque<Prey> queue = new ArrayDeque<>();
    /** Whether the last one, any of this round, and any of the last round could not be reached. */
    private boolean searching, stuck, hopeless, blocked;
    private long again;
    /** All blocks closer than that have been out of reach just now, so it looks for those behind them. */
    private double beyond;
    private int blind;
    private Vec3 pace = Vec3.ZERO, before = Vec3.ZERO;
    @Nullable
    private Mob self;
    @Nullable
    private Soul soul;
    /** Whether its list says anything about the mobs that it is after. */
    private boolean picky;

    @Nullable
    Prey prey() {
        return this.prey;
    }

    /** Where a shot at that should go. */
    Vec3 spot() {
        return this.spot;
    }

    /** Whether there would be something, if only it could turn there, or see it. */
    boolean isBlocked() {
        return this.prey == null && this.blocked;
    }

    void clear() {
        this.prey = null;
        this.pose = null;
        this.tasks.clear();
        this.found.clear();
        this.queue.clear();
        this.searching = this.blocked = this.stuck = false;
        this.blind = 0;
        this.again = 0;
        this.beyond = 0;
    }

    /** Every tick. Returns how the turret should be turned, or null if there is nothing to point at. */
    @Nullable
    Pose tick(ServerLevel level, Look look) {
        Key key = new Key(look.purpose, look.quarry, look.sieve, look.sides);
        if (!key.equals(this.key)) {
            this.clear();
            this.key = key;
            this.picky = !look.sieve.mobs().isEmpty() && (look.sieve.isDeny() || look.sieve.mobs().stream().anyMatch(type -> isAbout(level, look.quarry, type)));
        }
        if (this.prey != null && !this.keep(level, look)) {
            this.prey = null;
            this.again = 0;
        }
        if (this.prey == null) this.seek(level, look);
        return this.prey == null ? null : this.pose;
    }

    // Whom, or what

    /** Somebody who takes sides for it: with whoever has put the pylon there. */
    @Nullable
    private Mob self(ServerLevel level, Look look) {
        Soul soul = look.power == null ? null : look.power.pylon().soul();
        if (this.self == null || this.self.level() != level || soul != this.soul) {
            this.soul = soul;
            this.self = soul == null ? EntityType.BLAZE.create(level) : soul.create(level);
        }
        if (this.self != null && look.owner != null) this.self.setData(Content.BOND, new Bond(look.owner, Bond.Order.STAY, look.sight.tether(), 0, Optional.empty()));
        return this.self;
    }

    /** Whether it could be after anybody of this kind at all. */
    private static boolean isAbout(ServerLevel level, Quarry quarry, EntityType<?> type) {
        // Nobody knows whether they are hostile without having seen one.
        return quarry.isMobs() && (quarry == AttackMode.HOSTILE ? type.create(level) instanceof Enemy : quarry != AttackMode.BOSSES || type.is(Tags.EntityTypes.BOSSES));
    }

    /** Never its owner, their team, and their pets. Somebody with an egg in the slot of the link has chosen all of that kind. */
    private boolean isAfter(ServerLevel level, Look look, LivingEntity one) {
        Mob self = this.self(level, look);
        if (self == null || !one.isAlive() || one.isInvulnerable() || Bond.protects(self, one) || look.power != null && !look.power.isAfter(level, one)) return false;
        if (look.sieve.isEgg()) return look.sieve.mobs().contains(one.getType()) && (!(one instanceof Player) || self.canAttack(one));
        if (this.picky && look.sieve.mobs().contains(one.getType()) == look.sieve.isDeny()) return false;
        if (look.quarry == AttackMode.BOSSES) return one.getType().is(Tags.EntityTypes.BOSSES);
        boolean everybody = look.quarry != AttackMode.HOSTILE;
        if (one instanceof Player) return everybody && self.canAttack(one);
        return one instanceof Mob && (everybody || Turret.isHostile(one));
    }

    /** Whether it is still worth it to point at this. */
    private boolean isWanted(ServerLevel level, Look look, Prey prey) {
        if (prey.isGone(level)) return false;
        return switch (prey) {
            case Prey.Somebody somebody -> this.isAfter(level, look, somebody.one());
            case Prey.Place place -> !(look.power instanceof EmberBeam) || EmberLinks.hasRoom(level, place.spot().block(), 1);
        };
    }

    // Staying with it

    private boolean keep(ServerLevel level, Look look) {
        Prey prey = this.prey;
        if (prey == null || !this.isWanted(level, look, prey)) return false;
        Vec3 at = prey.at(level);
        this.pace = this.pace.lerp(at.subtract(this.before), 0.25);
        this.before = at;
        boolean see = (level.getGameTime() + look.sight.tether().hashCode()) % 5 == 0;
        Pose pose = this.reach(level, look, prey, this.ahead(look, prey, at), see);
        // If it only has not been able to think about it for long enough, it goes on with what it knows.
        if (pose == null && !look.clearance.isTired() && !this.stuck) pose = this.reach(level, look, prey, at, see);
        if (pose == null) return look.clearance.isTired() || ++this.blind < BLIND;
        if (see) this.blind = 0;
        this.pose = pose;
        return true;
    }

    /** Where it will be when a shot gets there. */
    private Vec3 ahead(Look look, Prey prey, Vec3 at) {
        double flight = look.power == null ? 0 : look.power.flight(at.distanceTo(look.sight.pivot()));
        if (flight <= 0) return at;
        boolean grounded = prey instanceof Prey.Somebody somebody && somebody.one().onGround();
        return at.add(this.pace.multiply(flight + 1, grounded ? 0 : flight + 1, flight + 1));
    }

    /** How it has to turn for that, or null if there is no way to hit it. */
    @Nullable
    private Pose reach(ServerLevel level, Look look, Prey prey, Vec3 at, boolean see) {
        this.stuck = false;
        Pose pose = look.sight.pose(at, look.now);
        if (pose == null || !look.sight.mayAim(look.sides, pose, at) || look.sight.mouth(pose).distanceTo(at) > look.purpose.range() + 0.5) return null;
        if (see && look.purpose.walls() && !this.sees(level, look, prey, pose, at) || look.clearance.way(look.now, pose) == null) {
            this.stuck = true;
            return null;
        }
        this.spot = at;
        return pose;
    }

    @SuppressWarnings("deprecation")
    private boolean sees(ServerLevel level, Look look, Prey prey, Pose pose, Vec3 at) {
        Vec3 from = look.sight.mouth(pose);
        if (!level.hasChunksAt(Mth.floor(Math.min(from.x, at.x)), Mth.floor(Math.min(from.z, at.z)), Mth.floor(Math.max(from.x, at.x)), Mth.floor(Math.max(from.z, at.z)))) return false;
        Fluid fluid = prey instanceof Prey.Place place && place.state().getBlock() instanceof LiquidBlock ? place.state().getFluidState().getType() : null;
        BlockHitResult hit = clip(level, look, from, at, fluid != null);
        if (hit.getType() == HitResult.Type.MISS) return true;
        if (prey instanceof Prey.Place place && !place.exact()) return hit.getBlockPos().equals(place.spot().block()) || fluid != null && level.getFluidState(hit.getBlockPos()).getType().isSame(fluid);
        return hit.getLocation().distanceTo(at) < prey.size();
    }

    /** The turret is not in its own way, as it will have turned until then. */
    private static BlockHitResult clip(ServerLevel level, Look look, Vec3 from, Vec3 to, boolean fluids) {
        ClipContext context = new ClipContext(from, to, ClipContext.Block.COLLIDER, fluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, CollisionContext.empty());
        ((ClipContextExtension) context).sable$setSubLevelIgnoring(look.tower::contains);
        return SubLevels.clip(level, context);
    }

    // Finding it

    private void seek(ServerLevel level, Look look) {
        long now = level.getGameTime();
        if (!this.searching && this.queue.isEmpty()) {
            if (now < this.again && this.again - now <= 2 * AGAIN) return;
            this.again = now + AGAIN;
            this.found.clear();
            this.plan(level, look);
            this.searching = true;
        }
        if (this.searching) {
            while (!this.tasks.isEmpty()) {
                if (!this.tasks.peek().go(level, look)) return;
                this.tasks.poll();
            }
            Vec3 from = look.sight.pivot();
            this.found.sort(Comparator.comparingDouble(one -> one.at(level).distanceToSqr(from)));
            this.queue.addAll(this.found);
            this.searching = false;
            this.blocked &= !this.queue.isEmpty();
            this.hopeless = false;
        }
        for (int looks = 0; looks < LOOKS && !this.queue.isEmpty(); looks++) {
            Prey prey = this.queue.peek();
            Pose pose = this.isWanted(level, look, prey) ? this.reach(level, look, prey, prey.at(level), true) : null;
            if (pose == null && look.clearance.isTired()) return;
            this.queue.poll();
            if (pose == null) {
                this.hopeless |= this.stuck;
                if (this.queue.isEmpty()) this.blocked = this.hopeless;
                continue;
            }
            this.queue.clear();
            this.beyond = 0;
            this.prey = prey;
            this.pose = pose;
            this.pace = Vec3.ZERO;
            this.before = prey.at(level);
            this.blind = 0;
            this.blocked = false;
            return;
        }
    }

    private void plan(ServerLevel level, Look look) {
        // Somebody with an egg wants that kind and nothing else, no matter what the other slot says.
        boolean egg = look.sieve.isEgg();
        if (egg || look.quarry.isMobs()) this.tasks.add(this::findMobs);
        if (egg) return;
        boolean brings = look.power instanceof CopperSiphon || look.power instanceof EmberBeam;
        // What is nothing to shoot at is nothing for the others either: they move ships, but not those that they are on.
        boolean named = look.quarry.isMobs() && this.picky && !look.sieve.isDeny() && look.sieve.blocks().isEmpty();
        if (!named && look.quarry.isShips() && (look.purpose.attacks().contains(AttackMode.SHIPS) || !look.purpose.reaches().isEmpty())) this.findShips(level, look, brings);
        if (!look.quarry.isWorld()) return;
        Vec3 from = look.sight.pivot();
        if (look.power instanceof EmberBeam) this.tasks.add((one, now) -> this.findReceivers(one, now, EVERYWHERE, from));
        else if (look.power instanceof CopperSiphon siphon) this.findInWorld(level, look, from, true, state -> isFluid(look, siphon, state));
        else if (look.sieve.namesBlocks()) this.findInWorld(level, look, from, false, look.sieve::lets);
        else if (look.quarry != AttackMode.BLOCKS && look.sight.home() != null) this.findSeen(look, SPREAD, false, null);
    }

    private boolean findMobs(ServerLevel level, Look look) {
        Vec3 from = look.sight.pivot();
        double range = look.purpose.range() + look.sight.length();
        List<LivingEntity> all = range > FAR ? Lookout.everybody(level) : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(range));
        for (LivingEntity one : all) if (one.level() == level && one.distanceToSqr(from) <= range * range && level.isPositionEntityTicking(one.blockPosition()) && this.isAfter(level, look, one)) this.found.add(new Prey.Somebody(one));
        return true;
    }

    private static boolean isFluid(Look look, CopperSiphon siphon, BlockState state) {
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().isSource() && siphon.takes(state.getFluidState()) && look.sieve.lets(state.getFluidState().getType());
    }

    /** The nearest ones, which may be behind something else, and whatever it sees at once if it looks around. */
    private void findInWorld(ServerLevel level, Look look, Vec3 from, boolean fluids, Predicate<BlockState> kind) {
        this.findSeen(look, DENSE, fluids, kind);
        double range = look.purpose.range() + look.sight.length();
        BlockHunt hunt = new BlockHunt(EVERYWHERE, from, this.beyond, range, MOST, kind, (pos, state) -> look.sight.mightAim(look.sides, Vec3.atCenterOf(pos)));
        this.tasks.add((one, now) -> {
            if (!hunt.search(one, SECTIONS)) return false;
            this.remember(one, hunt);
            this.beyond = hunt.edge();
            return true;
        });
    }

    private void findOnShip(ServerLevel level, Look look, ServerSubLevel ship, BoundingBox box, Vec3 from, Predicate<BlockState> kind) {
        BlockHunt hunt = new BlockHunt(box, from, 0, look.purpose.range() + look.sight.length(), MOST_OF_SHIP, kind, (pos, state) -> look.sight.mightAim(look.sides, ship.logicalPose().transformPosition(Vec3.atCenterOf(pos))));
        this.tasks.add((one, now) -> {
            if (!hunt.search(one, SECTIONS)) return false;
            this.remember(one, hunt);
            return true;
        });
    }

    private void remember(ServerLevel level, BlockHunt hunt) {
        for (Pull.Spot spot : hunt.found()) this.found.add(new Prey.Place(spot, level.getBlockState(spot.block()), false));
    }

    /** @param own whether those that belong to the tether count as well */
    private void findShips(ServerLevel level, Look look, boolean own) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        Set<SubLevel> fleet = HolderEntity.fleet(level, look.ship);
        Vec3 from = look.sight.pivot();
        double range = look.purpose.range() + look.sight.length();
        for (ServerSubLevel ship : container.getAllSubLevels()) {
            if (ship.isRemoved() || look.tower.contains(ship) || !own && fleet.contains(ship) || away(ship.boundingBox(), from) > range) continue;
            BoundingBox3ic plot = ship.getPlot().getBoundingBox();
            BoundingBox box = new BoundingBox(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ());
            Vec3 inside = ship.logicalPose().transformPositionInverse(from);
            if (look.power instanceof EmberBeam) this.tasks.add((one, now) -> this.findReceivers(one, now, box, inside));
            else if (look.power instanceof CopperSiphon siphon) this.findOnShip(level, look, ship, box, inside, state -> isFluid(look, siphon, state));
            else this.findOnShip(level, look, ship, box, inside, look.sieve.namesBlocks() ? look.sieve::lets : state -> isSolid(state) && look.sieve.lets(state));
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean isSolid(BlockState state) {
        return state.blocksMotion();
    }

    private static double away(BoundingBox3dc box, Vec3 at) {
        double x = Math.max(Math.max(box.minX() - at.x, at.x - box.maxX()), 0), y = Math.max(Math.max(box.minY() - at.y, at.y - box.maxY()), 0), z = Math.max(Math.max(box.minZ() - at.z, at.z - box.maxZ()), 0);
        return Math.sqrt(x * x + y * y + z * z);
    }

    private boolean findReceivers(ServerLevel level, Look look, BoundingBox box, Vec3 from) {
        double range = look.purpose.range() + look.sight.length();
        int minX = SectionPos.blockToSectionCoord(Math.max(box.minX(), from.x - range)), maxX = SectionPos.blockToSectionCoord(Math.min(box.maxX(), from.x + range));
        int minZ = SectionPos.blockToSectionCoord(Math.max(box.minZ(), from.z - range)), maxZ = SectionPos.blockToSectionCoord(Math.min(box.maxZ(), from.z + range));
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            if (!level.isLoaded(new BlockPos(x << 4, level.getMinBuildHeight(), z << 4))) continue;
            for (BlockPos pos : List.copyOf(level.getChunk(x, z).getBlockEntities().keySet())) {
                if (Vec3.atCenterOf(pos).distanceTo(from) > range || !EmberLinks.hasRoom(level, pos, 1)) continue;
                BlockState state = level.getBlockState(pos);
                if (look.sieve.lets(state)) this.found.add(new Prey.Place(new Pull.Spot(pos.immutable(), Vec3.atCenterOf(pos)), state, false));
            }
        }
        return true;
    }

    /**
     * Looks all around, and remembers what it sees.
     *
     * @param kind null if anything of the world will do
     */
    private void findSeen(Look all, double spread, boolean fluids, @Nullable Predicate<BlockState> kind) {
        Deque<Vec3> rays = new ArrayDeque<>(all.sight.spread(all.sides, spread));
        Set<BlockPos> seen = new HashSet<>();
        this.tasks.add((level, look) -> {
            for (int i = 0; i < RAYS && !rays.isEmpty(); i++) {
                Sight.Ray ray = look.sight.ray(rays.poll(), look.now);
                Pose pose = ray.pose();
                Vec3 from = look.sight.mouth(pose), way = ray.way();
                double range = 0;
                while (range < look.purpose.range() && level.hasChunkAt(BlockPos.containing(from.add(way.scale(range + 8))))) range = Math.min(range + 8, look.purpose.range());
                if (range < 1) continue;
                BlockHitResult hit = clip(level, look, from, from.add(way.scale(range)), fluids);
                if (hit.getType() == HitResult.Type.MISS || SubLevels.isOn(level, hit.getBlockPos()) || !look.clearance.isClear(pose)) continue;
                if (kind != null) {
                    BlockPos pos = hit.getBlockPos().immutable();
                    if (kind.test(level.getBlockState(pos)) && seen.add(pos)) this.found.add(new Prey.Place(new Pull.Spot(pos, hit.getLocation()), level.getBlockState(pos), false));
                    continue;
                }
                if (look.sieve.lets(level.getBlockState(hit.getBlockPos()))) this.found.add(new Prey.Place(new Pull.Spot(hit.getBlockPos().immutable(), hit.getLocation()), level.getBlockState(hit.getBlockPos()), true));
            }
            return rays.isEmpty();
        });
    }
}

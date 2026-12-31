package io.github.ashrielv.thebrine.compat.tether;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.ashrielv.thebrine.compat.Cannons;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Afterimage;
import io.github.ashrielv.thebrine.metal.Mote;
import io.github.ashrielv.thebrine.metal.Scrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Keeps an eye on everything that flies out of a turret while somebody aims with it, and tells those who want to look after it where it goes. */
public final class Chase {
    /** So long after a shot somebody may still ask for it, and so much later that may get here, in ticks. */
    private static final int WINDOW = 20, DELAY = 8;
    /** How far behind it a turret may be that has fired something, as barrels are long, in blocks. */
    private static final double BARREL = 32;
    /** Closer than that to the eyes of somebody, it is them who have thrown it. */
    private static final double HAND = 1.5;

    /** So far in front of what it has hit people look at, or they would see nothing but that, in blocks. */
    private static final double OFF = 0.6;

    private static final List<Crew> CREWS = new ArrayList<>();
    private static final List<Shot> SHOTS = new ArrayList<>();

    /** Somebody aims with this turret. */
    private record Crew(UUID player, ServerSubLevel ship, long when) {
    }

    /** Something that has left a turret. */
    public static final class Shot {
        private final Projectile entity;
        private final ServerLevel level;
        private final UUID gunner;
        private final ServerSubLevel ship;
        private final long born;
        private final Set<UUID> watchers = new HashSet<>();
        private Vec3 at, way;
        /** Where it has hit somebody, which may or may not have been the end of it. */
        @Nullable
        private Vec3 struck;
        /** What is in its way, as some of them break that before anybody can look, and what that was. */
        @Nullable
        private BlockHitResult ahead;
        @Nullable
        private BlockState hurdle;
        private boolean landed, lost;

        private Shot(Projectile entity, ServerLevel level, UUID gunner, ServerSubLevel ship) {
            this.entity = entity;
            this.level = level;
            this.gunner = gunner;
            this.ship = ship;
            this.born = level.getGameTime();
            this.at = place(entity, entity.position());
            this.way = entity.getDeltaMovement();
            this.lookAhead();
        }

        public Projectile entity() {
            return this.entity;
        }

        public Vec3 at() {
            return this.at;
        }

        public boolean hasLanded() {
            return this.landed;
        }

        private void look() {
            if (this.landed || this.lost) return;
            if (this.entity.isRemoved()) {
                Entity.RemovalReason reason = this.entity.getRemovalReason();
                if (reason != null && !reason.shouldDestroy()) {
                    this.lost = true;
                    return;
                }
                this.land(this.struck != null ? this.struck : this.ahead != null ? this.ahead.getLocation() : this.at);
                return;
            }
            Vec3 now = place(this.entity, this.at.add(this.way)), broken = this.ahead != null && this.level.getBlockState(this.ahead.getBlockPos()) != this.hurdle ? this.ahead.getLocation() : null;
            BlockHitResult wall = broken == null ? this.wall(this.at, now) : null;
            boolean still = now.distanceToSqr(this.at) < 1.0E-6 && this.level.getGameTime() > this.born + 2;
            this.way = now.subtract(this.at);
            if (broken != null) this.land(broken);
            else if (wall != null) this.land(wall.getLocation());
            else if (still) this.land(now);
            else {
                this.at = now;
                this.lookAhead();
            }
        }

        private void lookAhead() {
            this.ahead = this.wall(this.at, this.at.add(this.way));
            this.hurdle = this.ahead == null ? null : this.level.getBlockState(this.ahead.getBlockPos());
        }

        private void land(Vec3 at) {
            this.at = at;
            this.landed = true;
        }

        /** The first block between these places that is not a part of the turret, or null. */
        @Nullable
        private BlockHitResult wall(Vec3 from, Vec3 to) {
            if (from.distanceToSqr(to) < 1.0E-8) return null;
            ClipContext context = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.entity);
            ((ClipContextExtension) context).sable$setSubLevelIgnoring(one -> one == this.ship);
            BlockHitResult hit = SubLevels.clip(this.level, context);
            return hit.getType() == HitResult.Type.MISS ? null : hit;
        }

        private void tell() {
            for (Iterator<UUID> all = this.watchers.iterator(); all.hasNext(); ) {
                if (!(this.level.getPlayerByUUID(all.next()) instanceof ServerPlayer player)) {
                    all.remove();
                    continue;
                }
                boolean gone = this.lost || isFar(player, this.at);
                send(player, new Flight(this.entity.getId(), gone ? Flight.News.IS_LOST : this.landed ? Flight.News.HITS : Flight.News.GOES_ON, this.landed ? this.at.subtract(this.way.normalize().scale(OFF)) : this.at));
                if (gone || this.landed) all.remove();
            }
        }
    }

    private Chase() {
    }

    static void listen(IEventBus bus) {
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (!event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Projectile shot) leave(level, shot);
        });
        bus.addListener(EventPriority.LOWEST, (ProjectileImpactEvent event) -> hit(event.getProjectile(), event.getRayTraceResult()));
        bus.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) tick(level);
        });
        bus.addListener((ServerStoppedEvent event) -> {
            CREWS.clear();
            SHOTS.clear();
        });
    }

    /** Every tick for each turret that somebody aims with. */
    static void crew(ServerPlayer player, ServerSubLevel ship) {
        CREWS.removeIf(crew -> crew.ship == ship);
        CREWS.add(new Crew(player.getUUID(), ship, player.level().getGameTime()));
    }

    private static void leave(ServerLevel level, Projectile shot) {
        // Those do not fly out of anything, or only go to friends.
        if (CREWS.isEmpty() || shot instanceof Afterimage || shot instanceof Mote || shot instanceof Scrap) return;
        if (shot.getOwner() instanceof LivingEntity owner && owner.isAddedToLevel() && owner.getEyePosition().distanceTo(shot.position()) < HAND) return;
        for (Crew crew : CREWS) if (crew.ship.getLevel() == level && !crew.ship.isRemoved() && isFrom(level, crew.ship, shot)) {
            SHOTS.add(new Shot(shot, level, crew.player, crew.ship));
            return;
        }
    }

    /** Whether it comes out of this turret, or out of a barrel that sticks out of that. */
    private static boolean isFrom(ServerLevel level, ServerSubLevel ship, Projectile shot) {
        Vec3 at = shot.position(), way = shot.getDeltaMovement();
        if (Sable.HELPER.getContaining(level, at) == ship) return true;
        BoundingBox3dc bounds = ship.boundingBox();
        AABB box = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()).inflate(1);
        return box.contains(at) || way.lengthSqr() > 1.0E-6 && box.clip(at, at.subtract(way.normalize().scale(BARREL))).isPresent();
    }

    private static void hit(Projectile entity, HitResult hit) {
        if (SHOTS.isEmpty() || hit.getType() == HitResult.Type.MISS) return;
        for (Shot shot : SHOTS) if (shot.entity == entity && !shot.landed) {
            if (hit instanceof BlockHitResult block) shot.land(SubLevels.real(shot.level, block).getLocation());
            else shot.struck = hit.getLocation();
        }
    }

    private static void tick(ServerLevel level) {
        long now = level.getGameTime();
        CREWS.removeIf(crew -> crew.ship.isRemoved() || crew.ship.getLevel() == level && now > crew.when + 2);
        for (Iterator<Shot> all = SHOTS.iterator(); all.hasNext(); ) {
            Shot shot = all.next();
            if (shot.level != level) continue;
            shot.look();
            shot.tell();
            if (shot.watchers.isEmpty() && now > shot.born + WINDOW + DELAY) all.remove();
        }
    }

    /** What somebody would see who asks right now: the last thing that they have fired, or null if that was too long ago. */
    @Nullable
    public static Shot last(ServerPlayer player) {
        Shot best = null;
        for (Shot shot : SHOTS) if (shot.level == player.level() && shot.gunner.equals(player.getUUID()) && !shot.lost && shot.level.getGameTime() <= shot.born + WINDOW + DELAY && (best == null || shot.born > best.born)) best = shot;
        return best;
    }

    static void begin(ServerPlayer player) {
        end(player);
        Shot shot = last(player);
        if (shot == null || isFar(player, shot.at)) return;
        shot.watchers.add(player.getUUID());
        send(player, new Flight(shot.entity.getId(), Flight.News.BEGINS, shot.at));
    }

    static void end(ServerPlayer player) {
        for (Shot shot : SHOTS) shot.watchers.remove(player.getUUID());
    }

    /** Whether somebody looks after it, who has to see it from wherever they are. */
    public static boolean isWatched(Entity entity) {
        if (SHOTS.isEmpty()) return false;
        for (Shot shot : SHOTS) if (shot.entity == entity) return !shot.watchers.isEmpty();
        return false;
    }

    private static boolean isFar(ServerPlayer player, Vec3 at) {
        double most = 16 * Math.clamp(player.requestedViewDistance(), 2, Math.max(2, player.server.getPlayerList().getViewDistance()));
        return at.subtract(player.position()).horizontalDistance() > most;
    }

    /** Where it is. If it is a swarm, one of that has to do: the one closest to here. */
    public static Vec3 place(Projectile shot, Vec3 near) {
        Vec3 piece = Cannons.piece(shot, near);
        return piece != null ? piece : shot.position().add(0, shot.getBbHeight() / 2, 0);
    }

    private static void send(ServerPlayer player, Flight flight) {
        if (player.connection != null && player.connection.hasChannel(Flight.TYPE)) PacketDistributor.sendToPlayer(player, flight);
    }
}

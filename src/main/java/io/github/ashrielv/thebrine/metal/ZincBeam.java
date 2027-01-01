package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Hold;
import io.github.ashrielv.thebrine.compat.Pull;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Its blaze stays in the cage, and only sends its rods up to the nozzle. As long as there is a signal, they carry every mob that comes into its beam to a block of zinc close to the prism.
 * One that is fueled has four more of them, and holds a sub-level of Sable in front of the nozzle instead. That takes the more zinc the more it weighs, and the more it gets shaken.
 * If it is on a sub-level itself, and there is only the ground in front of it, it holds on to that, and moves its own sub-level like that.
 */
public final class ZincBeam extends PrismPower {
    public static final int RANGE = 32, FUELED_RANGE = 64, NEAR = 3;
    private static final TagKey<Block> ZINC = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/zinc"));
    /** How fast it carries somebody, in blocks per tick, how long it tries that, and for how long it leaves them alone after that. */
    private static final double PACE = 0.4;
    private static final int PATIENCE = 240, PEACE = 100;
    /** For how many kpg it takes one mB of zinc every second, and how much faster those have to get in a second to weigh twice as much. */
    private static final double SHIP_PER_MB = 40, WEIGHT = 11;
    /** How fast a ship comes closer or goes away, in blocks per tick, and how long it waits after it had to let go of one. */
    private static final double DRIFT = 0.15;
    private static final int WAIT = 40;

    private int distance = 16, wait, since;
    @Nullable
    private Mob guest;
    private BlockPos perch = BlockPos.ZERO;
    private final Map<UUID, Long> moved = new HashMap<>();
    @Nullable
    private Hold hold;
    private double length, thirst;
    // What clients know of that: whom it carries, and where it holds a ship.
    private int shown = -1;
    @Nullable
    private Pull.Spot grip;
    // Only on clients.
    private final Fade out = new Fade(0.08F, 0), more = new Fade(0.06F, 0), beam = new Fade(0.1F, 0);
    private Vec3 seen = MUZZLE;
    private float size = 0.6F;

    public ZincBeam(Pylon pylon) {
        super(pylon);
    }

    /** How far away it holds a ship, in blocks. */
    public void setDistance(int distance) {
        this.distance = distance;
    }

    @Override
    public boolean staysHome() {
        return true;
    }

    /** All blocks of zinc near the prism that somebody can stand on. Works on both sides. */
    public List<BlockPos> perches(Level level) {
        BlockPos chamber = this.pos().relative(this.mount().top()), burner = chamber.relative(this.mount().top());
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(Vec3.atLowerCornerOf(chamber).add(-NEAR - 1, -NEAR - 1, -NEAR - 1)), chamber.offset(NEAR + 1, NEAR + 1, NEAR + 1))) {
            if (Math.min(away(pos, chamber), away(pos, burner)) > NEAR || !level.isLoaded(pos) || !level.getBlockState(pos).is(ZINC)) continue;
            BlockPos above = pos.above();
            if (level.getBlockState(above).getCollisionShape(level, above).isEmpty()) found.add(pos.immutable());
        }
        return found;
    }

    private static int away(BlockPos one, BlockPos other) {
        return Math.max(Math.abs(one.getX() - other.getX()), Math.max(Math.abs(one.getY() - other.getY()), Math.abs(one.getZ() - other.getZ())));
    }

    /** Not after it has just put them down, and not if they already are where it would put them. */
    @Override
    public boolean isAfter(ServerLevel level, LivingEntity one) {
        if (this.pylon().isFueled()) return true;
        if (!(one instanceof Mob) || one.getType().is(Tags.EntityTypes.BOSSES) || this.moved.getOrDefault(one.getUUID(), 0L) > level.getGameTime()) return false;
        List<BlockPos> perches = this.perches(level);
        return !perches.isEmpty() && perches.stream().noneMatch(perch -> isThere(level, perch, one));
    }

    private static boolean isThere(ServerLevel level, BlockPos perch, Entity one) {
        return SubLevels.outside(level, perch, Vec3.atBottomCenterOf(perch.above())).distanceTo(one.position()) < 0.7;
    }

    @Override
    public boolean isBusy() {
        return this.hold != null || this.guest != null;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0);
        if (this.self(level, ZincBlaze.class, mouth) == null) return false;
        if (this.wait > 0) this.wait--;
        if (!this.isSignaled()) return this.pause(level, true);
        if (this.ticks < 0) {
            this.ticks = 0;
            this.spread();
        }
        if (fueled) {
            this.release(level, false);
            this.haul(level, mouth);
        } else {
            this.drop(level);
            this.carry(level, mouth);
        }
        this.ticks++;
        return true;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.release(level, false);
        this.drop(level);
        return super.pause(level, free);
    }

    @Override
    public void end(ServerLevel level) {
        this.pause(level, false);
    }

    // Mobs

    private void carry(ServerLevel level, Vec3 mouth) {
        if (this.guest == null) {
            this.moved.values().removeIf(time -> time < level.getGameTime());
            this.catchOne(level, mouth);
            return;
        }
        Mob guest = this.guest;
        if (!guest.isAlive() || guest.isRemoved() || guest.level() != level || !level.getBlockState(this.perch).is(ZINC) || ++this.since > PATIENCE * this.swell()) {
            this.release(level, false);
            return;
        }
        Vec3 goal = SubLevels.outside(level, this.perch, Vec3.atBottomCenterOf(this.perch.above())), at = guest.position(), left = goal.subtract(at);
        if (left.horizontalDistance() < 0.3 && Math.abs(left.y) < 0.3) {
            this.release(level, true);
            return;
        }
        // Up first, and down only when it is right above that.
        double pace = PACE * this.swell();
        Vec3 way = left.horizontalDistance() > 0.8 ? left.add(0, 1.6, 0) : left, step = way.normalize().scale(Math.min(pace * Math.min(1, 0.25 + this.since * 0.05), way.length()));
        guest.getNavigation().stop();
        guest.stopRiding();
        guest.setDeltaMovement(Vec3.ZERO);
        guest.resetFallDistance();
        guest.move(MoverType.SELF, step);
        // Over whatever is in its way.
        if (guest.position().distanceTo(at) < step.length() * 0.4) guest.move(MoverType.SELF, new Vec3(0, pace, 0));
        guest.hasImpulse = true;
    }

    private void catchOne(ServerLevel level, Vec3 mouth) {
        if (this.wait > 0) return;
        Vec3 end = ray(level, mouth, this.aim(level), RANGE * this.might(), ClipContext.Block.COLLIDER).getLocation();
        Mob best = null;
        double least = Double.MAX_VALUE;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(mouth, end).inflate(1), mob -> mob.isAlive() && !mob.getType().is(Tags.EntityTypes.BOSSES) && !this.moved.containsKey(mob.getUUID()))) {
            AABB box = mob.getBoundingBox().inflate(0.3);
            Optional<Vec3> hit = box.contains(mouth) ? Optional.of(mouth) : box.clip(mouth, end);
            if (hit.isEmpty() || hit.get().distanceTo(mouth) >= least) continue;
            least = hit.get().distanceTo(mouth);
            best = mob;
        }
        if (best == null) return;
        List<BlockPos> perches = this.perches(level);
        // It is there already, or there is no place for it.
        Mob found = best;
        if (perches.isEmpty() || perches.stream().anyMatch(perch -> isThere(level, perch, found))) return;
        this.guest = best;
        this.perch = perches.get(level.random.nextInt(perches.size()));
        this.shown = best.getId();
        this.since = 0;
        play(level, best.position(), Content.ZINC_ZIP.get(), 1, 0.7F);
        this.spread();
    }

    /** @param there whether it has got to where it should */
    private void release(ServerLevel level, boolean there) {
        if (this.guest == null) return;
        this.moved.put(this.guest.getUUID(), level.getGameTime() + PEACE);
        if (there) play(level, this.guest.position(), Content.ZINC_TOSS.get(), 1, 0.8F);
        this.guest = null;
        this.shown = -1;
        this.spread();
    }

    // Ships

    private void haul(ServerLevel level, Vec3 mouth) {
        if (this.hold == null) {
            this.catchShip(level, mouth);
            return;
        }
        this.length = Mth.approach((float) this.length, this.distance, (float) (DRIFT * this.swell()));
        double mass = this.hold.mass(level, this.pos());
        this.thirst += mass / SHIP_PER_MB / 20 * (1 + this.hold.haste() / WEIGHT);
        int sips = (int) this.thirst;
        this.thirst -= sips;
        if (mass <= 0 || !this.hold.steer(level, new Pull.Spot(this.pos(), this.mouth()), this.ahead(level, this.length)) || sips > 0 && this.pylon().drink(sips) < sips) {
            play(level, mouth, Content.ZINC_CHAR.get(), 1.2F, 0.7F);
            this.drop(level);
            this.wait = WAIT;
        }
    }

    private void catchShip(ServerLevel level, Vec3 mouth) {
        if (this.wait > 0 || !SubLevels.isLoaded()) return;
        // What is hit is where the blocks see it.
        var hit = this.meet(level, mouth, FUELED_RANGE * this.might());
        if (hit.getType() == HitResult.Type.MISS) return;
        Pull.Spot spot = new Pull.Spot(hit.getBlockPos(), hit.getLocation());
        Hold hold = Hold.take(level, this.pos(), spot);
        if (hold == null || this.pylon().drink(1) < 1) return;
        this.hold = hold;
        this.grip = spot;
        this.length = spot.real(level).distanceTo(mouth);
        this.thirst = 0;
        play(level, spot.real(level), Content.ZINC_ZIP.get(), 2, 0.5F);
        this.spread();
    }

    private void drop(ServerLevel level) {
        if (this.hold == null) return;
        play(level, this.ahead(level, 0), Content.ZINC_TOSS.get(), 1.5F, 0.6F);
        this.hold = null;
        this.grip = null;
        this.spread();
    }

    @Nullable
    public Hold held() {
        return this.hold;
    }

    // Looks

    /** Hardly anything as long as it does not hold somebody. */
    @Override
    protected Hum hum(Level level, boolean fueled) {
        if (this.ticks < 0) return null;
        Vec3 nozzle = this.nozzle(level);
        Entity guest = this.shown < 0 ? null : level.getEntity(this.shown);
        Vec3 there = this.grip != null ? SubLevels.outside(level, this.grip.block(), this.grip.at()) : guest != null ? guest.position() : null;
        return new Hum(Content.PRISM_PULL.get(), there == null ? 0.35F : this.grip != null ? 1.8F : 1.1F, nozzle, there == null ? nozzle : there);
    }

    /** From 0 to 1, how far its rods are on their way to whatever it holds. */
    public float out(float partialTick) {
        return this.out.get(partialTick);
    }

    /** The same for the four that come out if it is fueled. */
    public float more(float partialTick) {
        return this.more.get(partialTick);
    }

    /** Whether there is a signal, from 0 to 1. */
    public float beam(float partialTick) {
        return this.beam.get(partialTick);
    }

    public boolean holdsShip() {
        return this.grip != null;
    }

    /** Where the middle of that is, seen from the corner of the pylon. It is still known after it is gone. */
    public Vec3 held(Level level, float partialTick) {
        Vec3 real = null;
        if (this.grip != null) {
            real = SubLevels.outsideShown(level, this.grip.block(), this.grip.at(), partialTick);
            this.size = 1.1F;
        } else if (this.shown >= 0) {
            Entity guest = level.getEntity(this.shown);
            if (guest != null) {
                real = guest.getPosition(partialTick).add(0, guest.getBbHeight() / 2, 0);
                this.size = guest.getBbWidth() * 0.6F + 0.4F;
            }
        }
        if (real != null) this.seen = SubLevels.insideShown(level, this.pos(), real, partialTick).subtract(Vec3.atLowerCornerOf(this.pos()));
        return this.seen;
    }

    /** How far away from that the rods go round it, in blocks. */
    public float size() {
        return this.size;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeVarInt(this.shown + 1);
        buffer.writeBoolean(this.grip != null);
        if (this.grip == null) return;
        buffer.writeBlockPos(this.grip.block());
        buffer.writeVec3(this.grip.at());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.shown = buffer.readVarInt() - 1;
        this.grip = buffer.readBoolean() ? new Pull.Spot(buffer.readBlockPos(), buffer.readVec3()) : null;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.out.tick(this.shown >= 0 || this.grip != null ? 1 : 0);
        this.more.tick(fueled && this.pylon().ascent().isAway() ? 1 : 0);
        this.beam.tick(this.ticks >= 0 ? 1 : 0);
        if (this.ticks >= 0) this.ticks++;
    }

    @Override
    public AABB extent() {
        return this.out.get(1) <= 0 && this.beam.get(1) <= 0 ? super.extent() : this.mount().box(new AABB(-5, -4, -5, 6, 5 + FUELED_RANGE * this.might(), 6));
    }
}

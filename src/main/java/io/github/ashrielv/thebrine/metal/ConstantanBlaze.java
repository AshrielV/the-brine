package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Walls somebody in with force, squeezes the walls together around them, and bashes them against the ceiling and the ground. When it is badly hurt it hides behind its walls. */
public class ConstantanBlaze extends MetalBlaze {
    /** What each of its walls can take. */
    public static final float WALL = 10;
    /** A wall: when it springs up, and when the blaze is itself again. */
    public static final int SQUEEZE = 10, WALL_END = 20;
    /** Ticks from one wall to the next one. */
    private static final int EVERY = 40;
    /** Ticks for the walls to close in on somebody, and how long it takes to calm down after that. */
    public static final int SHRINK = 34, CALM = 14;
    /** Up and down once: how long that takes, and when they hit the ceiling and the ground. */
    public static final int BASH = 16, TOP = 7, BOTTOM = 12;
    /** How often somebody hits something before it lets go of them. */
    private static final int HITS = 6;
    static final float DAMAGE = 3;
    /** How high it looks for a ceiling, and how high it lifts somebody if there is none. */
    private static final double CEILING = 4.5, LIFT = 2.6;
    /** For how long those who cannot be bashed are held. */
    private static final int HOLD = 60, REST = 70;
    private static final double RANGE = 18, NEAR = 6, FAR = 13;
    /** Shares of its health at which it hides, and at which it comes out again. */
    private static final float LOW = 0.35F, WELL = 0.7F;
    /** Ticks for it to regain one health. */
    private static final int HEAL = 30;
    /** How far away from itself it closes a passage. */
    private static final double AWAY = 1.6;
    /** The walls around whom it is after, and those that keep it safe. */
    @Nullable
    private Cage cage, fort;
    @Nullable
    private LivingEntity prey;
    @Nullable
    private Vec3 post;
    private AABB before;
    private int hits, side = 1;
    private double floor, lift;
    private boolean ceiling, hides, replaces;

    public ConstantanBlaze(EntityType<? extends ConstantanBlaze> type, Level level) {
        super(type, level, Metal.CONSTANTAN);
    }

    /** How high they are on their way up and down, from 0 to 1. */
    public static float height(float ticks) {
        // Up in two jerks, and down in one.
        if (ticks < 2) return ticks / 2 * 0.35F;
        if (ticks < 4) return 0.35F;
        if (ticks < TOP) return Mth.lerp((ticks - 4) / (TOP - 4), 0.35F, 1);
        if (ticks < 9) return 1;
        return ticks < BOTTOM ? 1 - Mth.square((ticks - 9) / (BOTTOM - 9)) : 0;
    }

    @Nullable
    Cage cage() {
        return this.cage;
    }

    @Nullable
    Cage fort() {
        return this.fort;
    }

    /** Whether it is behind its walls. Clients know that from the mark on its first rod. */
    public boolean isHiding() {
        return this.isSpecial(0);
    }

    // Walling somebody in

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        if (this.hides) return;
        if (this.moves.is(Move.CRUSH)) {
            this.glide(Vec3.ZERO, 0);
            return;
        }
        if (this.random.nextInt(120) == 0) this.side = -this.side;
        Footwork.hold(this, target, distance, sees, NEAR, FAR, 0.9, this.side * 0.4);
        if (target != this.prey) {
            this.drop();
            this.prey = target;
        }
        if (this.cage != null) {
            this.cage.last(60);
            if (this.cage.holds(target)) this.cage.shift(target);
            // Whoever got away has left some obstacles behind, except for those that somebody of nickel takes along.
            else if (!this.cage.follow(target) && this.moves.idle()) this.cage = null;
        }
        if (!this.isReady() || distance > RANGE) return;
        if (this.cage != null && this.cage.isClosed()) {
            this.moves.start(Move.CRUSH);
            this.cage.letGo();
            this.before = this.cage.room();
            this.playSound(Content.CONSTANTAN_SHRINK.get(), 1.4F, 1);
        } else if (sees) this.squeeze();
    }

    private void squeeze() {
        this.moves.start(Move.WALL);
        this.playSound(Content.CONSTANTAN_RAISE.get(), 1, 0.96F + this.random.nextFloat() * 0.08F);
    }

    /** Whether somebody of nickel may move this wall. They keep their hands off those that keep it safe. */
    boolean lends(ForceField wall) {
        if (this.hides || this.prey == null || !this.prey.isAlive() || this.prey != this.getTarget() || this.moves.is(Move.CRUSH) || wall.distanceToSqr(this.prey) > RANGE * RANGE) return false;
        return this.cage == null || this.cage.needs(wall);
    }

    /** Somebody of nickel has got hold of one. */
    void lend(ForceField wall) {
        if (!this.lends(wall)) return;
        if (this.cage == null) this.cage = Cage.around(this, this.prey);
        this.cage.adopt(wall, this.prey);
    }

    /** The walls that it has put up go away. */
    private void drop() {
        if (this.cage != null) this.cage.fade();
        this.cage = null;
    }

    @Override
    public void standDown() {
        // Whoever is in there does not get out only because it looks somewhere else, and neither does it stop to look after itself.
        if (this.hides || this.moves.is(Move.CRUSH) && this.isSqueezable()) return;
        super.standDown();
        this.drop();
        this.prey = null;
    }

    /** A wall of its own is broken. */
    void onShattered(ForceField wall) {
        if (this.fort != null && this.fort.has(wall)) {
            // It takes its time to replace it.
            this.replaces = true;
            this.rest = Math.max(this.rest, EVERY - SQUEEZE);
        } else if (this.moves.is(Move.CRUSH) && this.moves.phase() < 2 && this.cage != null && this.cage.has(wall)) this.release();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.WALL) this.raise(level, ticks);
        else if (move == Move.CRUSH) switch (this.moves.phase()) {
            case 0 -> this.shrink(level, ticks);
            case 1 -> this.bash(level, ticks);
            default -> {
                if (ticks >= CALM) this.rest(REST);
            }
        }
    }

    private void raise(ServerLevel level, int ticks) {
        if (ticks == SQUEEZE) {
            LivingEntity threat = this.threat();
            if (this.hides) {
                if (this.fort != null && !this.fort.isClosed()) this.fort.raise(level, this.fort.next(this, threat != null ? threat.position() : this.position().add(this.getLookAngle())));
            } else if (this.prey != null && this.prey.isAlive()) {
                if (this.cage == null || !this.cage.holds(this.prey) && !this.cage.follow(this.prey)) this.cage = Cage.around(this, this.prey);
                Direction side = this.cage.next(this.prey, this.position());
                if (side != null) this.cage.raise(level, side);
                this.cage.last(100);
            }
            this.jolt();
        }
        if (ticks >= WALL_END) this.rest(this.hides && !this.replaces ? 0 : EVERY - WALL_END);
    }

    // Squeezing and bashing

    private boolean isSqueezable() {
        return this.prey != null && this.prey.isAlive() && !this.prey.isRemoved() && this.prey.level() == this.level() && this.cage != null && this.cage.holds(this.prey);
    }

    private static boolean canBash(LivingEntity prey) {
        return !prey.getType().is(Content.CANNOT_BE_CAGED) && prey.getBbWidth() <= 1.7F && prey.getBbHeight() <= 3.2F && !(prey instanceof ConstantanBlaze);
    }

    private void release() {
        if (this.cage != null) this.cage.fade();
        this.cage = null;
        if (this.prey != null) {
            if (this.prey.getVehicle() instanceof ForceField) this.prey.stopRiding();
            this.prey.resetFallDistance();
        }
        while (this.moves.phase() < 2) this.moves.nextPhase();
    }

    private void shrink(ServerLevel level, int ticks) {
        if (!this.isSqueezable()) {
            this.release();
            return;
        }
        this.cage.last(100);
        AABB end = this.cage.tight(this.prey.getBoundingBox());
        double t = Math.min(ticks / (double) SHRINK, 1), share = t * t * (3 - 2 * t);
        AABB room = new AABB(Mth.lerp(share, this.before.minX, end.minX), Mth.lerp(share, this.before.minY, end.minY), Mth.lerp(share, this.before.minZ, end.minZ),
                Mth.lerp(share, this.before.maxX, end.maxX), Mth.lerp(share, this.before.maxY, end.maxY), Mth.lerp(share, this.before.maxZ, end.maxZ));
        this.cage.fit(room);
        if (ticks < SHRINK) return;
        this.hits = 0;
        this.floor = this.prey.getY();
        if (canBash(this.prey)) {
            this.prey.stopRiding();
            this.prey.ejectPassengers();
            this.prey.startRiding(this.cage.lid(), true);
            this.cage.lock();
        }
        this.moves.nextPhase();
    }

    private void bash(ServerLevel level, int ticks) {
        if (!this.isSqueezable()) {
            this.release();
            return;
        }
        this.cage.last(100);
        if (this.prey.getVehicle() != this.cage.lid()) {
            // Too big for that, so it only holds them.
            if (canBash(this.prey) || ticks >= HOLD) this.release();
            return;
        }
        // The first tick of a phase is number 1.
        int into = (ticks - 1) % BASH;
        if (into == 0) {
            double free = this.free();
            this.ceiling = free < CEILING;
            this.lift = this.ceiling ? free : LIFT;
        }
        double y = this.floor + height(into) * this.lift;
        AABB box = this.prey.getBoundingBox();
        this.cage.fit(this.cage.tight(box.move(0, y - box.minY, 0)));
        this.prey.resetFallDistance();
        if (into == TOP && this.ceiling) this.hit(level, y + this.prey.getBbHeight() + 0.2, y + this.prey.getBbHeight());
        if (into == BOTTOM) this.hit(level, this.floor - 0.2, this.floor);
        if (into == BASH - 1 && this.hits >= HITS) this.release();
    }

    /** How far whom it holds can go up. */
    private double free() {
        AABB box = this.prey.getBoundingBox().deflate(0.01);
        for (double up = 0; up < CEILING; up += 0.0625) if (!this.level().noBlockCollision(this.prey, box.move(0, up + 0.0625, 0))) return up;
        return CEILING;
    }

    private void hit(ServerLevel level, double block, double y) {
        if (this.hits++ >= HITS) return;
        BlockState state = level.getBlockState(BlockPos.containing(this.prey.getX(), block, this.prey.getZ()));
        if (!state.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), this.prey.getX(), y, this.prey.getZ(), 24, 0.35, 0.05, 0.35, 0.15);
        level.playSound(null, this.prey.getX(), y, this.prey.getZ(), Content.CONSTANTAN_SLAM.get(), this.getSoundSource(), 1.2F, 0.96F + this.random.nextFloat() * 0.1F);
        this.prey.hurt(this.damageSources().source(Content.BASHED, this), DAMAGE);
        this.jolt();
    }

    // Keeping itself safe

    @Nullable
    private LivingEntity threat() {
        LivingEntity target = this.getTarget(), other = this.getLastHurtByMob();
        LivingEntity threat = target != null && target.isAlive() ? target : other != null && other.isAlive() ? other : null;
        return threat != null && this.distanceTo(threat) < 32 ? threat : null;
    }

    private void hide(ServerLevel level) {
        float share = this.getHealth() / this.getMaxHealth();
        if (this.hides && share >= WELL) {
            this.hides = this.replaces = false;
            this.unmark(0);
            if (this.fort != null) this.fort.fade();
            this.fort = null;
            return;
        }
        LivingEntity threat = this.threat();
        // Whom it has got hold of is the smaller problem.
        if (!this.hides && (share > LOW || threat == null || this.moves.is(Move.CRUSH))) return;
        if (!this.hides) {
            this.hides = true;
            this.mark(0, 0);
            this.drop();
            this.prey = null;
            if (!this.moves.idle()) this.moves.end();
            this.rest = 0;
        }
        if (this.fort == null) {
            this.fort = threat == null ? null : this.passage(threat);
            if (this.fort == null) this.fort = Cage.around(this, this);
            this.post = this.position();
        }
        // In a passage one wall is enough, as long as nobody gets there from the other side.
        if (this.tickCount % 10 == 0 && this.fort.sides() == 1 && this.fort.isClosed() && threat != null && !this.fort.separates(Combat.center(this), Combat.center(threat)) && this.hasLineOfSight(threat)) {
            this.fort.fade();
            this.fort = Cage.around(this, this);
            this.post = this.position();
        }
        this.fort.last(60);
        Vec3 way = this.post.subtract(this.position());
        this.hover().drive(way.scale(Math.min(1, 0.2 / Math.max(way.length(), 0.2))).scale(0.3));
        if (this.isReady() && !this.fort.isClosed()) this.squeeze();
    }

    /** If there is only a narrow way between somebody and itself: a wall that closes it. */
    @Nullable
    private Cage passage(LivingEntity threat) {
        Vec3 way = threat.position().subtract(this.position());
        Direction ahead = Direction.getNearest(way.x, 0, way.z), right = ahead.getClockWise();
        Vec3 out = Vec3.atLowerCornerOf(ahead.getNormal()), middle = Combat.center(this).add(out.scale(AWAY));
        if (way.dot(out) < AWAY || !Combat.isClear(this, Combat.center(this), middle)) return null;
        double up = Cage.free(this, middle, Direction.UP, Cage.SIZE), down = Cage.free(this, middle, Direction.DOWN, Cage.SIZE);
        if (up + down > Cage.SIZE + 0.01) return null;
        double most = 0, least = 0;
        for (double y = middle.y - down + 0.3; y < middle.y + up; y += 0.5) {
            Vec3 at = new Vec3(middle.x, y, middle.z);
            most = Math.max(most, Cage.free(this, at, right, Cage.SIZE));
            least = Math.max(least, Cage.free(this, at, right.getOpposite(), Cage.SIZE));
        }
        if (most + least > Cage.SIZE + 0.01) return null;
        Vec3 center = middle.add(Vec3.atLowerCornerOf(right.getNormal()).scale((most - least) / 2)).subtract(out.scale(Cage.SIZE / 2));
        double y = middle.y - down;
        return Cage.barrier(this, new AABB(center.x - Cage.SIZE / 2, y, center.z - Cage.SIZE / 2, center.x + Cage.SIZE / 2, y + Cage.SIZE, center.z + Cage.SIZE / 2), ahead);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.tickCount % HEAL == 0) this.heal(1);
        this.hide(level);
    }

    @Override
    protected float spinSpeed() {
        return switch (this.moves.current()) {
            case CRUSH -> 0.25F;
            case WALL -> 0.4F;
            default -> this.isHiding() ? 1.4F : 1;
        };
    }
}

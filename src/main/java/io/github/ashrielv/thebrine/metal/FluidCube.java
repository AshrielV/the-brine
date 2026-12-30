package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.Set;

/** A piece of a pool that floats through the air. As soon as the blaze that has fetched it lets go, it falls, and turns back into blocks where it lands. Its position is that of its middle. */
public class FluidCube extends Entity {
    private static final EntityDataAccessor<BlockState> SOURCE = SynchedEntityData.defineId(FluidCube.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Integer> AMOUNT = SynchedEntityData.defineId(FluidCube.class, EntityDataSerializers.INT);
    private static final double GRAVITY = 0.05, FASTEST = 1.6;
    /** How many places it looks at to find room for itself, how far away it is forgotten, and for how many ticks it falls at most. */
    private static final int LOOKS = 3000, FALL = 1200;
    private static final int SETTLING = 4;
    private static final double FORGOTTEN = 160;

    @Nullable
    private CopperSiphon holder;
    private int falling;
    /** Ticks since it has become blocks. It stays for as long as clients need until they show those. */
    private int landed;
    /** How large it looks. It does not jump from one size to the next. */
    private float edge = -1, edgeO;
    /** Only on clients: for how many ticks it has been turning, and how fast it does by now. */
    private float turned, turnedO, pace;

    public FluidCube(EntityType<? extends FluidCube> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    FluidCube(ServerLevel level, BlockState source, int amount, Vec3 middle) {
        this(Content.FLUID_CUBE.get(), level);
        this.entityData.set(SOURCE, source);
        this.entityData.set(AMOUNT, amount);
        this.setPos(middle);
        this.setOldPosAndRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SOURCE, Blocks.WATER.defaultBlockState());
        builder.define(AMOUNT, 0);
    }

    // What it is

    public BlockState source() {
        return this.entityData.get(SOURCE);
    }

    public Fluid fluid() {
        return this.source().getFluidState().getType();
    }

    /** In mB. */
    public int amount() {
        return this.entityData.get(AMOUNT);
    }

    void setAmount(int amount) {
        this.entityData.set(AMOUNT, amount);
    }

    public Vec3 middle() {
        return this.position();
    }

    public Vec3 middle(float partialTick) {
        return this.getPosition(partialTick);
    }

    /** How long its edges are, in blocks. */
    public double edge() {
        return Math.cbrt(this.amount() / (double) PrismEntity.BUCKET);
    }

    public float edge(float partialTick) {
        return Mth.lerp(partialTick, this.edgeO, this.edge);
    }

    /** For how many ticks it has been turning. */
    public float turned(float partialTick) {
        return Mth.lerp(partialTick, this.turnedO, this.turned);
    }

    // Who has it

    void setHolder(@Nullable CopperSiphon holder) {
        this.holder = holder;
    }

    boolean isHeldBy(CopperSiphon siphon) {
        return this.holder == siphon && !this.isRemoved();
    }

    void pull(Vec3 way) {
        this.setPos(this.position().add(way));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.landed > 0) {
                if (this.landed++ >= SETTLING) this.discard();
                return;
            }
            // Its pylon may be gone without a word.
            if (this.holder != null && (this.holder.pylon().level() != level || !level.isLoaded(this.holder.pylon().pos()) || Pylon.at(level, this.holder.pylon().pos()) != this.holder.pylon())) this.holder = null;
            if (this.holder == null) this.fall(level);
            return;
        }
        float now = (float) this.edge();
        if (this.edge < 0) this.edge = now;
        this.edgeO = this.edge;
        this.edge += (now - this.edge) * 0.4F;
        // It comes out of the pool as straight as it has been in there.
        this.turnedO = this.turned;
        this.pace = Math.min(this.pace + (this.tickCount > CopperSiphon.FETCH ? 0.05F : 0), 1);
        this.turned += this.pace;
    }

    // Falling

    private void fall(ServerLevel level) {
        // Spectators may watch as well.
        if (++this.falling > FALL || level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), FORGOTTEN, null) == null) {
            this.discard();
            return;
        }
        double speed = Math.min(this.getDeltaMovement().y == 0 ? GRAVITY : -this.getDeltaMovement().y + GRAVITY, FASTEST), half = this.edge() / 2, near = Math.max(half - 0.2, 0);
        BlockHitResult ground = null;
        double nearest = Double.MAX_VALUE;
        // Below its middle and its corners.
        for (int i = 0; i < 5; i++) {
            Vec3 from = this.position().add(i == 0 ? 0 : (i & 1) == 0 ? near : -near, 0, i == 0 ? 0 : i > 2 ? near : -near), to = from.subtract(0, half + speed, 0);
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.MISS) continue;
            double far = SubLevels.real(level, hit).getLocation().distanceTo(from);
            if (far >= nearest) continue;
            nearest = far;
            ground = hit;
        }
        if (ground != null) {
            this.land(level, ground);
            return;
        }
        this.setDeltaMovement(0, -speed, 0);
        this.setPos(this.position().subtract(0, speed, 0));
    }

    /** Fills the room above where it has hit something, which may be on a ship. */
    private void land(ServerLevel level, BlockHitResult hit) {
        this.landed = 1;
        this.setDeltaMovement(Vec3.ZERO);
        int buckets = this.amount() / PrismEntity.BUCKET;
        Fluid fluid = this.fluid();
        Vec3 at = SubLevels.real(level, hit).getLocation();
        this.playSound(fluid.is(FluidTags.LAVA) ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.6F, 0.7F);
        level.sendParticles(fluid.is(FluidTags.LAVA) ? ParticleTypes.LAVA : ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, 30 + buckets, this.edge() / 2, 0.3, this.edge() / 2, 0.2);
        BlockPos start = hit.getBlockPos().relative(hit.getDirection());
        FluidStack bucket = new FluidStack(fluid, PrismEntity.BUCKET);
        if (fluid.getFluidType().isVaporizedOnPlacement(level, start, bucket)) {
            this.playSound(SoundEvents.FIRE_EXTINGUISH, 0.8F, 2);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 20 + buckets, this.edge() / 2, 0.4, this.edge() / 2, 0.02);
            this.discard();
            return;
        }
        this.pour(level, start, hit.getDirection(), buckets);
    }

    /** Makes cubes, or what comes closest to one. */
    static Comparator<BlockPos> around(BlockPos middle) {
        return Comparator.<BlockPos>comparingInt(pos -> Math.max(Math.abs(pos.getX() - middle.getX()), Math.max(Math.abs(pos.getY() - middle.getY()), Math.abs(pos.getZ() - middle.getZ())))).thenComparingDouble(pos -> pos.distSqr(middle));
    }

    /** The places nearest to where its middle would be on the ground, as far as it could flow there. */
    private void pour(ServerLevel level, BlockPos start, Direction up, int buckets) {
        BlockPos middle = start.relative(up, Math.max((int) (this.edge() / 2 - 0.5), 0));
        PriorityQueue<BlockPos> open = new PriorityQueue<>(around(middle));
        Set<BlockPos> known = new HashSet<>(Set.of(start));
        BlockState source = this.source().getBlock().defaultBlockState();
        open.add(start);
        for (int looks = 0; looks < LOOKS && !open.isEmpty() && buckets > 0; looks++) {
            BlockPos pos = open.poll();
            BlockState there = level.getBlockState(pos);
            boolean same = there.getBlock() instanceof LiquidBlock && there.getFluidState().getType().isSame(this.fluid());
            if (!same && !there.canBeReplaced(this.fluid()) || !level.isInWorldBounds(pos)) continue;
            if (!same || !there.getFluidState().isSource()) {
                if (!there.isAir() && !same) level.destroyBlock(pos, true, this);
                level.setBlock(pos, source, Block.UPDATE_ALL);
                buckets--;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (level.isLoaded(next) && known.add(next)) open.add(next);
            }
        }
    }

    // Nobody can do anything to it

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 192 * 192;
    }
}

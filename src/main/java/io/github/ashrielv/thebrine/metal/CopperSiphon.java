package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import io.github.ashrielv.thebrine.compat.Road;

/**
 * With a signal it looks for water where the nozzle points, and takes a cube of it out of there. Its rods fetch that and bring it to the nozzle, where it goes into the chamber.
 * One that is fueled takes a larger cube, of any liquid, but it lets go of that when the signal is gone.
 */
public final class CopperSiphon extends PrismPower {
    private static final String LOAD = "Load", BUCKETS = "Buckets";
    private static final double RANGE = 64;
    /** How far to each side the cube reaches from its middle, in blocks. */
    private static final int HALF = 1, FUELED_HALF = 2;
    /** How many blocks of a pool it looks at, and how far to each side, as a shallow one is wider than the cube. */
    private static final int LOOKS = 2000, WIDEST = 8;
    /** Ticks until its rods are there and until they are back again, how fast the cube moves, and how much goes into the chamber in a tick. */
    public static final int FETCH = 14;
    private static final int RETURN = 14, FLOW = 750;
    private static final double SPEED = 0.9, NEAR = 0.35, LOST = 128;
    /** How far the middle of the cube stays away from the nozzle, compared to its edges: it turns, and its corners need some room. */
    private static final double REACH = 0.72;

    @Nullable
    private FluidCube cube;
    private int since, back;
    /** What it had when the world was saved. */
    @Nullable
    private BlockState saved;
    private int savedAmount;
    // Only on clients: the cube, where it has been when they last saw it, seen from the pylon, and how much the rods are there.
    private int shown = -1;
    private Vec3 seen = CHAMBER;
    private float seenSize;
    private final Fade out = new Fade(1F / FETCH, 0);

    public CopperSiphon(Pylon pylon) {
        super(pylon);
    }

    /** Whether it would take this. With nothing but its rods that is only water, and all in its chamber has to be the same. */
    public boolean takes(FluidState fluid) {
        Level level = this.pylonLevel();
        PrismEntity chamber = level == null ? null : this.chamber(level);
        if (chamber == null || chamber.tank().getSpace() < PrismEntity.BUCKET || !this.pylon().isFueled() && !this.pylon().hasFuel() && !fluid.is(FluidTags.WATER)) return false;
        return chamber.tank().isEmpty() || fluid.getType().isSame(chamber.tank().getFluid().getFluid());
    }

    @Override
    public boolean isBusy() {
        return this.cube != null;
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 mouth = this.ahead(level, 0.05);
        CopperBlaze self = this.self(level, CopperBlaze.class, mouth);
        PrismEntity chamber = this.chamber(level);
        if (self == null || chamber == null) return this.pause(level, true);
        this.restore(level);
        if (this.cube != null && (!this.cube.isHeldBy(this) || this.cube.position().distanceTo(mouth) > LOST * this.might())) this.release(level);
        if (this.cube == null) {
            if (this.back > 0) this.back--;
            else if (this.isSignaled()) this.grab(level, self, chamber, mouth, fueled);
            return true;
        }
        // It holds the larger ones only as long as it is told to.
        if (fueled && !this.isSignaled()) {
            this.release(level);
            return true;
        }
        this.since++;
        if (this.since >= FETCH) this.pull(level, chamber, mouth);
        return true;
    }

    // Taking it

    private void grab(ServerLevel level, CopperBlaze self, PrismEntity chamber, Vec3 mouth, boolean fueled) {
        // Without any room there is no use in it.
        FluidStack inside = chamber.tank().getFluid();
        if (chamber.tank().getSpace() < PrismEntity.BUCKET || !this.isStruck() && level.getGameTime() % 5 != 0) return;
        Vec3 aim = this.aim(level), end = mouth;
        double range = RANGE * this.might();
        while (end.distanceTo(mouth) < range - 0.01 && Road.isThere(level, mouth.add(aim.scale(Math.min(end.distanceTo(mouth) + 8, range))))) end = mouth.add(aim.scale(Math.min(end.distanceTo(mouth) + 8, range)));
        BlockHitResult hit = level.clip(new ClipContext(mouth, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, self));
        if (hit.getType() == HitResult.Type.MISS) return;
        FluidState there = level.getFluidState(hit.getBlockPos());
        if (there.isEmpty() || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof LiquidBlock) || !fueled && !there.is(FluidTags.WATER)) return;
        Fluid fluid = there.getType();
        if (!inside.isEmpty() && !fluid.isSame(inside.getFluid())) return;
        int usual = (fueled ? FUELED_HALF : HALF) * 2 + 1, most = usual * usual * usual * this.might(), half = (int) Math.cbrt(most + 0.5) / 2;
        // On a ship, down is somewhere else.
        Vec3 way = SubLevels.turnInside(level, hit.getBlockPos(), aim);
        Direction in = Direction.getNearest(way.x, way.y, way.z);
        List<BlockPos> cells = section(level, hit.getBlockPos(), hit.getBlockPos().relative(in, half), fluid, most, this.might());
        if (cells.isEmpty()) return;
        BlockState source = level.getBlockState(cells.getFirst());
        Vec3 sum = Vec3.ZERO;
        for (BlockPos cell : cells) sum = sum.add(Vec3.atCenterOf(cell));
        for (BlockPos cell : cells) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Vec3 middle = sum.scale(1.0 / cells.size());
        middle = SubLevels.outside(level, BlockPos.containing(middle), middle);
        this.hold(level, source, cells.size() * PrismEntity.BUCKET, middle);
        play(level, middle, Content.COPPER_DIP.get(), 1.5F, 0.6F);
        play(level, mouth, SoundEvents.TRIDENT_RETURN, 1, 0.8F);
    }

    /** As much of the pool as there is of it around this place, the nearest blocks first. All of it hangs together with where it has been hit. */
    private static List<BlockPos> section(ServerLevel level, BlockPos start, BlockPos middle, Fluid fluid, int most, int might) {
        double widest = WIDEST * Math.sqrt(might);
        PriorityQueue<BlockPos> open = new PriorityQueue<>(FluidCube.around(middle));
        Set<BlockPos> known = new HashSet<>(Set.of(start));
        List<BlockPos> found = new ArrayList<>();
        open.add(start);
        for (int looks = 0; looks < LOOKS * might && !open.isEmpty() && found.size() < most; looks++) {
            BlockPos pos = open.poll();
            FluidState there = level.getFluidState(pos);
            if (there.isEmpty() || !there.getType().isSame(fluid)) continue;
            if (there.isSource() && level.getBlockState(pos).getBlock() instanceof LiquidBlock) found.add(pos);
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (Math.max(Math.abs(next.getX() - middle.getX()), Math.abs(next.getZ() - middle.getZ())) <= widest && level.isLoaded(next) && known.add(next)) open.add(next);
            }
        }
        return found;
    }

    private void hold(ServerLevel level, BlockState source, int amount, Vec3 middle) {
        this.cube = new FluidCube(level, source, amount, middle);
        this.cube.setHolder(this);
        level.addFreshEntity(this.cube);
        this.since = 0;
        this.spread();
    }

    // Bringing it home

    private void pull(ServerLevel level, PrismEntity chamber, Vec3 mouth) {
        FluidCube cube = this.cube;
        Vec3 aim = this.aim(level), goal = mouth.add(aim.scale(cube.edge() * REACH)), way = goal.subtract(cube.middle());
        double distance = way.length();
        // It keeps up with the ship once it is there.
        if (distance > NEAR) {
            cube.pull(way.scale(Math.min(Math.max(distance * 0.14, Math.min(distance, 0.12)), SPEED * this.swell() * Math.min((this.since - FETCH) / 12.0, 1)) / distance));
            if (distance > NEAR + 1) return;
        } else cube.pull(way);
        FluidStack some = new FluidStack(cube.fluid(), Math.min(FLOW * this.might(), cube.amount()));
        int poured = chamber.tank().fill(some, IFluidHandler.FluidAction.EXECUTE);
        if (poured <= 0) return;
        cube.setAmount(cube.amount() - poured);
        if (this.since % 6 == 0) play(level, mouth, fillSound(cube.fluid()), 0.8F, 0.7F + 0.6F * chamber.tank().getFluidAmount() / PrismEntity.CAPACITY);
        if (cube.amount() > 0) return;
        cube.discard();
        this.letGo();
    }

    private static SoundEvent fillSound(Fluid fluid) {
        return fluid.is(FluidTags.LAVA) ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL;
    }

    /** It falls from wherever it is. */
    private void release(ServerLevel level) {
        if (this.cube == null) return;
        if (this.cube.isHeldBy(this)) this.cube.setHolder(null);
        play(level, this.cube.position(), Content.COPPER_OPEN.get(), 1, 0.8F);
        this.letGo();
    }

    private void letGo() {
        this.cube = null;
        this.back = RETURN;
        this.spread();
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.restore(level);
        this.release(level);
        if (this.back > 0) this.back--;
        return this.back > 0;
    }

    @Override
    public void end(ServerLevel level) {
        this.restore(level);
        this.release(level);
        this.back = 0;
    }

    /** There is a copy of it, which makes its own. */
    @Override
    public void forgetLoads() {
        if (this.cube != null) this.cube.discard();
        this.cube = null;
        this.saved = null;
    }

    // Looks

    @Override
    protected Hum hum(Level level, boolean fueled) {
        return this.shown >= 0 && level.getEntity(this.shown) instanceof FluidCube cube ? new Hum(Content.PRISM_BUBBLES.get(), cube.edge() > 3 ? 1.5F : 1, cube.middle(), cube.middle()) : null;
    }

    /** From 0 for around the chamber to 1 for around the cube. */
    public float out(float partialTick) {
        return this.out.get(partialTick);
    }

    /** Where the cube is right now, seen from the corner of the pylon. It is still known after it is gone. */
    public Vec3 cube(Level level, float partialTick) {
        if (this.shown >= 0 && level.getEntity(this.shown) instanceof FluidCube cube) {
            this.seen = SubLevels.insideShown(level, this.pos(), cube.middle(partialTick), partialTick).subtract(Vec3.atLowerCornerOf(this.pos()));
            this.seenSize = cube.edge(partialTick);
        }
        return this.seen;
    }

    /** How large that is, in blocks. */
    public float size() {
        return this.seenSize;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.cube == null ? 0 : this.cube.getId() + 1);
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.shown = buffer.readVarInt() - 1;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        Level level = this.pylonLevel();
        this.out.tick(level != null && this.shown >= 0 && level.getEntity(this.shown) instanceof FluidCube ? 1 : 0);
    }

    @Override
    public AABB extent() {
        AABB near = super.extent();
        return this.out(1) <= 0 ? near : near.minmax(AABB.ofSize(this.seen, this.seenSize + 3, this.seenSize + 3, this.seenSize + 3));
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        BlockState load = this.cube != null ? this.cube.source() : this.saved;
        if (load == null) return;
        tag.put(LOAD, NbtUtils.writeBlockState(load));
        tag.putInt(BUCKETS, this.cube != null ? this.cube.amount() : this.savedAmount);
    }

    @Override
    public void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(LOAD) || this.cube != null) return;
        this.saved = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound(LOAD));
        this.savedAmount = tag.getInt(BUCKETS);
    }

    /** The cube itself is not saved, so it comes back in front of the nozzle. */
    private void restore(ServerLevel level) {
        if (this.saved == null) return;
        BlockState source = this.saved;
        this.saved = null;
        if (this.cube != null || !(source.getBlock() instanceof LiquidBlock) || this.savedAmount <= 0) return;
        this.hold(level, source, this.savedAmount, this.ahead(level, Math.cbrt(this.savedAmount / (double) PrismEntity.BUCKET) * REACH));
        this.since = FETCH;
    }
}

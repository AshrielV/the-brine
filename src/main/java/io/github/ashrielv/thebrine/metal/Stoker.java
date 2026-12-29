package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/** An iron blaze in a pylon strikes its rods together, and the heat of that jumps over to furnaces and the like. Their fuel lasts twice as long, see {@link Thrift}. If it is fueled, it does that for several of them. */
public final class Stoker extends CagedBlaze {
    private static final String HEARTHS = "Hearths", EDGE = "_edge";
    /** How far away they can be, how many of them anybody can choose, and how many have help if it is fueled. */
    public static final int REACH = 9, MOST = 128, STRONG = 9;
    /** Ticks from one blow to the next, and when it comes. */
    public static final int BEAT = 60, STRIKE = 20;
    /** How often it looks which of them are there, in ticks. */
    private static final int LOOK = 10;
    /** Where its rods meet, if the pylon stands on the ground. */
    public static final Vec3 ANVIL = new Vec3(0.5, 1.3, 0.5);

    /** Seen from the pylon, in the order in which somebody has chosen them. */
    private List<BlockPos> hearths = List.of();
    /** Those of them that have help now. */
    private List<BlockPos> warm = List.of();
    private boolean fueled, stale = true;

    public Stoker(Pylon pylon) {
        super(pylon);
    }

    // What makes heat

    /**
     * Where the machine is that somebody clicks on, or null if that has nothing to do with heat. Large ones are in one of their blocks.
     * It is one if it is a furnace, if there is a tag that says so, if it has a clock for its fuel, or if it holds things and can be lit.
     */
    @Nullable
    public static BlockPos hearth(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(state.getBlock())) return hearth(level, pos.below());
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) return makesHeat(level, pos, state, entity) ? pos.immutable() : null;
        // The rim of the large machines of Embers.
        ResourceLocation name = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!name.getPath().endsWith(EDGE)) return null;
        Block middle = BuiltInRegistries.BLOCK.get(name.withPath(path -> path.substring(0, path.length() - EDGE.length())));
        if (!middle.defaultBlockState().is(Content.HEAT_PRODUCERS)) return null;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) if (level.getBlockState(near).is(middle)) return hearth(level, near.immutable());
        return null;
    }

    private static boolean makesHeat(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
        if (entity instanceof AbstractFurnaceBlockEntity || entity instanceof Thrift.Own || state.is(Content.HEAT_PRODUCERS)) return true;
        return state.hasProperty(BlockStateProperties.LIT) && (entity instanceof Container || level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null);
    }

    /** @param place seen from the pylon */
    public static boolean isWithinReach(BlockPos place) {
        return place.closerThan(BlockPos.ZERO, REACH + 0.5);
    }

    /** @param hearths seen from the pylon */
    public void setHearths(List<BlockPos> hearths) {
        this.hearths = hearths.stream().filter(Stoker::isWithinReach).map(BlockPos::immutable).distinct().limit(MOST).toList();
        this.stale = true;
    }

    /** Seen from the pylon. */
    public List<BlockPos> hearths() {
        return this.hearths;
    }

    /** Those that have help now, seen from the pylon. */
    public List<BlockPos> warm() {
        return this.warm;
    }

    // Working

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        if (this.stale || fueled != this.fueled || level.getGameTime() % LOOK == 0) {
            this.stale = false;
            this.fueled = fueled;
            // One that is gone makes room for the next one.
            this.warm(this.hearths.stream().filter(place -> this.pos().offset(place).equals(hearth(level, this.pos().offset(place)))).limit(fueled ? STRONG : 1).toList());
        }
        if (this.warm.isEmpty()) return false;
        for (BlockPos place : this.warm) Thrift.help(level, this.pos().offset(place));
        this.ticks = (this.ticks + 1) % BEAT;
        if (this.ticks == 0) this.spread();
        if (this.ticks == STRIKE) {
            Vec3 at = this.outside(level, this.place(ANVIL));
            play(level, at, SoundEvents.CHAIN_HIT, 0.6F, 0.6F + level.random.nextFloat() * 0.1F);
            play(level, at, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
        }
        return true;
    }

    private void warm(List<BlockPos> warm) {
        if (warm.equals(this.warm)) return;
        this.warm = warm;
        if (warm.isEmpty()) this.ticks = -1;
        this.spread();
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        this.warm(List.of());
        this.stale = true;
        return false;
    }

    // Moving and saving

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        this.setHearths(this.hearths.stream().map(turned).toList());
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.hearths.isEmpty()) tag.put(HEARTHS, new LongArrayTag(this.hearths.stream().mapToLong(BlockPos::asLong).toArray()));
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.setHearths(Arrays.stream(tag.getLongArray(HEARTHS)).mapToObj(BlockPos::of).toList());
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        this.writeTicks(buffer);
        buffer.writeCollection(this.warm, (to, place) -> to.writeBlockPos(place));
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.readTicks(buffer);
        this.warm = List.copyOf(buffer.readCollection(ArrayList::new, from -> from.readBlockPos()));
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        if (this.ticks < 0) return;
        // The next blow begins when the server says so.
        if (this.ticks < BEAT - 1) this.ticks++;
        Level level = this.pylonLevel();
        if (level == null) return;
        if (this.ticks == STRIKE) {
            Vec3 at = Vec3.atLowerCornerOf(this.pos()).add(this.place(ANVIL));
            for (int i = 0; i < 9; i++) level.addParticle(Glint.spark(Metal.IRON, 0.8F), at.x, at.y, at.z, level.random.nextGaussian() * 0.07, 0.05 + level.random.nextDouble() * 0.09, level.random.nextGaussian() * 0.07);
        }
        for (BlockPos place : this.warm) {
            if (this.ticks != (int) this.arrival(place)) continue;
            BlockPos hearth = this.pos().offset(place);
            for (int i = 0; i < 8; i++) {
                double along = level.random.nextDouble() * 1.1 - 0.05, side = (i & 1) == 0 ? -0.06 : 1.06;
                level.addParticle(Glint.flame(Metal.IRON, 0.8F), hearth.getX() + (i & 2) / 2 * (along - side) + side, hearth.getY() + 0.1 + level.random.nextDouble() * 0.5, hearth.getZ() + (i & 2) / 2 * (side - along) + along, 0, 0.03, 0);
            }
        }
    }

    /** At which tick of a beat the heat gets to one of them. */
    public float arrival(BlockPos place) {
        return STRIKE + 7 + (float) Math.sqrt(place.distSqr(BlockPos.ZERO));
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-0.5, 0, -0.5, 1.5, 2.2, 1.5));
        for (BlockPos place : this.warm) box = box.minmax(new AABB(place).inflate(0.2));
        return this.warm.isEmpty() ? box : box.inflate(0, 1.5, 0);
    }
}

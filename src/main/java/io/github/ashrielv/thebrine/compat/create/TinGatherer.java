package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Scavengers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/** A tin blaze in a pylon fills a chest, or anything else that a mechanical arm puts things into. Its panel is a filter. */
public final class TinGatherer extends Scavengers {
    private static final String CHEST = "Chest";
    private final WorkingPylon pylon;
    /** Seen from the pylon, or null if nobody has chosen one. */
    @Nullable
    private BlockPos chest;
    /** What the arms of Create would do there, if they would do anything. */
    @Nullable
    private ArmInteractionPoint point;
    @Nullable
    private ArmBlockEntity arm;

    TinGatherer(WorkingPylon pylon) {
        super(pylon.pylon());
        this.pylon = pylon;
    }

    /** Whether there is something at this place that takes things. */
    static boolean isChest(Level level, BlockPos pos) {
        return ArmInteractionPoint.isInteractable(level, pos, level.getBlockState(pos)) || storage(level, pos) != null;
    }

    @Nullable
    private static IItemHandler storage(Level level, BlockPos pos) {
        IItemHandler storage = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        return storage != null ? storage : level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    static boolean isWithin(BlockPos place, int reach) {
        return place.distSqr(BlockPos.ZERO) <= reach * reach;
    }

    /** @param chest seen from the pylon */
    void setChest(@Nullable BlockPos chest) {
        this.chest = chest;
        this.point = null;
        this.pylon.setChanged();
    }

    /** Where it is, also on clients. */
    @Nullable
    BlockPos target() {
        return this.chest == null ? null : this.pylon.getBlockPos().offset(this.chest);
    }

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        if (this.chest != null) this.setChest(turned.apply(this.chest));
    }

    // What the rods need to know

    @Override
    protected boolean isReady(ServerLevel level, int reach) {
        BlockPos pos = this.target();
        if (pos == null || !isWithin(this.chest, reach) || !level.isLoaded(pos)) return false;
        if (this.point == null || !this.point.isValid()) this.point = ArmInteractionPoint.create(level, pos, level.getBlockState(pos));
        return this.point != null || storage(level, pos) != null;
    }

    @Override
    protected BlockPos chest() {
        return this.pylon.getBlockPos().offset(this.chest);
    }

    @Override
    protected Vec3 mouth(ServerLevel level) {
        BlockPos pos = this.chest();
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getCollisionShape(level, pos);
        return SubLevels.outside(level, pos, Vec3.atLowerCornerOf(pos).add(0.5, (shape.isEmpty() ? 0.5 : shape.max(Direction.Axis.Y)) + 0.1, 0.5));
    }

    @Override
    protected ItemStack insert(ServerLevel level, ItemStack stack, boolean simulate) {
        if (this.point != null) {
            if (this.arm == null || this.arm.getLevel() != level) this.arm = NickelArm.standIn(level, this.pylon.getBlockPos());
            return this.point.insert(this.arm, stack, simulate);
        }
        IItemHandler storage = storage(level, this.chest());
        return storage == null ? stack : ItemHandlerHelper.insertItemStacked(storage, stack, simulate);
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        FilteringBehaviour filter = this.pylon.getBehaviour(FilteringBehaviour.TYPE);
        return filter == null || filter.test(stack);
    }

    @Override
    public void end(ServerLevel level) {
        super.end(level);
        // So that the point forgets about it.
        if (this.arm != null) this.arm.setRemoved();
        this.arm = null;
    }

    // Saving

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        if (this.chest != null) tag.put(CHEST, NbtUtils.writeBlockPos(this.chest));
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        this.chest = NbtUtils.readBlockPos(tag, CHEST).orElse(null);
        this.point = null;
    }
}

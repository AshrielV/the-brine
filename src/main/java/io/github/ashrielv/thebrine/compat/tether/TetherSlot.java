package io.github.ashrielv.thebrine.compat.tether;

import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The two frames next to each other on the plaques at the base of a tether, which are on two of its sides. */
final class TetherSlot extends CenteredSideValueBoxTransform {
    private final double along;

    /** @param left whether it is the left one for somebody in front of it */
    TetherSlot(boolean left) {
        super((state, side) -> side.getAxis() == state.getValue(BlazeTether.PANELS));
        this.along = left ? 4 : 12;
    }

    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(this.along, 3, 16.5);
    }

    /** Both of them are close to each other. */
    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
        Vec3 offset = this.getLocalOffset(level, pos, state);
        return offset != null && this.isSideActive(state, this.getSide()) && hit.distanceTo(offset) < this.getScale() / 2;
    }
}

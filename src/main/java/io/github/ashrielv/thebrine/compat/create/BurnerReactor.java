package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import io.github.ashrielv.thebrine.metal.Reactor;
import io.github.ashrielv.thebrine.metal.Thrift;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/** A uranium blaze in a pylon heats basins, boilers and blaze burners. */
public final class BurnerReactor extends Reactor {
    private final WorkingPylon pylon;

    BurnerReactor(WorkingPylon pylon) {
        super(pylon.pylon());
        this.pylon = pylon;
    }

    /** Whether there is a blaze burner at this place that has somebody in it. */
    static boolean isBurner(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity;
    }

    @Override
    protected int heatLeft(ServerLevel level, BlockPos pos) {
        if (!isBurner(level, pos)) return -1;
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof Irradiated burner)) return 0;
        // Its clock only runs at half the speed while an iron blaze helps it.
        return burner.theBrine$irradiation() * (Thrift.isHelped(entity) ? 2 : 1);
    }

    @Override
    protected void superheat(ServerLevel level, BlockPos pos, int ticks) {
        if (level.getBlockEntity(pos) instanceof Irradiated burner) burner.theBrine$irradiate(ticks);
    }

    @Override
    protected void stoke(ServerLevel level, boolean hot) {
        BlockPos pos = this.pylon.getBlockPos();
        HeatedBlocks.set(level, pos, pos.relative(this.pylon.pylon().mount().base()), hot);
    }

    @Override
    public void setBurners(List<BlockPos> burners) {
        super.setBurners(burners);
        this.pylon.setChanged();
    }
}

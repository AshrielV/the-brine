package io.github.ashrielv.thebrine.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** The ruins a Brine watches over, as the circle it swims around them. */
public record GuardPost(BlockPos center, int radius) {
    private static final int CLEARANCE = 3;

    static GuardPost around(BoundingBox ruins, int floor) {
        BlockPos center = ruins.getCenter();
        return new GuardPost(center.atY(floor), Math.max(ruins.getXSpan(), ruins.getZSpan()) / 2 + CLEARANCE);
    }

    boolean covers(BlockPos pos) {
        int reach = this.radius + CLEARANCE;
        return Math.abs(pos.getX() - this.center.getX()) <= reach && Math.abs(pos.getZ() - this.center.getZ()) <= reach;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Center", this.center.asLong());
        tag.putInt("Radius", this.radius);
        return tag;
    }

    public static GuardPost load(CompoundTag tag) {
        return new GuardPost(BlockPos.of(tag.getLong("Center")), tag.getInt("Radius"));
    }
}

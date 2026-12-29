package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/** One that sends something to blocks that somebody has chosen before they have put down its pylon. */
public abstract class LinkedBlaze extends CagedBlaze {
    private static final String LINKS = "Links";

    /** Seen from the pylon, in the order in which somebody has chosen them. */
    private List<BlockPos> links = List.of();

    protected LinkedBlaze(Pylon pylon) {
        super(pylon);
    }

    /** How many of them there can be. */
    protected abstract int most();

    /** How far away they can be at most. */
    protected abstract int reach();

    /** @param place seen from the pylon */
    public static boolean isWithin(BlockPos place, int range) {
        return place.closerThan(BlockPos.ZERO, range + 0.5);
    }

    /** @param links seen from the pylon */
    public void setLinks(List<BlockPos> links) {
        this.links = links.stream().filter(place -> isWithin(place, this.reach())).map(BlockPos::immutable).distinct().limit(this.most()).toList();
        this.pylon().setChanged();
    }

    /** Seen from the pylon. */
    public List<BlockPos> links() {
        return this.links;
    }

    @Override
    public void turn(UnaryOperator<BlockPos> turned) {
        this.setLinks(this.links.stream().map(turned).toList());
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!this.links.isEmpty()) tag.put(LINKS, new LongArrayTag(this.links.stream().mapToLong(BlockPos::asLong).toArray()));
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.links = Arrays.stream(tag.getLongArray(LINKS)).mapToObj(BlockPos::of).limit(this.most()).toList();
    }
}

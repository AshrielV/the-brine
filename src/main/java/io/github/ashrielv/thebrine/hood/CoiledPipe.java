package io.github.ashrielv.thebrine.hood;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** What comes out of a combinerator is too much for an ordinary pipe. This one is wrapped in brass, and carries it on into the side of another combinerator, and nowhere else. An ordinary one still takes a single blaze from there to a prism. It is only good for one output: a second one that gets into the same pipes blows them up. */
public class CoiledPipe extends CagedPipe {
    public static final MapCodec<CoiledPipe> CODEC = simpleCodec(CoiledPipe::new);

    public CoiledPipe(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends CoiledPipe> codec() {
        return CODEC;
    }

    @Override
    public boolean fits(BlockState there, Direction way) {
        return there.getBlock() instanceof BlazeCombinerator && (BlazeCombinerator.top(there) == way.getOpposite() || BlazeCombinerator.isInput(there, way));
    }

    @Override
    public boolean climbs() {
        return false;
    }
}

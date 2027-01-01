package io.github.ashrielv.thebrine.deck;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.kindle.Kindling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;

import java.util.Map;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.item.context.BlockPlaceContext;
import io.github.ashrielv.thebrine.kindle.Sparkling;

/** A jar with a sparkling in it, and four rods around that. Together with Sable and Create, a blaze tether takes it for a prism that is always ready, see {@link Tethers}. For everybody else it is a lamp. */
public class Foolglass extends CageBlock {
    public static final MapCodec<Foolglass> CODEC = simpleCodec(Foolglass::new);
    /** Whether there is a soul sparkling in it. Then all of it is blue, and like a soul lantern it is not as bright. */
    public static final BooleanProperty SOUL = BooleanProperty.create("soul");
    public static final int LIGHT = 15, SOUL_LIGHT = 10;
    /** What it points with, if it stands on the ground. */
    public static final Vec3 MUZZLE = new Vec3(0.5, 1, 0.5);
    private static final Map<Direction, VoxelShape> SHAPES = turned(Block.box(2.5, 0, 2.5, 13.5, 4, 13.5), Block.box(3, 4, 3, 13, 13, 13), Block.box(4, 13, 4, 12, 16, 12));

    public Foolglass(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(SOUL, false));
    }

    @Override
    protected MapCodec<? extends Foolglass> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SOUL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(SOUL, Sparkling.isBlue(context.getItemInHand().get(Content.SOUL.get())));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return Tethers.isLoaded() ? Tethers.newGlass(pos, state) : new Plain(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Now and then a spark gets past the cap. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(5) != 0) return;
        Vec3 at = mount(state).place(new Vec3(0.3 + random.nextDouble() * 0.4, 0.98, 0.3 + random.nextDouble() * 0.4)).add(Vec3.atLowerCornerOf(pos));
        level.addParticle(Kindling.spark(state.getValue(SOUL)), at.x, at.y, at.z, 0, 0.012 + random.nextFloat() * 0.01, 0);
        if (random.nextInt(12) == 0) level.playLocalSound(pos, Content.SPARKLING_AMBIENT.get(), SoundSource.BLOCKS, 0.35F, 1.2F + random.nextFloat() * 0.3F, false);
    }

    /** One that is only a lamp. */
    static class Plain extends CageEntity {
        Plain(BlockPos pos, BlockState state) {
            super(Content.FOOLGLASS_ENTITY.get(), pos, state);
        }

        @Override
        public void tick() {
        }
    }
}

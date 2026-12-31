package io.github.ashrielv.thebrine.deck;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;

import java.util.Map;

/** A slab with a little cage for a Flicker on it, which rises for whoever wants to steer. Then the rods around it turn with their eyes, and so do all blaze tethers that are linked to it. */
public class FlickeringHelm extends CageBlock {
    public static final MapCodec<FlickeringHelm> CODEC = simpleCodec(FlickeringHelm::new);
    /** Whether the cage is up. */
    public static final BooleanProperty RAISED = BooleanProperty.create("raised");
    public static final int LIGHT = 13;
    private static final VoxelShape SLAB = Block.box(0, 0, 0, 16, 4, 16);
    private static final Map<Direction, VoxelShape> LOW = turned(SLAB, Block.box(2, 4, 2, 14, 14, 14)), HIGH = turned(SLAB, Block.box(6, 4, 6, 10, 5, 10));

    public FlickeringHelm(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(RAISED, false));
    }

    @Override
    protected MapCodec<? extends FlickeringHelm> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RAISED);
    }

    /** Whether there is something solid where the cage wants to go. */
    public static boolean isCovered(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos above = pos.relative(state.getValue(FACING));
        return !level.getBlockState(above).getCollisionShape(level, above).isEmpty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player.isSecondaryUseActive() || !(level.getBlockEntity(pos) instanceof HelmEntity helm)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) helm.click(server);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HelmEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(RAISED) ? HIGH : LOW).get(state.getValue(FACING));
    }
}

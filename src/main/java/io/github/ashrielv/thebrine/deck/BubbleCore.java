package io.github.ashrielv.thebrine.deck;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.fluids.FluidUtil;

/** A cage for a brine. With water and a redstone signal it blows a bubble around the whole ship that it is on. */
public class BubbleCore extends CageBlock {
    public static final MapCodec<BubbleCore> CODEC = simpleCodec(BubbleCore::new);
    /** Whether there is a bubble right now. */
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");

    public BubbleCore(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(RUNNING, false));
    }

    public static int light(BlockState state) {
        return state.getValue(RUNNING) ? 12 : state.getValue(LIT) ? 5 : 0;
    }

    @Override
    protected MapCodec<? extends BubbleCore> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RUNNING);
    }

    /** It is the same from all sides. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(FACING, Direction.UP);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BubbleCoreEntity(pos, state);
    }
}

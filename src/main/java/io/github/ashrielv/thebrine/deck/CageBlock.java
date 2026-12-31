package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** A block with somebody in it, on the ground, on a wall or on the ceiling. Whoever breaks it has them in the item. */
public abstract class CageBlock extends BaseEntityBlock {
    /** Where its top is. All that depends on it asks {@link Mount}. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether there is somebody in it. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** What works every tick. */
    public interface Ticking {
        void tick();
    }

    protected CageBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    public static Mount mount(BlockState state) {
        return Mount.of(state.getValue(FACING));
    }

    /** These boxes for each way that its top can point. */
    protected static Map<Direction, VoxelShape> turned(VoxelShape... parts) {
        Map<Direction, VoxelShape> all = new EnumMap<>(Direction.class);
        for (Direction top : Direction.values()) all.put(top, Arrays.stream(parts).map(part -> Shapes.create(Mount.of(top).box(part.bounds()))).reduce(Shapes.empty(), Shapes::or));
        return all;
    }

    // Putting it down and picking it up

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.replacingClickedOnBlock() ? Direction.UP : context.getClickedFace()).setValue(LIT, context.getItemInHand().has(Content.SOUL.get()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        Captive captive = Captive.at(level, pos);
        if (!level.isClientSide && placer instanceof Player player && captive != null) captive.setPlacer(player.getUUID());
    }

    /** Players in creative mode get no drops, but this is somebody. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!level.isClientSide && player.isCreative() && entity instanceof Captive.Holder holder && !holder.captive().isEmpty()) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(entity.collectComponents());
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return (there, pos, now, entity) -> {
            if (entity instanceof Ticking ticking) ticking.tick();
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}

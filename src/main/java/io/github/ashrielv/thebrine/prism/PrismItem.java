package io.github.ashrielv.thebrine.prism;

import io.github.ashrielv.thebrine.compat.CreateMod;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Goes on top of the pylon that somebody clicks on. As it takes up two blocks, it says so if there is no room for them, as the pylon does. */
public class PrismItem extends BlockItem {
    /** The one that Create warns with. */
    private static final int RED = 0xFFFF5D6C;

    public PrismItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext clicked) {
        BlockPlaceContext context = BlazePrism.onto(clicked);
        BlockState state = this.getBlock().getStateForPlacement(context);
        if (state == null || BlazePrism.fits(context, state)) return super.place(context);
        Player player = context.getPlayer();
        if (player != null && context.getLevel().isClientSide && !CreateMod.showFootprint(player, context.getClickedPos(), state.getValue(BlazePrism.FACING), RED)) player.displayClientMessage(Component.translatable("the_brine.pylon.no_room").withColor(RED), true);
        return InteractionResult.FAIL;
    }

    /** The other half has to fit as well, also where somebody stands. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        Player player = context.getPlayer();
        CollisionContext shape = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        return super.canPlace(context, state) && context.getLevel().isUnobstructed(state.setValue(BlazePrism.PART, BlazePrism.Part.BURNER), BlazePrism.other(context.getClickedPos(), state), shape);
    }
}

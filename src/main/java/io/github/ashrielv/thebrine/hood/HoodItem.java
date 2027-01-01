package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Goes on top of the pylon that somebody clicks on. A click on another hood makes it a part of the network of that, as with the stock links of Create. */
public class HoodItem extends BlockItem {
    public HoodItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    private static UUID network(ItemStack stack) {
        return stack.get(Content.HOOD_NETWORK.get());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSecondaryUseActive()) return super.useOn(context);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        if (level.getBlockEntity(pos) instanceof HoodEntity hood) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (hood.network() == null) {
                player.displayClientMessage(Component.translatable("the_brine.hood.no_network").withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.CONSUME;
            }
            stack.set(Content.HOOD_NETWORK.get(), hood.network());
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
            player.displayClientMessage(Component.translatable("the_brine.hood.tuned").withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }
        // Without Sable there are no tether links, so this has to do.
        Port port = level.getBlockEntity(pos) instanceof CombineratorEntity combinerator ? combinerator : PrismEntity.at(level, pos);
        if (network(stack) != null && !Tethers.isLoaded() && port != null) {
            if (level instanceof ServerLevel server) {
                if (!HoodNetworks.of(server).link(network(stack), port.id())) {
                    player.displayClientMessage(Component.translatable("the_brine.link.prism.combined").withStyle(ChatFormatting.GOLD), true);
                    return InteractionResult.CONSUME;
                }
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
                player.displayClientMessage(Component.translatable(port instanceof PrismEntity ? "the_brine.hood.prism" : "the_brine.hood.combinerator").withStyle(ChatFormatting.GREEN), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(context);
    }

    /** There may only be one kind of blaze in a network. */
    @Override
    public InteractionResult place(BlockPlaceContext clicked) {
        BlockPlaceContext context = BlazePrism.onto(clicked);
        BlockState state = this.getBlock().getStateForPlacement(context);
        UUID network = network(context.getItemInHand());
        if (state != null && network != null && context.getLevel() instanceof ServerLevel level) {
            Pylon pylon = Pylon.at(level, context.getClickedPos().relative(BlazeHood.top(state), -1));
            HoodNetworks networks = HoodNetworks.of(level);
            if (pylon != null && pylon.mount().top() == BlazeHood.top(state) && pylon.soul() != null && !networks.accepts(network, HoodEntity.kind(pylon.soul()))) {
                if (context.getPlayer() != null) context.getPlayer().displayClientMessage(Component.translatable("the_brine.hood.wrong_kind", name(networks.get(network).kind())).withStyle(ChatFormatting.RED), true);
                // The other side has already put it there.
                level.sendBlockUpdated(context.getClickedPos(), level.getBlockState(context.getClickedPos()), level.getBlockState(context.getClickedPos()), Block.UPDATE_CLIENTS);
                if (context.getPlayer() != null) context.getPlayer().containerMenu.sendAllDataToRemote();
                return InteractionResult.FAIL;
            }
        }
        return super.place(context);
    }

    private static Component name(String kind) {
        for (Metal metal : Metal.values()) if (metal.name().equals(kind)) return Content.blaze(metal).getDescription();
        return net.minecraft.world.entity.EntityType.BLAZE.getDescription();
    }

    /** Used in the air, it forgets its network. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (network(stack) == null) return super.use(level, player, hand);
        if (level.isClientSide) level.playSound(player, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75F, 1);
        else {
            stack.remove(Content.HOOD_NETWORK.get());
            player.displayClientMessage(Component.translatable("the_brine.hood.cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack) || network(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (network(stack) == null) return;
        lines.add(Component.translatable("the_brine.hood.is_tuned").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("the_brine.hood.is_tuned.clear").withStyle(ChatFormatting.GRAY));
    }
}

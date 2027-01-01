package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.Tethers;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.property.Properties;

import java.util.List;
import java.util.UUID;

/** Without Sable there are no tether links, and then this does what they do: a click on a combinerator, and another one on the prism. */
public class CombineratorItem extends BlockItem {
    public CombineratorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSecondaryUseActive() || Tethers.isLoaded()) return super.useOn(context);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        UUID known = stack.get(Content.HOOD_NETWORK.get());
        Port port = level.getBlockEntity(pos) instanceof CombineratorEntity combinerator ? combinerator : PrismEntity.at(level, pos);
        if (port == null || known == null && port instanceof PrismEntity) return super.useOn(context);
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        // The same one again changes nothing.
        if (known == null || known.equals(port.id())) stack.set(Content.HOOD_NETWORK.get(), port.id());
        else HoodNetworks.of(server).link(known, port.id());
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
        player.displayClientMessage(Component.translatable(known == null || known.equals(port.id()) ? "the_brine.combinerator.tuned" : port instanceof PrismEntity ? "the_brine.combinerator.prism" : "the_brine.combinerator.combinerator").withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    /** Used in the air, it forgets that one. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(Content.HOOD_NETWORK.get())) return super.use(level, player, hand);
        if (!level.isClientSide) {
            stack.remove(Content.HOOD_NETWORK.get());
            player.displayClientMessage(Component.translatable("the_brine.combinerator.cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack) || stack.has(Content.HOOD_NETWORK.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (!stack.has(Content.HOOD_NETWORK.get())) return;
        lines.add(Component.translatable("the_brine.combinerator.is_tuned").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("the_brine.hood.is_tuned.clear").withStyle(ChatFormatting.GRAY));
    }
}

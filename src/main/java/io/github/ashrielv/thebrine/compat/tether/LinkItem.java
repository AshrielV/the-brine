package io.github.ashrielv.thebrine.compat.tether;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A click on a tether, and it knows that one from then on. */
public class LinkItem extends BlockItem {
    public LinkItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!(level.getBlockEntity(pos) instanceof TetherEntity tether) || player != null && player.isSecondaryUseActive()) return super.useOn(context);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack stack = context.getItemInHand();
        // All of them in the hand, as with whatever else one tunes.
        stack.set(TetherParts.TUNED.get(), tether.id());
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
        if (player != null) player.displayClientMessage(Component.translatable("the_brine.link.now_tuned").withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    /** It shimmers as long as it knows one. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack) || stack.has(TetherParts.TUNED.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(stack.has(TetherParts.TUNED.get()) ? "the_brine.link.is_tuned" : "the_brine.link.not_tuned").withStyle(ChatFormatting.DARK_GRAY));
    }
}

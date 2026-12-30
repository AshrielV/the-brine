package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** A click on a tether, and it knows that one from then on. The same goes for a seeker, but one that already knows something else goes onto that. */
public class LinkItem extends BlockItem {
    public LinkItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (level.getBlockState(pos).getBlock() instanceof BlazePrism) return super.useOn(beside(context, level.getBlockState(pos)));
        if (!(level.getBlockEntity(pos) instanceof HolderEntity tether)) return super.useOn(context);
        ItemStack stack = context.getItemInHand();
        UUID known = stack.get(TetherParts.TUNED.get());
        // Whoever sneaks wants the other one of the two.
        boolean sneaks = player != null && player.isSecondaryUseActive(), goes = tether instanceof SeekerEntity && known != null && !known.equals(tether.id());
        if (goes != sneaks) return super.useOn(tether instanceof SeekerEntity ? beside(context, tether.mount().top().getAxis()) : context);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        // All of them in the hand, as with whatever else one tunes.
        stack.set(TetherParts.TUNED.get(), tether.id());
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
        if (player != null) player.displayClientMessage(Component.translatable(tether instanceof SeekerEntity ? "the_brine.link.now_tuned_seeker" : "the_brine.link.now_tuned").withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    /** The glass of a prism has narrow ledges at its collars. Whoever clicks on one of those means the side of it, as the pylon and the burner are above and below. */
    private static UseOnContext beside(UseOnContext context, BlockState prism) {
        return prism.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER ? beside(context, prism.getValue(BlazePrism.FACING).getAxis()) : context;
    }

    /** Nobody wants it at one of the ends of a seeker either. */
    private static UseOnContext beside(UseOnContext context, Direction.Axis length) {
        if (context.getClickedFace().getAxis() != length) return context;
        Vec3 out = context.getClickLocation().subtract(Vec3.atCenterOf(context.getClickedPos())).with(length, 0);
        return new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(), new BlockHitResult(context.getClickLocation(), Direction.getNearest(out), context.getClickedPos(), context.isInside()));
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

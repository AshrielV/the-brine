package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.deck.HelmEntity;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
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
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import io.github.ashrielv.thebrine.hood.CombineratorEntity;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;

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
        if (level.getBlockState(pos).getBlock() instanceof BlazePrism) {
            // One that knows nothing yet can learn which prism it is, for the network of a hood.
            boolean blank = !context.getItemInHand().has(TetherParts.TUNED.get()) && !context.getItemInHand().has(TetherParts.HELM.get());
            if (blank && (player == null || !player.isSecondaryUseActive()) && PrismEntity.at(level, pos) instanceof PrismEntity prism) return tune(level, pos, player, context.getItemInHand(), TetherParts.PRISM.get(), prism.id(), "the_brine.link.now_tuned_prism");
            return super.useOn(beside(context, level.getBlockState(pos)));
        }
        if (level.getBlockEntity(pos) instanceof CombineratorEntity) return super.useOn(context);
        if (level.getBlockState(pos).getBlock() instanceof BlazeHood) return super.useOn(beside(context, BlazeHood.top(level.getBlockState(pos)).getAxis()));
        if (level.getBlockState(pos).getBlock() instanceof Foolglass) return super.useOn(beside(context, level.getBlockState(pos).getValue(Foolglass.FACING).getAxis()));
        ItemStack stack = context.getItemInHand();
        if (level.getBlockEntity(pos) instanceof HelmEntity helm && (player == null || !player.isSecondaryUseActive())) return tune(level, pos, player, stack, TetherParts.HELM.get(), helm.id(), "the_brine.link.now_tuned_helm");
        if (!(level.getBlockEntity(pos) instanceof HolderEntity tether)) return super.useOn(context);
        // One of a helm goes onto the side of the tether, and only somebody who sneaks wants to have it tuned to that instead.
        if (stack.has(TetherParts.HELM.get()) && tether instanceof TetherEntity && (player == null || !player.isSecondaryUseActive())) return super.useOn(beside(context, tether.mount().top().getAxis()));
        UUID known = stack.get(TetherParts.TUNED.get());
        // Whoever sneaks wants the other one of the two.
        boolean sneaks = player != null && player.isSecondaryUseActive(), goes = tether instanceof SeekerEntity && known != null && !known.equals(tether.id());
        if (goes != sneaks) return super.useOn(tether instanceof SeekerEntity ? beside(context, tether.mount().top().getAxis()) : context);
        return tune(level, pos, player, stack, TetherParts.TUNED.get(), tether.id(), tether instanceof SeekerEntity ? "the_brine.link.now_tuned_seeker" : "the_brine.link.now_tuned");
    }

    /** Used in the air, it forgets whatever it has been tuned to. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!knows(stack)) return super.use(level, player, hand);
        if (level.isClientSide) level.playSound(player, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75F, 1);
        else {
            forget(stack);
            player.displayClientMessage(Component.translatable("the_brine.link.cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static boolean knows(ItemStack stack) {
        return stack.has(TetherParts.TUNED.get()) || stack.has(TetherParts.HELM.get()) || stack.has(TetherParts.PRISM.get());
    }

    private static void forget(ItemStack stack) {
        stack.remove(TetherParts.TUNED.get());
        stack.remove(TetherParts.HELM.get());
        stack.remove(TetherParts.PRISM.get());
    }

    /** All of them in the hand, as with whatever else one tunes. It only knows one thing at a time. */
    private static InteractionResult tune(Level level, BlockPos pos, @Nullable Player player, ItemStack stack, DataComponentType<UUID> what, UUID id, String message) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        forget(stack);
        stack.set(what, id);
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
        if (player != null) player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.GREEN), true);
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
        return super.isFoil(stack) || knows(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(stack.has(TetherParts.PRISM.get()) ? "the_brine.link.is_tuned_prism" : stack.has(TetherParts.HELM.get()) ? "the_brine.link.is_tuned_helm" : stack.has(TetherParts.TUNED.get()) ? "the_brine.link.is_tuned" : "the_brine.link.not_tuned").withStyle(ChatFormatting.DARK_GRAY));
        if (knows(stack)) lines.add(Component.translatable("the_brine.link.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}

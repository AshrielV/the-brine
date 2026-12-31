package io.github.ashrielv.thebrine.deck;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.pet.SoulItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Something in somebody's hand that one can catch a mob with. Whoever clicks on that with an empty one has it in there, and lets it out again with a click while they sneak, as with a pylon. */
public abstract class CaptiveItem extends BlockItem {
    private final String needs;

    /** @param needs what it says as long as it is empty */
    protected CaptiveItem(Block block, Properties properties, String needs) {
        super(block, properties);
        this.needs = needs;
    }

    /** Whether a click on them is about this item at all. */
    protected abstract boolean isFor(Mob mob);

    /** Why it does not take this one, or null if it does. */
    @Nullable
    protected Component refuse(Mob mob) {
        return null;
    }

    /** What one sees and hears. They are still where they have been, or already where they are now. */
    protected abstract void shut(ServerLevel level, Player player, Mob mob);

    protected abstract void open(ServerLevel level, Player player, Mob mob);

    /** Runs on both sides. Returns whether the click was for the item. */
    public static boolean capture(Player player, Mob mob, InteractionHand hand, ItemStack stack) {
        if (!(stack.getItem() instanceof CaptiveItem item) || stack.has(Content.SOUL.get()) || !item.isFor(mob)) return false;
        Bond bond = Bond.of(mob);
        if (bond != null && !bond.owner().equals(player.getUUID())) return false;
        Component refusal = item.refuse(mob);
        if (refusal != null) {
            if (!mob.level().isClientSide) player.displayClientMessage(refusal, true);
            return true;
        }
        if (mob.level() instanceof ServerLevel level) item.capture(level, player, mob, hand, stack);
        return true;
    }

    private void capture(ServerLevel level, Player player, Mob mob, InteractionHand hand, ItemStack stack) {
        mob.stopRiding();
        mob.ejectPassengers();
        mob.dropLeash(true, true);
        ItemStack full = stack.copyWithCount(1);
        full.set(Content.SOUL.get(), Soul.of(mob));
        this.shut(level, player, mob);
        mob.discard();
        swap(player, hand, stack, full);
    }

    /** There is only one of it, also in creative mode. */
    private static void swap(Player player, InteractionHand hand, ItemStack stack, ItemStack other) {
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, other);
            return;
        }
        stack.shrink(1);
        player.getInventory().placeItemBackInInventory(other);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Soul soul = context.getItemInHand().get(Content.SOUL.get());
        if (soul == null || player == null || !player.isSecondaryUseActive()) return super.useOn(context);
        BlockPos clicked = context.getClickedPos();
        // Grass is no ground.
        BlockPos pos = context.getLevel().getBlockState(clicked).getCollisionShape(context.getLevel(), clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        if (context.getLevel() instanceof ServerLevel level) this.release(level, player, soul, pos, context.getHand());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** The same if there is nothing within reach to click on. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        Soul soul = player.getItemInHand(hand).get(Content.SOUL.get());
        if (soul == null || !player.isSecondaryUseActive()) return super.use(level, player, hand);
        if (level instanceof ServerLevel server) {
            BlockPos ahead = player.blockPosition().relative(player.getDirection());
            this.release(server, player, soul, server.getBlockState(ahead).getCollisionShape(server, ahead).isEmpty() ? ahead : player.blockPosition(), hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    private void release(ServerLevel level, Player player, Soul soul, BlockPos pos, InteractionHand hand) {
        Direction front = player.getDirection().getOpposite();
        Vec3 there = Vec3.atBottomCenterOf(pos), at = soul.kind().map(type -> Soul.room(level, type, there, there.subtract(0, 1, 0), Vec3.atBottomCenterOf(pos.relative(front)))).orElse(there);
        Mob mob = soul.release(level, at, front.toYRot());
        if (mob == null) return;
        ItemStack stack = player.getItemInHand(hand), empty = stack.copyWithCount(1);
        empty.remove(Content.SOUL.get());
        swap(player, hand, stack, empty);
        this.open(level, player, mob);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, mob.position());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        SoulItem.describe(stack, context, lines);
        lines.add(Component.translatable(stack.has(Content.SOUL.get()) ? "the_brine.tether.let_out" : this.needs).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return SoulItem.isVulnerable(stack, source) && super.canBeHurtBy(stack, source);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return stack.has(Content.SOUL.get()) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean moved) {
        return moved || !after.is(before.getItem());
    }
}

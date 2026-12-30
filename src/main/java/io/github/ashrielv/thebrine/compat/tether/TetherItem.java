package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.pet.Soul;
import io.github.ashrielv.thebrine.pet.SoulItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

import java.util.List;

/** A tether in somebody's hand. Whoever clicks on a Flicker with an empty one has it in there, and lets it out again with a click while they sneak, as with a pylon. */
public class TetherItem extends BlockItem {
    public TetherItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Runs on both sides. Returns whether the click was for the tether. Those of metal are too heavy to lean on their rods. */
    public static boolean capture(Player player, Mob mob, InteractionHand hand, ItemStack stack) {
        if (!(stack.getItem() instanceof TetherItem) || stack.has(Content.SOUL.get()) || !(mob instanceof Flicker flicker)) return false;
        Bond bond = Bond.of(mob);
        if (bond != null && !bond.owner().equals(player.getUUID())) return false;
        if (mob.getType() != Content.FLICKER.get() || flicker.isDoused()) {
            if (!mob.level().isClientSide) player.displayClientMessage(Component.translatable(flicker.isDoused() ? "the_brine.tether.doused" : "the_brine.tether.metal", mob.getDisplayName()), true);
            return true;
        }
        if (mob.level() instanceof ServerLevel level) capture(level, player, mob, hand, stack);
        return true;
    }

    private static void capture(ServerLevel level, Player player, Mob flicker, InteractionHand hand, ItemStack stack) {
        flicker.stopRiding();
        flicker.ejectPassengers();
        flicker.dropLeash(true, true);
        ItemStack full = stack.copyWithCount(1);
        full.set(Content.SOUL.get(), Soul.of(flicker));
        level.sendParticles(ParticleTypes.SMALL_FLAME, flicker.getX(), flicker.getY(0.5), flicker.getZ(), 24, 0.2, 0.3, 0.2, 0.03);
        level.sendParticles(ParticleTypes.SMOKE, flicker.getX(), flicker.getY(0.4), flicker.getZ(), 8, 0.2, 0.3, 0.2, 0.01);
        level.playSound(null, flicker, SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 0.4F, 1.8F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.9F, 0.9F);
        level.playSound(null, player, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 1);
        flicker.discard();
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
        if (context.getLevel() instanceof ServerLevel level) release(level, player, soul, pos, context.getHand());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** The same if there is nothing within reach to click on. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        Soul soul = player.getItemInHand(hand).get(Content.SOUL.get());
        if (soul == null || !player.isSecondaryUseActive()) return super.use(level, player, hand);
        if (level instanceof ServerLevel server) {
            BlockPos ahead = player.blockPosition().relative(player.getDirection());
            release(server, player, soul, server.getBlockState(ahead).getCollisionShape(server, ahead).isEmpty() ? ahead : player.blockPosition(), hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    private static void release(ServerLevel level, Player player, Soul soul, BlockPos pos, InteractionHand hand) {
        Direction front = player.getDirection().getOpposite();
        Vec3 there = Vec3.atBottomCenterOf(pos), at = soul.kind().map(type -> Soul.room(level, type, there, there.subtract(0, 1, 0), Vec3.atBottomCenterOf(pos.relative(front)))).orElse(there);
        Mob flicker = soul.release(level, at, front.toYRot());
        if (flicker == null) return;
        ItemStack stack = player.getItemInHand(hand), empty = stack.copyWithCount(1);
        empty.remove(Content.SOUL.get());
        swap(player, hand, stack, empty);
        level.sendParticles(ParticleTypes.SMALL_FLAME, flicker.getX(), flicker.getY(0.4), flicker.getZ(), 24, 0.2, 0.3, 0.2, 0.04);
        level.playSound(null, flicker, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.5F, 1.4F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.9F, 0.9F);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, flicker.position());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        SoulItem.describe(stack, context, lines);
        lines.add(Component.translatable(stack.has(Content.SOUL.get()) ? "the_brine.tether.let_out" : "the_brine.tether.needs").withStyle(ChatFormatting.DARK_GRAY));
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

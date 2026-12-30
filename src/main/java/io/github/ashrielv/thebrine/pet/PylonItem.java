package io.github.ashrielv.thebrine.pet;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.BoneBlaze;
import io.github.ashrielv.thebrine.metal.CopperMob;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.MetalBlaze;
import io.github.ashrielv.thebrine.metal.UraniumBlaze;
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
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A pylon in somebody's hand. Whoever clicks on a blaze with an empty one has it in there. A click on the ground puts the pylon down with the blaze in it, and lets the blaze out if they sneak. */
public class PylonItem extends BlockItem {
    /** The one that Create warns with. */
    private static final int RED = 0xFFFF5D6C;

    public PylonItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Runs on both sides. Returns whether the click was for the pylon. */
    static boolean capture(Player player, Mob mob, InteractionHand hand, ItemStack stack) {
        if (!(stack.getItem() instanceof PylonItem) || stack.has(Content.SOUL.get()) || mob instanceof BoneBlaze) return false;
        Bond bond = Bond.of(mob);
        if (bond != null && !bond.owner().equals(player.getUUID())) return false;
        if (mob instanceof Flicker) {
            if (!mob.level().isClientSide) player.displayClientMessage(Component.translatable("the_brine.pylon.small", mob.getDisplayName()), true);
            return true;
        }
        if (!(mob instanceof Blaze blaze)) return false;
        // Nothing stops the one of uranium any more, and the one of copper is about to be a pile.
        if (blaze instanceof UraniumBlaze uranium && uranium.isMelting() || blaze instanceof CopperMob copper && copper.isStiff()) return true;
        if (blaze.level() instanceof ServerLevel level) capture(level, player, blaze, hand, stack);
        return true;
    }

    private static void capture(ServerLevel level, Player player, Blaze blaze, InteractionHand hand, ItemStack stack) {
        blaze.stopRiding();
        blaze.ejectPassengers();
        blaze.dropLeash(true, true);
        ItemStack full = stack.copyWithCount(1);
        full.set(Content.SOUL.get(), Soul.of(blaze));
        level.sendParticles(blaze instanceof MetalBlaze own ? Glint.flame(own.metal(), 1) : ParticleTypes.FLAME, blaze.getX(), blaze.getY(0.5), blaze.getZ(), 36, 0.3, 0.6, 0.3, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, blaze.getX(), blaze.getY(0.4), blaze.getZ(), 10, 0.25, 0.4, 0.25, 0.01);
        level.playSound(null, blaze, SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 0.6F, 1.5F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.9F, 0.75F);
        level.playSound(null, player, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.9F);
        blaze.discard();
        // There is only one of it, also in creative mode.
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, full);
        } else {
            stack.consume(1, player);
            if (!player.getInventory().add(full)) player.drop(full, false);
        }
    }

    /** Clicks on machines choose what a nickel, copper or tin blaze reaches for, see ArmPlacement. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (CreateMod.isChoosing(context.getItemInHand(), context.getLevel(), context.getClickedPos())) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        Soul soul = context.getItemInHand().get(Content.SOUL.get());
        if (soul == null || player == null || !player.isSecondaryUseActive() || CreateMod.isPlacedSneaking(context.getItemInHand())) return super.useOn(context);
        BlockPos clicked = context.getClickedPos();
        // Grass is no ground.
        BlockPos pos = context.getLevel().getBlockState(clicked).getCollisionShape(context.getLevel(), clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        if (context.getLevel() instanceof ServerLevel level) release(level, player, soul, pos, context.getHand());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** One that is put down while sneaking lets the blaze out into the air instead. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Soul soul = stack.get(Content.SOUL.get());
        if (soul == null || !player.isSecondaryUseActive() || !CreateMod.isPlacedSneaking(stack) || getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS) return super.use(level, player, hand);
        if (level instanceof ServerLevel server) release(server, player, soul, player.blockPosition().relative(player.getDirection(), 2), hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** Its cage opens into the block at its top, so there has to be room for that, although the pylon does not take it up. Create does the same with its large water wheels. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState state = this.getBlock().getStateForPlacement(context);
        if (state == null || !context.canPlace() || !BlazePylon.isCovered(context.getLevel(), pos, state)) return super.place(context);
        Player player = context.getPlayer();
        if (player != null && context.getLevel().isClientSide && !CreateMod.showFootprint(player, pos, Mount.of(state).top(), RED)) player.displayClientMessage(Component.translatable("the_brine.pylon.no_room").withColor(RED), true);
        return InteractionResult.FAIL;
    }

    private static void release(ServerLevel level, Player player, Soul soul, BlockPos pos, InteractionHand hand) {
        Direction front = player.getDirection().getOpposite();
        // Under a low ceiling it gets out further down, or to one of the sides.
        Vec3 there = Vec3.atBottomCenterOf(pos), at = soul.kind().map(type -> Soul.room(level, type, there, there.subtract(0, 1, 0), beside(pos, front), beside(pos, front.getClockWise()), beside(pos, front.getCounterClockWise()), beside(pos, front.getOpposite()))).orElse(there);
        Mob blaze = soul.release(level, at, front.toYRot());
        if (blaze == null) return;
        ItemStack stack = player.getItemInHand(hand), empty = stack.copyWithCount(1);
        empty.remove(Content.SOUL.get());
        // There is only one of it, also in creative mode.
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, empty);
        } else {
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(empty);
        }
        level.sendParticles(soul.metal() == null ? ParticleTypes.FLAME : Glint.flame(soul.metal(), 1), blaze.getX(), blaze.getY(0.4), blaze.getZ(), 36, 0.3, 0.5, 0.3, 0.05);
        level.playSound(null, blaze, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.6F, 1.2F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.9F, 0.8F);
        if (blaze instanceof Blaze one) one.playSound(SoundEvents.BLAZE_AMBIENT, 0.8F, one.getVoicePitch());
        level.gameEvent(player, GameEvent.ENTITY_PLACE, blaze.position());
    }

    private static Vec3 beside(BlockPos pos, Direction side) {
        return Vec3.atBottomCenterOf(pos.relative(side));
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !CreateMod.isChoosing(player.getMainHandItem(), level, pos) && super.canAttackBlock(state, level, pos, player);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
        if (!level.isClientSide && player != null) CreateMod.askForPoints(stack, player, pos);
        return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        SoulItem.describe(stack, context, lines);
        if (stack.has(Content.SOUL.get())) lines.add(Component.translatable(CreateMod.isPlacedSneaking(stack) ? "the_brine.pylon.let_out_air" : "the_brine.pylon.let_out").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return SoulItem.isVulnerable(stack, source) && super.canBeHurtBy(stack, source);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return stack.has(Content.SOUL.get()) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }

    /** So that whoever holds it sees the cage close. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean moved) {
        return moved || !after.is(before.getItem());
    }
}
